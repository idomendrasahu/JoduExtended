package com.joduextended.app.ops

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure-Kotlin parsers & formatters for Sercomm JODU5164x WebUI and CLI telemetry.
 */
object OduParsers {

    private val SENSOR_NAME_MAP = mapOf(
        "cpu" to "CPU Core",
        "cpuss" to "CPU Subsystem",
        "gpu" to "GPU Core",
        "modem" to "5G Modem",
        "mdmss" to "Modem Subsystem",
        "mdmq6" to "Modem DSP (Q6)",
        "aoss" to "Always-On Subsystem",
        "lte" to "LTE Transceiver",
        "sub6" to "Sub-6 GHz RF",
        "ambient" to "Chassis Ambient",
        "pa" to "Power Amplifier",
        "pa0" to "Power Amplifier 0",
        "pa1" to "Power Amplifier 1",
        "pa2" to "Power Amplifier 2",
        "sdr" to "SDR Transceiver",
        "sdr0" to "SDR Transceiver 0",
        "sdr1" to "SDR Transceiver 1",
        "mmw" to "mmWave RFIC",
        "mmw0" to "mmWave RFIC 0",
        "ific" to "IFIC Subsystem",
        "ific0" to "IFIC 0",
    )

    fun cleanValue(raw: String?): String? {
        val v = raw?.trim()
        return if (v.isNullOrEmpty() || v.equals("NA", ignoreCase = true) || v == "--" || v == "null") null else v
    }

    fun stripUnitNumber(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().replace(Regex("\\s*(dBm|dB)$", RegexOption.IGNORE_CASE), "")
        return Regex("-?\\d+").find(cleaned)?.value?.toIntOrNull()
    }

    fun validateNumeric(value: String): String? {
        val t = value.trim()
        return if (t.isNotEmpty() && t.all { it.isDigit() }) t else null
    }

    fun buildLockCommand(pci: String, arfcn: String): String? {
        val p = validateNumeric(pci) ?: return null
        val a = validateNumeric(arfcn) ?: return null
        return "cricli set_nr5g_cell_config 0 $p $a 1 0 8192 0 0 0 0 0 0"
    }

    fun buildUnlockCommand(): String = "cricli set_nr5g_cell_config 2"

    /** Exact formula from `status.js`: ((rsrp + 120) / 60) * 100 clamped to 0..100. */
    fun signalQualityPercent(rsrp: Int?): Int? {
        if (rsrp == null) return null
        val pct = ((rsrp + 120.0) / 60.0) * 100.0
        return pct.roundToInt().coerceIn(0, 100)
    }

    fun parseBwMHz(bw: String?): Int {
        if (bw.isNullOrBlank() || bw == "--" || bw.equals("NA", ignoreCase = true)) return 0
        return Regex("(\\d+)").find(bw)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    }

    fun formatSpeed(raw: String?): String {
        val cleaned = cleanValue(raw) ?: return "NA"
        val v = Regex("([\\d.]+)").find(cleaned)?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: return cleaned
        return if (v >= 1000.0) {
            val gbps = v / 1000.0
            val gStr = if (gbps % 1.0 == 0.0) String.format(Locale.US, "%.0f", gbps) else String.format(Locale.US, "%.1f", gbps)
            "$gStr Gbps"
        } else {
            "${v.toInt()} Mbps"
        }
    }

    fun formatUptime(seconds: Long?): String {
        if (seconds == null || seconds < 0) return "NA"
        val days = seconds / 86400
        val hours = (seconds % 86400) / 3600
        val minutes = (seconds % 3600) / 60
        val secs = seconds % 60
        return buildList {
            if (days > 0) add("${days}d")
            if (days > 0 || hours > 0) add("${hours}h")
            add("${minutes}m")
            add("${secs}s")
        }.joinToString(" ")
    }

    fun formatShortDuration(sec: Long): String = when {
        sec < 60 -> "${sec}s"
        sec < 3600 -> "${(sec / 60.0).roundToInt()}m"
        sec < 86400 -> String.format(Locale.US, "%.1fh", sec / 3600.0)
        else -> String.format(Locale.US, "%.1fd", sec / 86400.0)
    }

    fun parseDataSize(str: String?): Long? {
        if (str.isNullOrBlank()) return null
        val m = Regex("^([\\d.]+)\\s*([KMGT]?B)$", RegexOption.IGNORE_CASE).find(str.trim()) ?: return null
        val num = m.groupValues[1].toDoubleOrNull() ?: return null
        val unit = m.groupValues[2].uppercase(Locale.US)
        val mult = when (unit) {
            "B" -> 1.0
            "KB" -> 1024.0
            "MB" -> 1024.0 * 1024.0
            "GB" -> 1024.0 * 1024.0 * 1024.0
            "TB" -> 1024.0 * 1024.0 * 1024.0 * 1024.0
            else -> return null
        }
        return (num * mult).toLong()
    }

    fun formatBytes(n: Long?): String {
        if (n == null || n < 0L) return "--"
        if (n < 1024L) return "$n B"
        if (n < 1024L * 1024L) return String.format(Locale.US, "%.2f KB", n / 1024.0)
        if (n < 1024L * 1024L * 1024L) return String.format(Locale.US, "%.2f MB", n / (1024.0 * 1024.0))
        return String.format(Locale.US, "%.2f GB", n / (1024.0 * 1024.0 * 1024.0))
    }

    /** Formats TAC as `0xHEX (dec)` matching `formatTac` in `status.js`. */
    fun formatTac(tac: String?): String {
        val raw = cleanValue(tac) ?: return "--"
        if (raw == "0") return "--"
        val dec = if (raw.lowercase(Locale.US).startsWith("0x")) {
            raw.substring(2).toLongOrNull(16)
        } else {
            raw.toLongOrNull(10)
        } ?: return raw
        val hex = "0x" + dec.toString(16).uppercase(Locale.US)
        return "$hex ($dec)"
    }

    /** Formats Global Cell ID as `dec (0xHEX)` matching `formatCellId` in `status.js`. */
    fun formatCellId(cid: String?): String {
        val raw = cleanValue(cid) ?: return "--"
        if (raw == "0") return "--"
        val dec = raw.toLongOrNull(10) ?: return raw
        val hex = "0x" + dec.toString(16).uppercase(Locale.US)
        return "$dec ($hex)"
    }

    /** 3GPP 5G NR / LTE standard: ~78.12 meters per TA unit. */
    fun formatTowerDistance(ta: Int?): String {
        if (ta == null || ta < 0) return "--"
        val meters = (ta * 78.12).roundToInt()
        return when {
            ta == 0 -> "TA: 0 (~0 m to gNodeB)"
            meters >= 1000 -> {
                val km = String.format(Locale.US, "%.2f", meters / 1000.0)
                "TA: $ta (~$meters m / $km km to gNodeB)"
            }
            else -> "TA: $ta (~$meters m to gNodeB)"
        }
    }

    fun inferNrBand(arfcn: String?): String? {
        val n = arfcn?.trim()?.toLongOrNull() ?: return null
        return when {
            n < 200_000L -> "n28"
            n > 2_000_000L -> "n258"
            else -> "n78"
        }
    }

    // ---- Recursive JSON field lookup ----

    private fun parseAnyJson(raw: String?): Any? {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return null
        return when {
            s.startsWith("{") -> runCatching { JSONObject(s) }.getOrNull()
            s.startsWith("[") -> runCatching { JSONArray(s) }.getOrNull()
            else -> null
        }
    }

    private fun findJsonValue(node: Any?, key: String): String? {
        when (node) {
            is JSONObject -> {
                if (node.has(key) && !node.isNull(key)) {
                    val v = node.opt(key)
                    if (v != null && v !is JSONObject && v !is JSONArray) {
                        return cleanValue(v.toString())
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val child = node.opt(keys.next())
                    if (child is JSONObject || child is JSONArray) {
                        findJsonValue(child, key)?.let { return it }
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findJsonValue(node.opt(i), key)?.let { return it }
                }
            }
        }
        return null
    }

    private fun hasAnyKey(node: Any?, vararg keys: String): Boolean =
        keys.any { findJsonValue(node, it) != null }

    fun parseWebUi(
        primaryJson: String,
        secondaryJson: String?,
        lanJson: String?,
        deviceDataJson: String?,
    ): OduSnapshot? {
        val p = parseAnyJson(primaryJson) ?: return null
        if (!hasAnyKey(p, "signal_strength", "operating_mode", "band", "nr_earcn", "ss_rsrp", "physical_cell_id")) {
            return null
        }

        val opMode = findJsonValue(p, "operating_mode")
        val simStatus = if (opMode == null) "missing" else "ok"
        val rsrp = stripUnitNumber(findJsonValue(p, "ss_rsrp"))
        val rsrq = stripUnitNumber(findJsonValue(p, "ss_rsrq"))
        val sinr = stripUnitNumber(findJsonValue(p, "ss_sinr"))
        val bars = findJsonValue(p, "signal_strength")?.toIntOrNull()?.coerceIn(0, 4)

        val primary = CellMetrics(
            band = findJsonValue(p, "band"),
            bandwidthMhz = findJsonValue(p, "bandwidth"),
            arfcn = findJsonValue(p, "nr_earcn") ?: findJsonValue(p, "nr_arfcn"),
            pci = findJsonValue(p, "physical_cell_id"),
            bler = findJsonValue(p, "dl_bler"),
            modulation = findJsonValue(p, "modulation"),
            mimo = findJsonValue(p, "mimo"),
            cqi = findJsonValue(p, "cqi"),
            rb = findJsonValue(p, "rb"),
            beamId = findJsonValue(p, "beam_id"),
            relVer = findJsonValue(p, "rel_ver"),
            defaultApn = findJsonValue(p, "default_apn")?.trim(),
            ncgi = findJsonValue(p, "ncgi"),
            rsrp = rsrp,
            rsrq = rsrq,
            sinr = sinr,
        )
        val nciFromWeb = findJsonValue(p, "physical_cell_id2")

        val s = parseAnyJson(secondaryJson)
        val sccBand = findJsonValue(s, "band")
        val sccPci = findJsonValue(s, "physical_cell_id")
        val sccRsrp = stripUnitNumber(findJsonValue(s, "ss_rsrp"))
        val secondary = if (s != null && (sccBand != null || (sccPci != null && sccPci != "0") || sccRsrp != null)) {
            CellMetrics(
                band = sccBand,
                bandwidthMhz = findJsonValue(s, "bandwidth"),
                arfcn = findJsonValue(s, "nr_earcn") ?: findJsonValue(s, "nr_arfcn"),
                pci = sccPci,
                bler = findJsonValue(s, "dl_bler"),
                modulation = findJsonValue(s, "modulation"),
                mimo = findJsonValue(s, "mimo"),
                cqi = findJsonValue(s, "cqi"),
                rb = findJsonValue(s, "rb"),
                beamId = findJsonValue(s, "beam_id"),
                relVer = findJsonValue(s, "rel_ver"),
                rsrp = sccRsrp,
                rsrq = stripUnitNumber(findJsonValue(s, "ss_rsrq")),
                sinr = stripUnitNumber(findJsonValue(s, "ss_sinr")),
            )
        } else null

        val l = parseAnyJson(lanJson)
        val ethLink = if (l != null) {
            val rawUp = findJsonValue(l, "connection_uptime")
            val formattedUp = rawUp?.toLongOrNull()?.let(::formatUptime) ?: rawUp
            EthLinkInfo(
                mode = findJsonValue(l, "mode"),
                operatingMode = findJsonValue(l, "operating_mode"),
                linkStatus = findJsonValue(l, "link_status"),
                speedMbps = findJsonValue(l, "speed"),
                duplex = findJsonValue(l, "duplex_mode"),
                connectionUptime = formattedUp,
            )
        } else null

        val d = parseAnyJson(deviceDataJson)
        val dataUsage = if (d != null) {
            val sentStr = findJsonValue(d, "data_sent")
            val recvStr = findJsonValue(d, "data_received")
            val lossStr = findJsonValue(d, "packet_loss")?.replace("\\/", "/")
            DataUsageStats(
                dataSentLabel = sentStr,
                dataReceivedLabel = recvStr,
                dataSentBytes = parseDataSize(sentStr),
                dataReceivedBytes = parseDataSize(recvStr),
                packetLoss = lossStr,
            )
        } else null

        return OduSnapshot(
            linkState = OduLinkState.ONLINE,
            simStatus = simStatus,
            signalBars = bars,
            operatingMode = opMode,
            rrcState = findJsonValue(p, "rrc_state"),
            plmn = findJsonValue(p, "plmn"),
            signalScorePct = signalQualityPercent(rsrp),
            primaryCell = primary,
            secondaryCell = secondary,
            globalCellId = nciFromWeb,
            ethLink = ethLink,
            dataUsage = dataUsage,
        )
    }

    // ---- Additional WebUI JSON Parsers (discovered from live JODU51641 WebUI) ----

    /** Strips Sercomm's `"<index>,<value>"` array-row prefix (e.g. `"1,Normal"` -> `"Normal"`). */
    private fun stripIndexPrefix(raw: String?): String? {
        val cleaned = cleanValue(raw) ?: return null
        val comma = cleaned.indexOf(',')
        return if (comma > 0 && cleaned.substring(0, comma).all { it.isDigit() }) {
            cleanValue(cleaned.substring(comma + 1))
        } else cleaned
    }

    data class WebUiUtilization(
        val uptimeDisplay: String?,
        val firewallStatus: String?,
        val cpuPct: Double?,
        val cpuMinPct: Double?,
        val cpuMaxPct: Double?,
        val memUsedMb: Long?,
        val ulAvgRate: String?,
        val ulMaxRate: String?,
        val dlAvgRate: String?,
        val dlMaxRate: String?,
    )

    fun parseWebUiUtilization(json: String?): WebUiUtilization? {
        val node = parseAnyJson(json) ?: return null
        if (!hasAnyKey(node, "cpu_current_usage", "mem_current_usage", "downlink_average_data_rate")) return null
        return WebUiUtilization(
            uptimeDisplay = findJsonValue(node, "uptime"),
            firewallStatus = findJsonValue(node, "firewall_status"),
            cpuPct = findJsonValue(node, "cpu_current_usage")?.toDoubleOrNull(),
            cpuMinPct = findJsonValue(node, "cpu_minimum_usage")?.toDoubleOrNull(),
            cpuMaxPct = findJsonValue(node, "cpu_maximum_usage")?.toDoubleOrNull(),
            memUsedMb = findJsonValue(node, "mem_current_usage")?.toLongOrNull(),
            ulAvgRate = findJsonValue(node, "uplink_average_data_rate"),
            ulMaxRate = findJsonValue(node, "uplink_maximum_data_rate"),
            dlAvgRate = findJsonValue(node, "downlink_average_data_rate"),
            dlMaxRate = findJsonValue(node, "downlink_maximum_data_rate"),
        )
    }

    /** Parses `/data/cdt_status.json` (`[{"pair":"1,1-2","pair_status":"1,Normal","pair_length":"1,16","pair_distance_to_fault":"1,none"},...]`). */
    fun parseWebUiCdt(json: String?): CdtDiagnostics? {
        val arr = parseAnyJson(json) as? JSONArray ?: return null
        val pairs = mutableListOf<CdtPair>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val pair = stripIndexPrefix(obj.optString("pair")) ?: continue
            val status = stripIndexPrefix(obj.optString("pair_status")) ?: "unknown"
            val length = stripIndexPrefix(obj.optString("pair_length"))
            val fault = stripIndexPrefix(obj.optString("pair_distance_to_fault"))
            pairs.add(CdtPair(pair = pair, lengthM = length, status = status, fault = fault))
        }
        return if (pairs.isEmpty()) null else CdtDiagnostics(pairs = pairs)
    }

    /** Parses `/data/network_status_neighbor_cell_parameters.json`. */
    fun parseWebUiNeighbors(json: String?): List<NeighborCell> {
        val arr = parseAnyJson(json) as? JSONArray ?: return emptyList()
        val list = mutableListOf<NeighborCell>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val pci = cleanValue(obj.optString("physical_cell_id")) ?: continue
            val arfcn = cleanValue(obj.optString("nr_earcn")) ?: cleanValue(obj.optString("nr_arfcn")) ?: continue
            if (pci == "0" && arfcn == "0") continue
            val rsrp = cleanValue(obj.optString("ss_rsrp"))
                ?.replace(Regex("\\s*dBm", RegexOption.IGNORE_CASE), "")
                ?.toDoubleOrNull()?.roundToInt()
            val rsrq = cleanValue(obj.optString("ss_rsrq"))
                ?.replace(Regex("\\s*dB", RegexOption.IGNORE_CASE), "")
                ?.toDoubleOrNull()?.roundToInt()
            val band = cleanValue(obj.optString("band")) ?: inferNrBand(arfcn)
            list.add(NeighborCell(pci = pci, arfcn = arfcn, rsrp = rsrp, rsrq = rsrq, band = band))
        }
        return list
    }

    /** Parses `/data/settings_cellular_cell_lock.json`. */
    fun parseWebUiCellLock(json: String?): String? {
        val node = parseAnyJson(json) ?: return null
        val enabled = findJsonValue(node, "cell_lock_enable") ?: return null
        return if (enabled == "1") {
            val pci = findJsonValue(node, "cell_lock_pci").orEmpty()
            val arfcn = findJsonValue(node, "cell_lock_arfcn").orEmpty()
            if (pci.isNotEmpty() || arfcn.isNotEmpty()) "$pci / $arfcn" else "LOCKED"
        } else {
            "UNLOCK"
        }
    }

    fun parseWebUiDeviceInfo(
        deviceJson: String?,
        connJson: String?,
        firewallStatus: String?,
    ): DeviceHardwareInfo? {
        val d = parseAnyJson(deviceJson)
        val c = parseAnyJson(connJson)
        if (d == null && c == null) return null
        return DeviceHardwareInfo(
            model = findJsonValue(d, "device_model"),
            swVersion = findJsonValue(d, "sw_version"),
            hwVersion = findJsonValue(d, "hw_version"),
            serialNumber = findJsonValue(d, "serial_number"),
            imei = findJsonValue(d, "imei"),
            imsi = findJsonValue(d, "imsi"),
            msisdn = findJsonValue(d, "msisdn"),
            iccid = findJsonValue(d, "iccid"),
            eid = findJsonValue(d, "eid"),
            macAddress = findJsonValue(d, "primary_mac_id"),
            supportedBands = findJsonValue(d, "supported_bands"),
            operatorName = findJsonValue(c, "operator_name"),
            connectionStatus = findJsonValue(c, "connection_status"),
            connectionDuration = findJsonValue(c, "connection_duration"),
            hostName = findJsonValue(c, "host_name"),
            firewallStatus = firewallStatus,
            swCreationDate = findJsonValue(d, "sw_creation_date"),
        )
    }

    fun parseWebUiWan(wanJson: String?): WanNetworkInfo? {
        val w = parseAnyJson(wanJson) ?: return null
        if (!hasAnyKey(w, "ipv4_ipaddr", "ipv6_ipaddr")) return null
        return WanNetworkInfo(
            ipv4Addr = findJsonValue(w, "ipv4_ipaddr"),
            ipv4Gateway = findJsonValue(w, "ipv4_default_gateway"),
            ipv4Dns = findJsonValue(w, "ipv4_primary_dns"),
            ipv6Addr = findJsonValue(w, "ipv6_ipaddr"),
            ipv6Prefix = findJsonValue(w, "ipv6_prefix_length")?.replace("\\/", "/"),
            ipv6Dns = findJsonValue(w, "ipv6_primary_dns"),
            clatIp = findJsonValue(w, "ipv6_clat_ipaddr"),
        )
    }

    fun parseWebUiLanClients(clientsJson: String?): List<ConnectedLanClient> {
        val arr = parseAnyJson(clientsJson) as? JSONArray ?: return emptyList()
        val out = mutableListOf<ConnectedLanClient>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val ip = stripIndexPrefix(obj.optString("ip")) ?: continue
            out.add(
                ConnectedLanClient(
                    deviceType = stripIndexPrefix(obj.optString("device_type")) ?: "lan",
                    ip = ip,
                    mac = stripIndexPrefix(obj.optString("mac")).orEmpty(),
                    hostname = stripIndexPrefix(obj.optString("hostname")) ?: ip,
                    leaseTime = stripIndexPrefix(obj.optString("lease_time")).orEmpty(),
                )
            )
        }
        return out
    }

    // ---- Telnet Output Parsers ----

    /** Parses `cricli cell_location` preferring NR5G Info over LTE Info. Returns (tac, globalCellId). */
    fun parseCellLocation(raw: String): Pair<String?, String?> {
        var section = ""
        var nrTac: String? = null
        var nrCid: String? = null
        var lteTac: String? = null
        var lteCid: String? = null
        var fallbackTac: String? = null
        var fallbackCid: String? = null

        raw.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            when {
                line.contains("NR5G Info", ignoreCase = true) -> section = "nr5g"
                line.contains("LTE Info", ignoreCase = true) -> section = "lte"
                line.startsWith("tac:", ignoreCase = true) -> {
                    val v = cleanValue(line.substringAfter(":"))
                    when (section) {
                        "nr5g" -> nrTac = v
                        "lte" -> lteTac = v
                        else -> if (fallbackTac == null) fallbackTac = v
                    }
                }
                line.startsWith("global cell id:", ignoreCase = true) -> {
                    val v = cleanValue(line.substringAfter(":"))
                    when (section) {
                        "nr5g" -> nrCid = v
                        "lte" -> lteCid = v
                        else -> if (fallbackCid == null) fallbackCid = v
                    }
                }
            }
        }
        val tac = listOfNotNull(nrTac, lteTac, fallbackTac).firstOrNull { it != "0" }
        val cid = listOfNotNull(nrCid, lteCid, fallbackCid).firstOrNull { it != "0" }
        return tac to cid
    }

    fun parseTimingAdvance(raw: String): Int? {
        val m = Regex("TIMING ADVANCE:\\s*(-?\\d+)", RegexOption.IGNORE_CASE).find(raw)
        return m?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it >= 0 }
    }

    fun parseLockStatus(raw: String): String? {
        val line = raw.lineSequence()
            .firstOrNull { it.trim().startsWith("NR5G cell config type:", ignoreCase = true) }
            ?: return null
        return cleanValue(line.substringAfter(":"))
    }

    /**
     * Parses `AT+BNRCELLH=?` / `AT+QENG="servingcell"` matching all 3 formats in `build_nearby_cells_json`.
     * Also injects/tags active Serving (PCC) and Secondary (SCC) cells and sorts Serving -> Secondary -> strongest RSRP.
     */
    fun parseNeighbors(
        raw: String,
        servingPci: String? = null,
        servingArfcn: String? = null,
        servingRsrp: Int? = null,
        servingRsrq: Int? = null,
        sccPci: String? = null,
        sccArfcn: String? = null,
        sccRsrp: Int? = null,
        sccRsrq: Int? = null,
    ): List<NeighborCell> {
        val seen = LinkedHashMap<String, NeighborCell>()

        fun addCell(pci: String, arfcn: String, rsrp: Int?, rsrq: Int?) {
            if (arfcn == "0" && pci == "0") return
            val key = "${pci}_$arfcn"
            if (!seen.containsKey(key)) {
                seen[key] = NeighborCell(
                    pci = pci,
                    arfcn = arfcn,
                    rsrp = rsrp,
                    rsrq = rsrq,
                    band = inferNrBand(arfcn),
                )
            }
        }

        val fiveField = Regex("^(\\d+)\\s+(\\d+)\\s+(\\d+)\\s+(-?\\d+(?:\\.\\d+)?)\\s+(-?\\d+(?:\\.\\d+)?)")
        val fourField = Regex("^(\\d+)\\s+(\\d+)\\s+(-?\\d+(?:\\.\\d+)?)\\s+(-?\\d+(?:\\.\\d+)?)")

        raw.lineSequence().forEach { rawLine ->
            val line = rawLine.trim().trimEnd('\r')
            if (line.isEmpty()) return@forEach

            val m5 = fiveField.find(line)
            if (m5 != null) {
                val arfcn = m5.groupValues[2]
                val pci = m5.groupValues[3]
                val rsrp = m5.groupValues[4].toDoubleOrNull()?.roundToInt()
                val rsrq = m5.groupValues[5].toDoubleOrNull()?.roundToInt()
                addCell(pci, arfcn, rsrp, rsrq)
                return@forEach
            }

            val m4 = fourField.find(line)
            if (m4 != null) {
                val arfcn = m4.groupValues[1]
                val pci = m4.groupValues[2]
                val rsrp = m4.groupValues[3].toDoubleOrNull()?.roundToInt()
                val rsrq = m4.groupValues[4].toDoubleOrNull()?.roundToInt()
                addCell(pci, arfcn, rsrp, rsrq)
                return@forEach
            }

            val tokens = line.replace(',', ' ').replace(':', ' ').split(Regex("\\s+")).filter { it.isNotEmpty() }
            for (i in 0..tokens.size - 4) {
                val a = tokens[i]
                val b = tokens[i + 1]
                val c = tokens[i + 2]
                val d = tokens[i + 3]
                if (a.all { it.isDigit() } && b.all { it.isDigit() } && Regex("^-?\\d").containsMatchIn(c)) {
                    var pci = a
                    var arfcn = b
                    val pciNum = pci.toLongOrNull() ?: 0L
                    val arfcnNum = arfcn.toLongOrNull() ?: 0L
                    if (pciNum > 10000 && arfcnNum <= 1008) {
                        val tmp = pci
                        pci = arfcn
                        arfcn = tmp
                    }
                    val rsrp = c.toDoubleOrNull()?.roundToInt()
                    val rsrq = d.toDoubleOrNull()?.roundToInt()
                    addCell(pci, arfcn, rsrp, rsrq)
                    break
                }
            }
        }

        return mergeAndSortNeighbors(
            cells = seen.values.toList(),
            servingPci = servingPci,
            servingArfcn = servingArfcn,
            servingRsrp = servingRsrp,
            servingRsrq = servingRsrq,
            sccPci = sccPci,
            sccArfcn = sccArfcn,
            sccRsrp = sccRsrp,
            sccRsrq = sccRsrq,
        )
    }

    fun mergeAndSortNeighbors(
        cells: List<NeighborCell>,
        servingPci: String?,
        servingArfcn: String?,
        servingRsrp: Int?,
        servingRsrq: Int?,
        sccPci: String?,
        sccArfcn: String?,
        sccRsrp: Int?,
        sccRsrq: Int?,
    ): List<NeighborCell> {
        val list = cells.map { it.copy() }.toMutableList()
        val sPci = cleanValue(servingPci)
        val sArfcn = cleanValue(servingArfcn)
        if (sPci != null && sArfcn != null) {
            val idx = list.indexOfFirst { it.pci == sPci && it.arfcn == sArfcn }
            if (idx >= 0) {
                list[idx] = list[idx].copy(isServing = true)
            } else {
                list.add(0, NeighborCell(sPci, sArfcn, servingRsrp, servingRsrq, inferNrBand(sArfcn), isServing = true))
            }
        }

        val cPci = cleanValue(sccPci)
        val cArfcn = cleanValue(sccArfcn)
        if (cPci != null && cArfcn != null) {
            val idx = list.indexOfFirst { it.pci == cPci && it.arfcn == cArfcn }
            if (idx >= 0) {
                if (!list[idx].isServing) list[idx] = list[idx].copy(isSecondary = true)
            } else {
                list.add(NeighborCell(cPci, cArfcn, sccRsrp, sccRsrq, inferNrBand(cArfcn), isSecondary = true))
            }
        }

        return list.sortedWith(
            compareByDescending<NeighborCell> { it.isServing }
                .thenByDescending { it.isSecondary }
                .thenByDescending { it.rsrp ?: Int.MIN_VALUE }
        )
    }

    /** Parses Realtek PHY Cable Diagnostics (`cdt_poe` / `cdt`). */
    fun parseCdt(raw: String): CdtDiagnostics? {
        var speed: String? = null
        val pairs = mutableListOf<CdtPair>()
        val pairRegex = Regex("^(\\d-\\d)\\s+(\\S+)\\s+(\\S+)\\s*(\\S*)")

        raw.lineSequence().forEach { rawLine ->
            val line = rawLine.trim().trimEnd('\r')
            if (line.isEmpty()) return@forEach
            Regex("link speed:(\\d+)", RegexOption.IGNORE_CASE).find(line)?.let {
                speed = it.groupValues[1]
            }
            pairRegex.find(line)?.let { m ->
                pairs.add(
                    CdtPair(
                        pair = m.groupValues[1],
                        lengthM = cleanValue(m.groupValues[2]),
                        status = m.groupValues[3],
                        fault = cleanValue(m.groupValues[4]),
                    )
                )
            }
        }
        return if (pairs.isEmpty()) null else CdtDiagnostics(speedMbps = speed, pairs = pairs)
    }

    fun friendlySensorName(rawType: String?, fallbackZone: String): String {
        val raw = cleanValue(rawType) ?: return fallbackZone
        val tokens = raw.split('-').filter { it.isNotEmpty() && !it.equals("usr", ignoreCase = true) }
        if (tokens.isEmpty()) return raw
        return tokens.joinToString(" ") { tok ->
            SENSOR_NAME_MAP[tok.lowercase(Locale.US)]
                ?: tok.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
        }
    }

    fun parseThermalZones(raw: String): List<ThermalZone> {
        val out = mutableListOf<ThermalZone>()
        raw.lineSequence().forEach { line ->
            val t = line.trim().trimEnd('\r')
            if (!t.startsWith("TZ:")) return@forEach
            val parts = t.split(":")
            if (parts.size < 4) return@forEach
            val zone = parts[1].trim()
            val rawType = parts[2].trim()
            val milli = parts[3].trim().toDoubleOrNull() ?: return@forEach
            val tempC = (milli / 100.0).roundToInt() / 10.0
            out.add(ThermalZone(zone = zone, rawType = rawType, label = friendlySensorName(rawType, zone), tempC = tempC))
        }
        return out
    }

    private data class StatSample(
        val cpuNums: List<Long>,
        val ctxt: Long,
        val intr: Long,
        val procsRunning: Int?,
    )

    private fun parseStatSample(raw: String): StatSample? {
        var cpuNums: List<Long>? = null
        var ctxt = 0L
        var intr = 0L
        var running: Int? = null
        raw.lineSequence().forEach { line ->
            val t = line.trim()
            when {
                t.startsWith("cpu ") -> {
                    cpuNums = t.removePrefix("cpu").trim().split(Regex("\\s+")).mapNotNull { it.toLongOrNull() }
                }
                t.startsWith("ctxt ") -> ctxt = t.substringAfter(" ").trim().toLongOrNull() ?: 0L
                t.startsWith("intr ") -> intr = t.substringAfter(" ").trim().split(Regex("\\s+")).firstOrNull()?.toLongOrNull() ?: 0L
                t.startsWith("procs_running ") -> running = t.substringAfter(" ").trim().toIntOrNull()
            }
        }
        val nums = cpuNums ?: return null
        return StatSample(nums, ctxt, intr, running)
    }

    fun parseProcStatDelta(
        stat1Raw: String,
        stat2Raw: String,
        cores: Int? = null,
        model: String? = null,
        loadAvgRaw: String? = null,
    ): CpuStats? {
        val s1 = parseStatSample(stat1Raw) ?: return null
        val s2 = parseStatSample(stat2Raw) ?: return null
        val a = LongArray(8) { i -> s1.cpuNums.getOrElse(i) { 0L } }
        val b = LongArray(8) { i -> s2.cpuNums.getOrElse(i) { 0L } }
        val t1 = a.sum()
        val t2 = b.sum()
        val dt = (t2 - t1).toDouble()
        if (dt <= 0.0) return null

        fun pct(idx: Int) = (((b[idx] - a[idx]) * 100.0 / dt) * 10.0).roundToInt() / 10.0

        val idle = pct(3)
        val total = ((100.0 - idle).coerceIn(0.0, 100.0) * 10.0).roundToInt() / 10.0
        val loadParts = loadAvgRaw?.trim()?.split(Regex("\\s+")).orEmpty()
        val tasksParts = loadParts.getOrNull(3)?.split("/")

        return CpuStats(
            totalPct = total,
            userPct = pct(0),
            nicePct = pct(1),
            systemPct = pct(2),
            idlePct = idle,
            iowaitPct = pct(4),
            irqPct = pct(5),
            softirqPct = pct(6),
            stealPct = pct(7),
            cores = cores,
            model = cleanValue(model),
            ctxtRate = (s2.ctxt - s1.ctxt).coerceAtLeast(0L),
            intrRate = (s2.intr - s1.intr).coerceAtLeast(0L),
            procsRunning = s2.procsRunning ?: tasksParts?.getOrNull(0)?.toIntOrNull(),
            tasksTotal = tasksParts?.getOrNull(1)?.toIntOrNull(),
            load1 = loadParts.getOrNull(0),
            load5 = loadParts.getOrNull(1),
            load15 = loadParts.getOrNull(2),
        )
    }

    fun parseMemInfo(raw: String): MemoryStats? {
        val map = mutableMapOf<String, Long>()
        raw.lineSequence().forEach { line ->
            val m = Regex("^(\\w+):\\s*(\\d+)").find(line.trim())
            if (m != null) {
                map[m.groupValues[1]] = m.groupValues[2].toLongOrNull() ?: 0L
            }
        }
        val total = map["MemTotal"] ?: return null
        if (total <= 0L) return null
        val free = map["MemFree"] ?: 0L
        val buffers = map["Buffers"] ?: 0L
        val cached = map["Cached"] ?: 0L
        val avail = map["MemAvailable"] ?: (free + buffers + cached)
        val used = (total - avail).coerceAtLeast(0L)
        val pct = ((used * 100.0 / total) * 10.0).roundToInt() / 10.0
        val swapTotal = map["SwapTotal"] ?: 0L
        val swapFree = map["SwapFree"] ?: 0L
        val swapUsed = (swapTotal - swapFree).coerceAtLeast(0L)
        return MemoryStats(
            totalKb = total,
            usedKb = used,
            usedPct = pct,
            freeKb = free,
            cachedKb = cached,
            buffersKb = buffers,
            swapTotalKb = swapTotal,
            swapUsedKb = swapUsed,
        )
    }

    /** Telnet modem fallback (`AT+BNRINFO`, `AT+NRCAINFO`, `cricli band`) if WebUI is unavailable. */
    fun parseTelnetModemFallback(
        bnrInfo: String,
        nrcaInfo: String,
        criBand: String,
        tac: String?,
        globalCellId: String?,
        timingAdvance: Int?,
        productName: String?,
    ): OduSnapshot? {
        if (bnrInfo.isBlank() && criBand.isBlank()) return null
        val pci = Regex("PCI:\\s*(\\d+)", RegexOption.IGNORE_CASE).find(bnrInfo)?.groupValues?.getOrNull(1)
        val arfcn = Regex("ARFCN:\\s*(\\d+)", RegexOption.IGNORE_CASE).find(bnrInfo)?.groupValues?.getOrNull(1)
        val band = Regex("Band:\\s*(n?\\d+)", RegexOption.IGNORE_CASE).find(bnrInfo)?.groupValues?.getOrNull(1)
            ?: Regex("n\\d+").find(criBand)?.value
        val rsrp = Regex("RSRP:\\s*(-?\\d+)", RegexOption.IGNORE_CASE).find(bnrInfo)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val rsrq = Regex("RSRQ:\\s*(-?\\d+)", RegexOption.IGNORE_CASE).find(bnrInfo)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val sinr = Regex("SINR:\\s*(-?\\d+)", RegexOption.IGNORE_CASE).find(bnrInfo)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val bw = Regex("BW:\\s*(\\d+\\s*MHz)", RegexOption.IGNORE_CASE).find(bnrInfo)?.groupValues?.getOrNull(1)

        if (pci == null && rsrp == null && band == null) return null

        val sccPci = Regex("SCC.*?PCI[:=]\\s*(\\d+)", RegexOption.IGNORE_CASE).find(nrcaInfo)?.groupValues?.getOrNull(1)
        val sccBand = Regex("SCC.*?Band[:=]\\s*(n?\\d+)", RegexOption.IGNORE_CASE).find(nrcaInfo)?.groupValues?.getOrNull(1)
        val secondary = if (sccPci != null || sccBand != null) {
            CellMetrics(band = sccBand, pci = sccPci)
        } else null

        val bars = when {
            rsrp == null -> null
            rsrp >= -85 -> 4
            rsrp >= -95 -> 3
            rsrp >= -105 -> 2
            rsrp >= -115 -> 1
            else -> 0
        }

        return OduSnapshot(
            hardwareName = cleanValue(productName) ?: "SERCOMM JODU5164X",
            linkState = OduLinkState.ONLINE,
            operatingMode = "SA",
            signalBars = bars,
            signalScorePct = signalQualityPercent(rsrp),
            primaryCell = CellMetrics(
                band = band,
                bandwidthMhz = bw,
                arfcn = arfcn,
                pci = pci,
                rsrp = rsrp,
                rsrq = rsrq,
                sinr = sinr,
            ),
            secondaryCell = secondary,
            tac = tac,
            globalCellId = globalCellId,
            timingAdvance = timingAdvance,
        )
    }
}
