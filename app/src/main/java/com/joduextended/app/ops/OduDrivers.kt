package com.joduextended.app.ops

import java.net.URLEncoder
import kotlin.math.roundToInt

interface OduDriver {
    suspend fun poll(visibleWidgets: Set<WidgetId>, aimingMode: Boolean): OduSnapshot
    suspend fun refreshTelnet(visibleWidgets: Set<WidgetId>, aimingMode: Boolean): Unit = Unit
    suspend fun scanNeighbors(): Result<List<NeighborCell>>
    suspend fun lockCell(pci: String, arfcn: String): OduCommandResult
    suspend fun unlockCell(): OduCommandResult
    suspend fun runDiagnostic(cmd: DiagCommandId): OduCommandResult
    suspend fun runTerminalCommand(command: String): OduCommandResult
    suspend fun reboot(): OduCommandResult
    suspend fun releaseSession()
}

private const val MARK_START = "___ONYX_S___"
private const val MARK_END = "___ONYX_E___"

private fun extractSection(raw: String, tag: String): String {
    val start = "$MARK_START:$tag"
    val end = "$MARK_END:$tag"
    val i = raw.indexOf(start)
    if (i < 0) return ""
    val bodyStart = i + start.length
    val j = raw.indexOf(end, bodyStart)
    return if (j < 0) raw.substring(bodyStart).trim() else raw.substring(bodyStart, j).trim()
}

private fun shellQuoteSingle(value: String): String = value.replace("'", "'\\''")

/**
 * Direct ODU driver supporting native Sercomm JODU51641 / JODU5164x WebUI HTTPS endpoints:
 * - WebUI HTTPS (with HTTP port 80 fallback) using `$1$SERCOMM$` double HMAC-SHA256 login.
 * - Full WebUI telemetry: PCC, SCC/CA, Utilization (CPU/RAM/Throughput), CDT, Neighbor Scan,
 *   Cell Lock/Unlock, Device/SIM Info, WAN IPv4/IPv6, Connected LAN Clients, Reboot & Logout.
 * - Optional Telnet (`creds.telnetEnabled`) for TAC, Timing Advance, 26-zone Thermals,
 *   8-state CPU breakdown, Conntrack, and `cricli`/`atcli` Diagnostics & Shell Terminal.
 */
class Jodu5164xOnyxDriver(
    private val creds: OduCredentials,
    private val httpsClient: OduHttpClient?,
    private val httpFallbackClient: OduHttpClient?,
    private val telnet: OduTelnetClient?,
) : OduDriver {

    private var activeHttp: OduHttpClient? = httpsClient
    private var hasWebSession = false

    @Volatile private var webUiStatus = "idle"
    @Volatile private var webUiMessage: String? = null
    @Volatile private var telnetStatus = if (creds.telnetEnabled && telnet != null) "pending" else "disabled"
    @Volatile private var telnetMessage: String? = if (creds.telnetEnabled) null else "Telnet is disabled for this ODU"

    // Slow-changing WebUI caches (refreshed every ~15s)
    @Volatile private var lastSlowWebFetchMs = 0L
    @Volatile private var cachedWebCdt: CdtDiagnostics? = null
    @Volatile private var cachedWebNeighbors: List<NeighborCell> = emptyList()
    @Volatile private var cachedWebLockStatus: String? = null
    @Volatile private var cachedDeviceInfo: DeviceHardwareInfo? = null
    @Volatile private var cachedWanInfo: WanNetworkInfo? = null
    @Volatile private var cachedLanClients: List<ConnectedLanClient> = emptyList()

    // Telnet caches
    @Volatile private var cachedTac: String? = null
    @Volatile private var cachedGlobalCellId: String? = null
    @Volatile private var cachedTimingAdvance: Int? = null
    @Volatile private var cachedTelnetCdt: CdtDiagnostics? = null
    @Volatile private var cachedThermals: List<ThermalZone> = emptyList()
    @Volatile private var cachedTelnetCpu: CpuStats? = null
    @Volatile private var cachedTelnetMemory: MemoryStats? = null
    @Volatile private var cachedConntrack: Pair<Int, Int>? = null
    @Volatile private var cachedUptimeSec: Long? = null
    @Volatile private var cachedTelnetLockStatus: String? = null
    @Volatile private var cachedModelName: String? = null
    @Volatile private var cachedTelnetNeighbors: List<NeighborCell> = emptyList()
    @Volatile private var cachedTelnetModemSnap: OduSnapshot? = null

    private suspend fun tryLogin(client: OduHttpClient): Pair<String, String?> {
        val user = creds.webUser.ifBlank { "Admin" }
        val encodedPwd = SercommCrypto.encodeLoginPassword(creds.webPassword)
        val ts = System.currentTimeMillis()
        val rawBody = "LoginName=${URLEncoder.encode(user, "UTF-8")}&LoginPWD=$encodedPwd&remember_pwd=0"
        return try {
            val resp = client.postRawForm(
                pathAndQuery = "/data/login.json?_=$ts",
                rawBody = rawBody,
                extraHeaders = mapOf("X-Requested-With" to "XMLHttpRequest"),
                timeoutMs = 5_000,
            )
            when {
                resp.statusCode == 200 && client.hasCookie("QSESSIONID") -> "ok" to null
                resp.statusCode == 200 -> "wrong_password" to "ODU WebUI login failed (no QSESSIONID cookie). Check WebUI password or ensure native WebUI isn't logged in elsewhere."
                resp.statusCode == 0 -> "ip_unreachable" to "Can't reach the ODU WebUI at ${creds.host}."
                else -> "wrong_password" to "WebUI login failed (HTTP ${resp.statusCode})."
            }
        } catch (e: Exception) {
            "ip_unreachable" to "Can't reach ODU WebUI at ${creds.host}: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    private suspend fun ensureWebLogin(): Boolean {
        if (creds.webPassword.isBlank()) {
            webUiStatus = "no_password"
            webUiMessage = "ODU WebUI password is not configured. Edit ODU settings to enter your password."
            return false
        }
        val primary = activeHttp ?: httpsClient ?: return false
        val (st1, msg1) = tryLogin(primary)
        if (st1 == "ok") {
            hasWebSession = true
            webUiStatus = "ok"
            webUiMessage = null
            return true
        }
        if (primary === httpsClient && httpFallbackClient != null && st1 == "ip_unreachable") {
            val (st2, msg2) = tryLogin(httpFallbackClient)
            if (st2 == "ok") {
                activeHttp = httpFallbackClient
                hasWebSession = true
                webUiStatus = "ok"
                webUiMessage = null
                return true
            }
            webUiStatus = st2
            webUiMessage = msg2 ?: msg1
            hasWebSession = false
            return false
        }
        webUiStatus = st1
        webUiMessage = msg1
        hasWebSession = false
        return false
    }

    override suspend fun poll(visibleWidgets: Set<WidgetId>, aimingMode: Boolean): OduSnapshot {
        val wantPrimary = aimingMode || WidgetId.SUMMARY in visibleWidgets || WidgetId.PRIMARY_CELL in visibleWidgets
        val wantSecondary = aimingMode || WidgetId.SUMMARY in visibleWidgets || WidgetId.SECONDARY_CELL in visibleWidgets
        val wantLan = !aimingMode && (WidgetId.ETH_MGMT in visibleWidgets || WidgetId.SUMMARY in visibleWidgets)
        val wantData = !aimingMode && (WidgetId.DATA_USAGE in visibleWidgets || WidgetId.ETH_MGMT in visibleWidgets)
        val wantUtil = !aimingMode && (
            WidgetId.SUMMARY in visibleWidgets ||
                WidgetId.ETH_MGMT in visibleWidgets ||
                WidgetId.CPU_GAUGE in visibleWidgets ||
                WidgetId.MEMORY in visibleWidgets ||
                WidgetId.DEVICE_WAN in visibleWidgets
            )

        var webSnap: OduSnapshot? = null
        var webUtil: OduParsers.WebUiUtilization? = null

        val h = activeHttp ?: httpsClient
        if (h != null && (wantPrimary || wantSecondary || wantLan || wantData || wantUtil)) {
            if (!hasWebSession) {
                ensureWebLogin()
            }
            if (hasWebSession) {
                val ts = System.currentTimeMillis()
                var primary = runCatching { h.get("/data/network_status_cell_parameters.json?_=$ts") }
                    .onFailure { webUiMessage = it.message }
                    .getOrNull()

                if (primary == null || primary.statusCode != 200 || OduParsers.parseWebUi(primary.body, null, null, null) == null) {
                    hasWebSession = false
                    h.clearSession()
                    if (ensureWebLogin()) {
                        val ts2 = System.currentTimeMillis()
                        primary = runCatching { (activeHttp ?: h).get("/data/network_status_cell_parameters.json?_=$ts2") }.getOrNull()
                    }
                }

                if (primary != null && primary.statusCode == 200) {
                    val client = activeHttp ?: h
                    val secondary = if (wantSecondary) {
                        runCatching { client.get("/data/network_status_secondary_cell_parameters.json?_=$ts").body }.getOrNull()
                    } else null
                    val lan = if (wantLan) {
                        runCatching { client.get("/data/network_status_lan.json?_=$ts").body }.getOrNull()
                    } else null
                    val dev = if (wantData) {
                        runCatching { client.get("/data/network_status_device_data.json?_=$ts").body }.getOrNull()
                    } else null

                    webSnap = OduParsers.parseWebUi(primary.body, secondary, lan, dev)
                    if (webSnap != null) {
                        webUiStatus = "ok"
                        webUiMessage = null
                    } else {
                        webUiStatus = "fetch_failed"
                        webUiMessage = "Connected to ODU but could not parse cell parameters."
                    }

                    if (wantUtil) {
                        val utilJson = runCatching { client.get("/data/network_status_utilization.json?_=$ts").body }.getOrNull()
                        webUtil = OduParsers.parseWebUiUtilization(utilJson)
                    }

                    // Refresh slower WebUI endpoints every ~15s (or on first poll)
                    if (!aimingMode && ts - lastSlowWebFetchMs >= 15_000L) {
                        lastSlowWebFetchMs = ts
                        if (WidgetId.ETH_MGMT in visibleWidgets) {
                            val cdtJson = runCatching { client.get("/data/cdt_status.json?_=$ts").body }.getOrNull()
                            OduParsers.parseWebUiCdt(cdtJson)?.let { cachedWebCdt = it }
                        }
                        if (WidgetId.NEARBY_CELLS in visibleWidgets || WidgetId.PRIMARY_CELL in visibleWidgets) {
                            val nbJson = runCatching { client.get("/data/network_status_neighbor_cell_parameters.json?_=$ts").body }.getOrNull()
                            val parsedNb = OduParsers.parseWebUiNeighbors(nbJson)
                            if (parsedNb.isNotEmpty()) cachedWebNeighbors = parsedNb
                            val lockJson = runCatching { client.get("/data/settings_cellular_cell_lock.json?_=$ts").body }.getOrNull()
                            OduParsers.parseWebUiCellLock(lockJson)?.let { cachedWebLockStatus = it }
                        }
                        if (WidgetId.DEVICE_WAN in visibleWidgets) {
                            val devInfoJson = runCatching { client.get("/data/network_status_device.json?_=$ts").body }.getOrNull()
                            val connJson = runCatching { client.get("/data/network_status_device_connection.json?_=$ts").body }.getOrNull()
                            val wanJson = runCatching { client.get("/data/network_status.json?_=$ts").body }.getOrNull()
                            val clientsJson = runCatching { client.get("/data/connected_device.json?_=$ts").body }.getOrNull()
                            OduParsers.parseWebUiDeviceInfo(devInfoJson, connJson, webUtil?.firewallStatus)?.let {
                                cachedDeviceInfo = it
                            }
                            OduParsers.parseWebUiWan(wanJson)?.let { cachedWanInfo = it }
                            cachedLanClients = OduParsers.parseWebUiLanClients(clientsJson)
                        }
                    }
                } else if (webUiStatus == "ok") {
                    webUiStatus = "fetch_failed"
                    webUiMessage = "Connected to ODU but could not fetch cell parameters (HTTP ${primary?.statusCode ?: 0})."
                }
            }
        }

        val base = webSnap ?: if (creds.telnetEnabled) cachedTelnetModemSnap else null
        val diag = DiagnosticsInfo(
            webUiStatus = webUiStatus,
            webUiMessage = webUiMessage,
            telnetEnabled = creds.telnetEnabled,
            telnetStatus = telnetStatus,
            telnetMessage = telnetMessage,
        )

        if (base == null) {
            return OduSnapshot(
                hardwareName = cachedDeviceInfo?.model ?: cachedModelName ?: "SERCOMM JODU5164X",
                linkState = OduLinkState.OFFLINE,
                statusMessage = webUiMessage ?: telnetMessage ?: "Could not reach ODU at ${creds.host}",
                diagnostics = diag,
            )
        }

        val mergedCdt = cachedTelnetCdt ?: cachedWebCdt
        val ethMerged = base.ethLink?.copy(cdt = mergedCdt) ?: if (mergedCdt != null) EthLinkInfo(cdt = mergedCdt) else null

        val mergedDataUsage = base.dataUsage?.copy(
            dlAvgRate = webUtil?.dlAvgRate,
            dlMaxRate = webUtil?.dlMaxRate,
            ulAvgRate = webUtil?.ulAvgRate,
            ulMaxRate = webUtil?.ulMaxRate,
        ) ?: if (webUtil != null) {
            DataUsageStats(
                dlAvgRate = webUtil.dlAvgRate,
                dlMaxRate = webUtil.dlMaxRate,
                ulAvgRate = webUtil.ulAvgRate,
                ulMaxRate = webUtil.ulMaxRate,
            )
        } else null

        val mergedCpu = cachedTelnetCpu?.let { tCpu ->
            tCpu.copy(
                minPct = webUtil?.cpuMinPct ?: tCpu.minPct,
                maxPct = webUtil?.cpuMaxPct ?: tCpu.maxPct,
            )
        } ?: webUtil?.cpuPct?.let { pct ->
            CpuStats(
                totalPct = pct,
                minPct = webUtil.cpuMinPct,
                maxPct = webUtil.cpuMaxPct,
                model = cachedDeviceInfo?.model,
            )
        }

        val mergedMemory = cachedTelnetMemory ?: webUtil?.memUsedMb?.let { usedMb ->
            val usedKb = usedMb * 1024L
            // JODU51641 has ~214 MB or ~512 MB physical RAM; show accurate MB even without Telnet
            val estTotalKb = if (usedMb > 220L) 512L * 1024L else 220L * 1024L
            val pct = ((usedKb * 100.0 / estTotalKb) * 10.0).roundToInt() / 10.0
            MemoryStats(totalKb = estTotalKb, usedKb = usedKb, usedPct = pct)
        }

        val rawNeighbors = if (cachedTelnetNeighbors.isNotEmpty()) cachedTelnetNeighbors else cachedWebNeighbors
        val mergedNeighbors = OduParsers.mergeAndSortNeighbors(
            cells = rawNeighbors,
            servingPci = base.primaryCell.pci,
            servingArfcn = base.primaryCell.arfcn,
            servingRsrp = base.primaryCell.rsrp,
            servingRsrq = base.primaryCell.rsrq,
            sccPci = base.secondaryCell?.pci,
            sccArfcn = base.secondaryCell?.arfcn,
            sccRsrp = base.secondaryCell?.rsrp,
            sccRsrq = base.secondaryCell?.rsrq,
        )

        val hwTitle = cachedDeviceInfo?.model ?: cachedModelName ?: base.hardwareName
        val mergedDeviceInfo = cachedDeviceInfo?.let { info ->
            if (webUtil?.firewallStatus != null) info.copy(firewallStatus = webUtil.firewallStatus) else info
        }

        return base.copy(
            hardwareName = hwTitle,
            tac = cachedTac ?: base.tac,
            globalCellId = cachedGlobalCellId ?: base.globalCellId,
            timingAdvance = cachedTimingAdvance ?: base.timingAdvance,
            ethLink = ethMerged,
            dataUsage = mergedDataUsage,
            uptimeSeconds = cachedUptimeSec ?: base.uptimeSeconds,
            uptimeDisplay = cachedUptimeSec?.let(OduParsers::formatUptime) ?: webUtil?.uptimeDisplay ?: base.uptimeDisplay,
            cpu = mergedCpu,
            memory = mergedMemory,
            conntrack = cachedConntrack,
            thermals = cachedThermals,
            cellLockStatus = cachedTelnetLockStatus ?: cachedWebLockStatus,
            neighbors = mergedNeighbors,
            deviceInfo = mergedDeviceInfo,
            wanInfo = cachedWanInfo,
            lanClients = cachedLanClients,
            diagnostics = diag,
        )
    }

    override suspend fun refreshTelnet(visibleWidgets: Set<WidgetId>, aimingMode: Boolean) {
        if (!creds.telnetEnabled || telnet == null) {
            telnetStatus = "disabled"
            telnetMessage = "Telnet is disabled for this ODU"
            return
        }

        val wantNearby = !aimingMode && WidgetId.NEARBY_CELLS in visibleWidgets
        val wantLoc = aimingMode || WidgetId.PRIMARY_CELL in visibleWidgets
        val wantThermal = !aimingMode && WidgetId.THERMAL in visibleWidgets
        val wantCpu = !aimingMode && (WidgetId.CPU_GAUGE in visibleWidgets || WidgetId.CPU_DETAIL in visibleWidgets)
        val wantMem = !aimingMode && WidgetId.MEMORY in visibleWidgets
        val wantSys = !aimingMode && (WidgetId.CPU_GAUGE in visibleWidgets || WidgetId.CPU_DETAIL in visibleWidgets || WidgetId.ETH_MGMT in visibleWidgets)

        if (!wantNearby && !wantLoc && !wantThermal && !wantCpu && !wantMem && !wantSys) return

        try {
            if (wantLoc) {
                val locCmd = "echo $MARK_START:LOC; cricli cell_location 2>/dev/null; echo $MARK_END:LOC; " +
                    "echo $MARK_START:TA; atcli 'AT+QENG=\"servingcell\"' 2>/dev/null; echo $MARK_END:TA"
                val rawLoc = telnet.exec(locCmd, timeoutMs = 10_000)
                val (tac, cid) = OduParsers.parseCellLocation(extractSection(rawLoc, "LOC"))
                if (tac != null) cachedTac = tac
                if (cid != null) cachedGlobalCellId = cid
                OduParsers.parseTimingAdvance(extractSection(rawLoc, "TA"))?.let { cachedTimingAdvance = it }
            }

            if (wantNearby) {
                val nbCmd = "echo $MARK_START:LOCK; cricli get_nr5g_cell_config 2>/dev/null; echo $MARK_END:LOCK; " +
                    "echo $MARK_START:NB; atcli 'AT+QENG=\"servingcell\"' 2>/dev/null; atcli 'AT+BNRCELLH=?' 2>/dev/null; echo $MARK_END:NB"
                val rawNb = telnet.exec(nbCmd, timeoutMs = 14_000)
                OduParsers.parseLockStatus(extractSection(rawNb, "LOCK"))?.let { cachedTelnetLockStatus = it }
                val nbSec = extractSection(rawNb, "NB")
                OduParsers.parseTimingAdvance(nbSec)?.let { cachedTimingAdvance = it }
                val parsed = OduParsers.parseNeighbors(nbSec)
                if (parsed.isNotEmpty()) cachedTelnetNeighbors = parsed
            }

            if (wantThermal || wantCpu) {
                val cmd1 = buildString {
                    if (wantThermal) {
                        append("echo $MARK_START:TZ; for z in /sys/class/thermal/thermal_zone*; do echo TZ:\$(basename \$z):\$(cat \$z/type 2>/dev/null):\$(cat \$z/temp 2>/dev/null); done; echo $MARK_END:TZ; ")
                    }
                    if (wantCpu) {
                        append("echo $MARK_START:S1; cat /proc/stat; echo $MARK_END:S1; sleep 1; echo $MARK_START:S2; cat /proc/stat; echo $MARK_END:S2")
                    }
                }
                val raw1 = telnet.exec(cmd1, timeoutMs = 10_000)
                if (wantThermal) {
                    val tz = OduParsers.parseThermalZones(extractSection(raw1, "TZ"))
                    if (tz.isNotEmpty()) cachedThermals = tz
                }
                if (wantCpu) {
                    val s1 = extractSection(raw1, "S1")
                    val s2 = extractSection(raw1, "S2")
                    OduParsers.parseProcStatDelta(
                        stat1Raw = s1,
                        stat2Raw = s2,
                        cores = cachedTelnetCpu?.cores,
                        model = cachedModelName,
                        loadAvgRaw = null,
                    )?.let { parsedCpu ->
                        cachedTelnetCpu = cachedTelnetCpu?.let { prev ->
                            parsedCpu.copy(
                                cores = prev.cores ?: parsedCpu.cores,
                                model = prev.model ?: parsedCpu.model,
                                load1 = prev.load1,
                                load5 = prev.load5,
                                load15 = prev.load15,
                                tasksTotal = prev.tasksTotal ?: parsedCpu.tasksTotal,
                            )
                        } ?: parsedCpu
                    }
                }
            }

            if (wantMem || wantSys) {
                val cmd2 = buildString {
                    if (wantMem) append("echo $MARK_START:MEM; cat /proc/meminfo; echo $MARK_END:MEM; ")
                    if (wantSys) {
                        append("echo $MARK_START:LOAD; cat /proc/loadavg; echo $MARK_END:LOAD; ")
                        append("echo $MARK_START:UP; cat /proc/uptime; echo $MARK_END:UP; ")
                        append("echo $MARK_START:CORES; grep -c ^processor /proc/cpuinfo; echo $MARK_END:CORES; ")
                        append("echo $MARK_START:MOD; cat /proc/device-tree/model 2>/dev/null | tr -d '\\0'; echo $MARK_END:MOD; ")
                        append("echo $MARK_START:CT; cat /proc/sys/net/netfilter/nf_conntrack_count 2>/dev/null; echo ':'; cat /proc/sys/net/netfilter/nf_conntrack_max 2>/dev/null; echo $MARK_END:CT; ")
                        append("echo $MARK_START:CDT; cat /proc/net/r81*/eth0/test/cdt_poe 2>/dev/null || cat /proc/net/r81*/eth0/test/cdt 2>/dev/null; echo $MARK_END:CDT")
                    }
                }
                val raw2 = telnet.exec(cmd2, timeoutMs = 10_000)
                if (wantMem) {
                    OduParsers.parseMemInfo(extractSection(raw2, "MEM"))?.let { cachedTelnetMemory = it }
                }
                if (wantSys) {
                    extractSection(raw2, "UP").split(Regex("\\s+")).firstOrNull()?.toDoubleOrNull()?.toLong()?.let {
                        cachedUptimeSec = it
                    }
                    OduParsers.cleanValue(extractSection(raw2, "MOD"))?.let { cachedModelName = it }
                    val cores = extractSection(raw2, "CORES").trim().toIntOrNull()
                    val loadRaw = extractSection(raw2, "LOAD")
                    val loadParts = loadRaw.trim().split(Regex("\\s+"))
                    val tasksParts = loadParts.getOrNull(3)?.split("/")
                    cachedTelnetCpu = (cachedTelnetCpu ?: CpuStats(totalPct = 0.0)).copy(
                        cores = cores ?: cachedTelnetCpu?.cores,
                        model = cachedModelName ?: cachedTelnetCpu?.model,
                        load1 = loadParts.getOrNull(0) ?: cachedTelnetCpu?.load1,
                        load5 = loadParts.getOrNull(1) ?: cachedTelnetCpu?.load5,
                        load15 = loadParts.getOrNull(2) ?: cachedTelnetCpu?.load15,
                        procsRunning = tasksParts?.getOrNull(0)?.toIntOrNull() ?: cachedTelnetCpu?.procsRunning,
                        tasksTotal = tasksParts?.getOrNull(1)?.toIntOrNull() ?: cachedTelnetCpu?.tasksTotal,
                    )
                    val ctParts = extractSection(raw2, "CT").replace("\n", "").split(":")
                    if (ctParts.size >= 2) {
                        val c = ctParts[0].trim().toIntOrNull()
                        val m = ctParts[1].trim().toIntOrNull()
                        if (c != null && m != null) cachedConntrack = c to m
                    }
                    OduParsers.parseCdt(extractSection(raw2, "CDT"))?.let { cachedTelnetCdt = it }
                }
            }

            if (webUiStatus != "ok") {
                val fbCmd = "echo $MARK_START:BNR; atcli 'AT+BNRINFO' 2>/dev/null; echo $MARK_END:BNR; " +
                    "echo $MARK_START:NRCA; atcli 'AT+NRCAINFO' 2>/dev/null; echo $MARK_END:NRCA; " +
                    "echo $MARK_START:BAND; cricli band 2>/dev/null; echo $MARK_END:BAND"
                val rawFb = telnet.exec(fbCmd, timeoutMs = 10_000)
                cachedTelnetModemSnap = OduParsers.parseTelnetModemFallback(
                    bnrInfo = extractSection(rawFb, "BNR"),
                    nrcaInfo = extractSection(rawFb, "NRCA"),
                    criBand = extractSection(rawFb, "BAND"),
                    tac = cachedTac,
                    globalCellId = cachedGlobalCellId,
                    timingAdvance = cachedTimingAdvance,
                    productName = cachedModelName,
                )
            }

            telnetStatus = "ok"
            telnetMessage = null
        } catch (e: Exception) {
            val msg = e.message ?: e.javaClass.simpleName
            telnetStatus = when {
                msg.contains("auth", ignoreCase = true) || msg.contains("password", ignoreCase = true) -> "auth_failed"
                else -> "unreachable"
            }
            telnetMessage = msg
        }
    }

    private fun activeTelnet(): OduTelnetClient? = if (creds.telnetEnabled) telnet else null

    override suspend fun scanNeighbors(): Result<List<NeighborCell>> {
        val t = activeTelnet()
        if (t != null) {
            val raw = runCatching {
                t.exec("atcli 'AT+QENG=\"servingcell\"' 2>/dev/null; atcli 'AT+BNRCELLH=?' 2>/dev/null || atcli 'AT+BNRCELLH' 2>/dev/null", timeoutMs = 15_000)
            }.getOrElse { return Result.failure(it) }
            OduParsers.parseTimingAdvance(raw)?.let { cachedTimingAdvance = it }
            val parsed = OduParsers.parseNeighbors(raw)
            cachedTelnetNeighbors = parsed
            return Result.success(parsed)
        }

        // WebUI neighbor scan fallback when Telnet is disabled
        val h = activeHttp ?: httpsClient
            ?: return Result.failure(IllegalStateException("Not connected to ODU WebUI"))
        if (!hasWebSession && !ensureWebLogin()) {
            return Result.failure(IllegalStateException(webUiMessage ?: "WebUI login failed"))
        }
        val ts = System.currentTimeMillis()
        runCatching {
            h.postRawForm(
                pathAndQuery = "/data/scan_neighbor_cell.json?_=$ts",
                rawBody = "rescan=1",
                extraHeaders = mapOf("X-Requested-With" to "XMLHttpRequest"),
                timeoutMs = 12_000,
            )
        }
        val nbResp = runCatching { h.get("/data/network_status_neighbor_cell_parameters.json?_=${System.currentTimeMillis()}") }
            .getOrElse { return Result.failure(it) }
        val parsed = OduParsers.parseWebUiNeighbors(nbResp.body)
        cachedWebNeighbors = parsed
        return Result.success(parsed)
    }

    override suspend fun lockCell(pci: String, arfcn: String): OduCommandResult {
        val p = OduParsers.validateNumeric(pci)
            ?: return OduCommandResult(false, "", "", "PCI must be numeric.")
        val a = OduParsers.validateNumeric(arfcn)
            ?: return OduCommandResult(false, "", "", "ARFCN must be numeric.")

        val t = activeTelnet()
        if (t != null) {
            val cmd = OduParsers.buildLockCommand(p, a)!!
            val out = runCatching { t.exec(cmd, timeoutMs = 12_000) }
                .getOrElse { return OduCommandResult(false, cmd, "", it.message ?: "Telnet failed") }
            cachedTelnetLockStatus = "$p / $a"
            return OduCommandResult(true, cmd, out.trim().ifEmpty { "Locked to PCI $p / ARFCN $a" })
        }

        // WebUI cell lock when Telnet is disabled
        val h = activeHttp ?: httpsClient
            ?: return OduCommandResult(false, "", "", "Not connected to ODU WebUI")
        if (!hasWebSession && !ensureWebLogin()) {
            return OduCommandResult(false, "", "", webUiMessage ?: "WebUI login failed")
        }
        val ts = System.currentTimeMillis()
        val body = "cell_lock_enable=1&cell_lock_pci=$p&cell_lock_arfcn=$a"
        val resp = runCatching {
            h.postRawForm(
                pathAndQuery = "/data/settings_cellular_cell_lock.json?_=$ts",
                rawBody = body,
                extraHeaders = mapOf("X-Requested-With" to "XMLHttpRequest"),
                timeoutMs = 10_000,
            )
        }.getOrElse { return OduCommandResult(false, "POST settings_cellular_cell_lock.json", "", it.message ?: "WebUI request failed") }
        return if (resp.statusCode == 200) {
            cachedWebLockStatus = "$p / $a"
            OduCommandResult(true, "WebUI Cell Lock", "Locked to PCI $p / ARFCN $a")
        } else {
            OduCommandResult(false, "POST settings_cellular_cell_lock.json", "", "HTTP ${resp.statusCode}")
        }
    }

    override suspend fun unlockCell(): OduCommandResult {
        val t = activeTelnet()
        if (t != null) {
            val cmd = OduParsers.buildUnlockCommand()
            val out = runCatching { t.exec(cmd, timeoutMs = 12_000) }
                .getOrElse { return OduCommandResult(false, cmd, "", it.message ?: "Telnet failed") }
            cachedTelnetLockStatus = "UNLOCK"
            return OduCommandResult(true, cmd, out.trim().ifEmpty { "Unlocked (Auto cell selection)" })
        }

        val h = activeHttp ?: httpsClient
            ?: return OduCommandResult(false, "", "", "Not connected to ODU WebUI")
        if (!hasWebSession && !ensureWebLogin()) {
            return OduCommandResult(false, "", "", webUiMessage ?: "WebUI login failed")
        }
        val ts = System.currentTimeMillis()
        val resp = runCatching {
            h.postRawForm(
                pathAndQuery = "/data/settings_cellular_cell_lock.json?_=$ts",
                rawBody = "cell_lock_enable=0&cell_lock_pci=0&cell_lock_arfcn=0",
                extraHeaders = mapOf("X-Requested-With" to "XMLHttpRequest"),
                timeoutMs = 10_000,
            )
        }.getOrElse { return OduCommandResult(false, "POST settings_cellular_cell_lock.json", "", it.message ?: "WebUI request failed") }
        return if (resp.statusCode == 200) {
            cachedWebLockStatus = "UNLOCK"
            OduCommandResult(true, "WebUI Cell Unlock", "Unlocked (Auto cell selection)")
        } else {
            OduCommandResult(false, "POST settings_cellular_cell_lock.json", "", "HTTP ${resp.statusCode}")
        }
    }

    override suspend fun runDiagnostic(cmd: DiagCommandId): OduCommandResult {
        val t = activeTelnet()
            ?: return OduCommandResult(false, cmd.shellCommand, "", "Telnet is disabled. Enable Telnet in ODU settings to run CLI diagnostics.")
        val out = runCatching { t.exec(cmd.shellCommand, timeoutMs = 14_000) }
            .getOrElse { return OduCommandResult(false, cmd.shellCommand, "", it.message ?: "Diagnostic failed") }
        return OduCommandResult(true, cmd.shellCommand, out.trim().ifEmpty { "No output" })
    }

    override suspend fun runTerminalCommand(command: String): OduCommandResult {
        val t = activeTelnet()
            ?: return OduCommandResult(false, command, "", "Telnet is disabled. Enable Telnet in ODU settings to use the terminal.")
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return OduCommandResult(false, "", "", "Empty command")
        val exec = if (trimmed.uppercase().startsWith("AT")) {
            "atcli '${shellQuoteSingle(trimmed)}'"
        } else {
            trimmed
        }
        val out = runCatching { t.exec(exec, timeoutMs = 15_000) }
            .getOrElse { return OduCommandResult(false, exec, "", it.message ?: "Command failed") }
        return OduCommandResult(true, exec, out.trim().ifEmpty { "OK" })
    }

    override suspend fun reboot(): OduCommandResult {
        val t = activeTelnet()
        if (t != null) {
            runCatching { t.exec("reboot", timeoutMs = 5_000) }
            return OduCommandResult(true, "reboot", "Reboot command sent to ODU")
        }

        // WebUI reboot fallback when Telnet is disabled
        val h = activeHttp ?: httpsClient
            ?: return OduCommandResult(false, "reboot", "", "Not connected to ODU WebUI")
        if (!hasWebSession && !ensureWebLogin()) {
            return OduCommandResult(false, "reboot", "", webUiMessage ?: "WebUI login failed")
        }
        val ts = System.currentTimeMillis()
        val resp = runCatching {
            h.postRawForm(
                pathAndQuery = "/data/admin_system_management.json?_=$ts",
                rawBody = "restore=0&reboot=1&format=0",
                extraHeaders = mapOf("X-Requested-With" to "XMLHttpRequest"),
                timeoutMs = 8_000,
            )
        }.getOrElse { return OduCommandResult(false, "POST admin_system_management.json", "", it.message ?: "WebUI reboot failed") }
        return if (resp.statusCode == 200) {
            hasWebSession = false
            h.clearSession()
            OduCommandResult(true, "WebUI Reboot", "Reboot command sent to ODU")
        } else {
            OduCommandResult(false, "POST admin_system_management.json", "", "HTTP ${resp.statusCode}")
        }
    }

    override suspend fun releaseSession() {
        val h = activeHttp
        if (hasWebSession && h != null) {
            runCatching { h.get("/data/logout.json?_=${System.currentTimeMillis()}", timeoutMs = 2_500) }
        }
        hasWebSession = false
        httpsClient?.clearSession()
        httpFallbackClient?.clearSession()
        telnet?.disconnect()
    }
}

/** Full-featured interactive demo simulator mirroring all Onyx + live WebUI telemetry. */
class DemoJodu5164xOnyxDriver : OduDriver {
    private var tick = 0
    private var lockedPair: Pair<String, String>? = null
    private var rxBytes = 3_350_000_000L
    private var txBytes = 720_000_000L
    private var rebootTicksRemaining = 0

    override suspend fun poll(visibleWidgets: Set<WidgetId>, aimingMode: Boolean): OduSnapshot {
        tick++
        if (rebootTicksRemaining > 0) {
            rebootTicksRemaining--
            return OduSnapshot(
                hardwareName = "JODU51641 (Demo)",
                linkState = OduLinkState.OFFLINE,
                statusMessage = "ODU is rebooting — monitoring recovery...",
                diagnostics = DiagnosticsInfo("ip_unreachable", "Rebooting modem...", true, "unreachable", "Rebooting..."),
            )
        }

        rxBytes += 950_000L + (tick % 5) * 320_000L
        txBytes += 210_000L + (tick % 3) * 80_000L

        val rsrp = -64 + ((tick % 7) - 3)
        val rsrq = -11 + ((tick % 3) - 1)
        val sinr = 22 + ((tick % 6) - 2)
        val pci = lockedPair?.first ?: "455"
        val arfcn = lockedPair?.second ?: "634080"

        val primary = CellMetrics(
            band = "n78",
            bandwidthMhz = "100 MHz",
            arfcn = arfcn,
            pci = pci,
            bler = "2%",
            modulation = "256 QAM",
            mimo = "2 X 2",
            cqi = "12",
            rb = "119",
            beamId = "2",
            relVer = "Rel 16",
            defaultApn = "jionet",
            ncgi = "4058635005017089",
            rsrp = rsrp,
            rsrq = rsrq,
            sinr = sinr,
        )

        val secondary = CellMetrics(
            band = "n78",
            bandwidthMhz = "30 MHz",
            arfcn = "632448",
            pci = "514",
            bler = "0.1%",
            modulation = "64 QAM",
            mimo = "2 X 2",
            cqi = "11",
            rsrp = rsrp - 12,
            rsrq = rsrq - 1,
            sinr = sinr - 6,
        )

        val cdt = CdtDiagnostics(
            speedMbps = "1000",
            pairs = listOf(
                CdtPair("1-2", "16", "Normal", "none"),
                CdtPair("3-6", "16", "Normal", "none"),
                CdtPair("4-5", "16", "Normal", "none"),
                CdtPair("7-8", "16", "Normal", "none"),
            ),
        )

        val thermals = listOf(
            ThermalZone("thermal_zone0", "cpu-0-usr", "CPU Core 0", 43.3 + (tick % 3) * 0.2),
            ThermalZone("thermal_zone1", "cpuss-0-usr", "CPU Subsystem 0", 42.9),
            ThermalZone("thermal_zone2", "mdmss-0-usr", "Modem Subsystem 0", 43.6 + (tick % 2) * 0.3),
            ThermalZone("thermal_zone3", "mdmq6-0-usr", "Modem DSP (Q6) 0", 42.9),
            ThermalZone("thermal_zone4", "sub6-pa0-usr", "Sub-6 GHz RF Power Amplifier 0", 44.2),
            ThermalZone("thermal_zone5", "ambient-usr", "Chassis Ambient", 41.3),
        )

        val totalPct = (18.0 + (tick % 7) * 2.4).roundToInt().toDouble()
        val cpu = CpuStats(
            totalPct = totalPct,
            minPct = 17.0,
            maxPct = 58.0,
            userPct = 7.4,
            nicePct = 0.2,
            systemPct = totalPct - 7.6,
            idlePct = (100.0 - totalPct).coerceAtLeast(0.0),
            iowaitPct = 0.4,
            irqPct = 0.3,
            softirqPct = 0.8,
            stealPct = 0.0,
            cores = 4,
            model = "Qualcomm Technologies, Inc. SDXLEMUR MTP",
            ctxtRate = 1840L + (tick % 4) * 55L,
            intrRate = 920L + (tick % 5) * 30L,
            procsRunning = 2,
            tasksTotal = 424,
            load1 = "0.56",
            load5 = "0.48",
            load15 = "0.41",
        )

        val mem = MemoryStats(
            totalKb = 219_136L,
            usedKb = 156L * 1024L,
            usedPct = 72.9,
            freeKb = 8_192L,
            cachedKb = 51_200L,
            buffersKb = 3_072L,
            swapTotalKb = 109_568L,
            swapUsedKb = 3_072L,
        )

        val rawNeighbors = defaultNeighbors(pci, arfcn, rsrp, rsrq, secondary)

        return OduSnapshot(
            hardwareName = "JODU51641 (Demo)",
            linkState = OduLinkState.ONLINE,
            simStatus = "ok",
            signalBars = 4,
            operatingMode = "SA",
            rrcState = "Connected",
            plmn = "405863",
            signalScorePct = OduParsers.signalQualityPercent(rsrp),
            primaryCell = primary,
            secondaryCell = secondary,
            tac = "0x3A1F",
            globalCellId = "5005017089",
            timingAdvance = 4,
            ethLink = EthLinkInfo("Router", "DHCP", "Up", "1000", "Full", OduParsers.formatUptime(5006L + tick * 3L), cdt),
            dataUsage = DataUsageStats(
                dataSentLabel = OduParsers.formatBytes(txBytes),
                dataReceivedLabel = OduParsers.formatBytes(rxBytes),
                dataSentBytes = txBytes,
                dataReceivedBytes = rxBytes,
                packetLoss = "0.00 B / 0.00 B",
                dlAvgRate = "42 Mb",
                dlMaxRate = "494 Mb",
                ulAvgRate = "6 Mb",
                ulMaxRate = "73 Mb",
            ),
            cpu = cpu,
            memory = mem,
            uptimeSeconds = 5006L + tick * 3L,
            uptimeDisplay = OduParsers.formatUptime(5006L + tick * 3L),
            conntrack = 495 to 16384,
            thermals = thermals,
            cellLockStatus = lockedPair?.let { "${it.first} / ${it.second}" } ?: "UNLOCK",
            neighbors = rawNeighbors,
            deviceInfo = DeviceHardwareInfo(
                model = "JODU51641",
                swVersion = "JODU51641_REL_31_00_00_S",
                hwVersion = "V1.0",
                serialNumber = "DEMO_SN_0001",
                imei = "000000000000000",
                imsi = "405863000000000",
                msisdn = "919876543210",
                iccid = "89910000000000000000",
                eid = "89033000000000000000000000000000",
                macAddress = "02:00:00:00:00:01",
                supportedBands = "n78",
                operatorName = "Jio True5G",
                connectionStatus = "Attached",
                connectionDuration = OduParsers.formatUptime(5006L + tick * 3L),
                hostName = "JioODU_DEMO",
                firewallStatus = "Enabled",
            ),
            wanInfo = WanNetworkInfo(
                ipv4Addr = "192.0.0.2",
                ipv4Gateway = "192.0.0.1",
                ipv4Dns = "192.0.0.1",
                ipv6Addr = "fd00:1234::2",
                ipv6Prefix = "fd00:1234::/64",
                ipv6Dns = "fd00:1234::1",
                clatIp = "192.0.0.2",
            ),
            lanClients = listOf(
                ConnectedLanClient("ethernet", "192.168.225.24", "08:4f:66:44:4d:df", "OpenWrt", "10 Hr 37 Min."),
            ),
            diagnostics = DiagnosticsInfo("ok", null, true, "ok", null),
        )
    }

    private fun defaultNeighbors(
        servingPci: String,
        servingArfcn: String,
        rsrp: Int,
        rsrq: Int,
        scc: CellMetrics,
    ): List<NeighborCell> = OduParsers.mergeAndSortNeighbors(
        cells = listOf(
            NeighborCell("455", "634080", rsrp, rsrq, "n78"),
            NeighborCell("514", "634080", -79, -17, "n78"),
            NeighborCell("321", "638016", -83, -14, "n78"),
            NeighborCell("826", "634080", -87, -12, "n78"),
        ),
        servingPci = servingPci,
        servingArfcn = servingArfcn,
        servingRsrp = rsrp,
        servingRsrq = rsrq,
        sccPci = scc.pci,
        sccArfcn = scc.arfcn,
        sccRsrp = scc.rsrp,
        sccRsrq = scc.rsrq,
    )

    override suspend fun scanNeighbors(): Result<List<NeighborCell>> =
        Result.success(
            defaultNeighbors(
                lockedPair?.first ?: "455",
                lockedPair?.second ?: "634080",
                -64,
                -11,
                CellMetrics(band = "n78", pci = "514", arfcn = "632448", rsrp = -76, rsrq = -12),
            )
        )

    override suspend fun lockCell(pci: String, arfcn: String): OduCommandResult {
        val p = OduParsers.validateNumeric(pci) ?: return OduCommandResult(false, "", "", "Invalid PCI")
        val a = OduParsers.validateNumeric(arfcn) ?: return OduCommandResult(false, "", "", "Invalid ARFCN")
        lockedPair = p to a
        return OduCommandResult(true, OduParsers.buildLockCommand(p, a).orEmpty(), "Demo: Locked to PCI $p / ARFCN $a")
    }

    override suspend fun unlockCell(): OduCommandResult {
        lockedPair = null
        return OduCommandResult(true, OduParsers.buildUnlockCommand(), "Demo: Cell lock cleared (UNLOCK)")
    }

    override suspend fun runDiagnostic(cmd: DiagCommandId): OduCommandResult {
        val sampleOut = when (cmd) {
            DiagCommandId.CELL_LOCATION -> "---------- NR5G Info ----------\ntac: 0x3A1F\nglobal cell id: 5005017089\npci: 455"
            DiagCommandId.NR_INFO -> "+BNRINFO: Band=n78, ARFCN=634080, PCI=455, RSRP=-64 dBm, RSRQ=-11 dB, SINR=22 dB"
            DiagCommandId.CA_INFO -> "+NRCAINFO: PCC n78 100MHz PCI 455 | SCC n78 30MHz PCI 514 (Total 130 MHz DL)"
            DiagCommandId.NEARBY -> "+QENG: \"servingcell\",\"NOCONN\",\"NR5G-SA\",\"TDD\",405,863,5005017089,455,3A1F,634080,78,12,-64,-11,22\nTIMING ADVANCE: 4"
            DiagCommandId.SIGNAL -> "SS-RSRP: -64 dBm | SS-RSRQ: -11 dB | SS-SINR: 22 dB | Bars: 4/4"
            DiagCommandId.BAND -> "Active Band: n78 (3300-3800 MHz TDD) · Bandwidth: 100 MHz + 30 MHz CA"
            DiagCommandId.WWAN_STATS -> "rmnet_data0 IPV4: rx_bytes: 3350000000 tx_bytes: 720000000 loss: 0%"
            DiagCommandId.PERSO_INFO -> "SIM Status: READY | PLMN: 405863 | Device: JODU51641"
            DiagCommandId.LOCK_STATUS -> "NR5G cell config type: ${lockedPair?.let { "LOCK (${it.first}/${it.second})" } ?: "UNLOCK"}"
        }
        return OduCommandResult(true, cmd.shellCommand, sampleOut)
    }

    override suspend fun runTerminalCommand(command: String): OduCommandResult =
        OduCommandResult(true, command, "Demo output for `$command`:\nOK")

    override suspend fun reboot(): OduCommandResult {
        rebootTicksRemaining = 2
        return OduCommandResult(true, "reboot", "Demo: Simulated reboot started (will recover in ~5s)")
    }

    override suspend fun releaseSession() {}
}
