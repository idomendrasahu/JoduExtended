package com.joduextended.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.joduextended.app.audio.AimingBeeper
import com.joduextended.app.db.DataUsageLogEntity
import com.joduextended.app.db.OduDatabase
import com.joduextended.app.db.OduDeviceEntity
import com.joduextended.app.db.SignalSampleEntity
import com.joduextended.app.net.KeystoreCrypto
import com.joduextended.app.net.SocketTelnetClient
import com.joduextended.app.net.TrustAllHttpsClient
import com.joduextended.app.ops.DataWindowUsage
import com.joduextended.app.ops.DemoJodu5164xOnyxDriver
import com.joduextended.app.ops.DiagCommandId
import com.joduextended.app.ops.DiagnosticsInfo
import com.joduextended.app.ops.Jodu5164xOnyxDriver
import com.joduextended.app.ops.NeighborCell
import com.joduextended.app.ops.OduCommandResult
import com.joduextended.app.ops.OduCredentials
import com.joduextended.app.ops.OduDriver
import com.joduextended.app.ops.OduLinkState
import com.joduextended.app.ops.OduSnapshot
import com.joduextended.app.ops.WidgetId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TerminalEntry(
    val command: String,
    val output: String,
    val ok: Boolean,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class DeviceDraft(
    val id: Long = 0,
    val name: String = "JODU5164x",
    val host: String = "192.168.225.1",
    val webUser: String = "Admin",
    val webPassword: String = "",
    val telnetEnabled: Boolean = false,
    val telnetPort: Int = 23,
    val telnetUser: String = "",
    val telnetPassword: String = "",
    val pollIntervalSec: Int = 3,
)

private data class DataSamplePoint(val tsMs: Long, val totalBytes: Long)

class OduStore(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val db = OduDatabase.get(context)
    private val dao = db.dao()
    private val crypto = KeystoreCrypto()
    private val prefs = OduPreferences(context)
    private val beeper = AimingBeeper()

    val savedDevicesFlow: Flow<List<OduDeviceEntity>> = dao.observeDevices()

    var activeDevice by mutableStateOf<OduDeviceEntity?>(null); private set
    var isDemoMode by mutableStateOf(false); private set
    var isPaused by mutableStateOf(false); private set
    var isScanning by mutableStateOf(false); private set
    var isExecutingAction by mutableStateOf(false); private set
    var bannerMessage by mutableStateOf<String?>(null); private set

    // Theme & Modular Widgets
    var themeMode by mutableStateOf(prefs.loadThemeMode()); private set
    var visibleWidgets by mutableStateOf(prefs.loadVisibleWidgets()); private set
    var widgetOrder by mutableStateOf(prefs.loadWidgetOrder()); private set
    var discoverDismissed by mutableStateOf(prefs.isDiscoverDismissed()); private set

    // Reboot recovery tracker
    var rebootInProgress by mutableStateOf(false); private set
    private var rebootSawOffline = false
    private var rebootTimeoutJob: Job? = null

    // Aiming Mode state
    var aimingActive by mutableStateOf(false); private set
    var aimingAudioMuted by mutableStateOf(true); private set
    var aimingStartRsrp by mutableStateOf<Int?>(null); private set
    var aimingPeakRsrp by mutableStateOf<Int?>(null); private set
    var aimingPeakSinr by mutableStateOf<Int?>(null); private set
    var aimingInitialPci by mutableStateOf<String?>(null); private set

    var snapshot by mutableStateOf(
        OduSnapshot(
            hardwareName = "SERCOMM JODU5164X",
            linkState = OduLinkState.IDLE,
        )
    ); private set

    val neighbors = mutableStateListOf<NeighborCell>()
    val terminalEntries = mutableStateListOf<TerminalEntry>()
    val diagResults = mutableStateListOf<Pair<DiagCommandId, OduCommandResult>>()
    val rsrpSpark = mutableStateListOf<Float>()
    val sinrSpark = mutableStateListOf<Float>()
    val cpuSpark = mutableStateListOf<Float>()
    val memSpark = mutableStateListOf<Float>()

    private val dataHistory = ArrayDeque<DataSamplePoint>()
    var dataWindows by mutableStateOf<List<DataWindowUsage>>(emptyList()); private set

    private var activeDriver: OduDriver? = null
    private var pollJob: Job? = null
    private var telnetJob: Job? = null
    private var lastSampleSavedMs = 0L
    private var lastDataLogSavedMs = 0L

    val demoSamples = mutableStateListOf<SignalSampleEntity>()
    val demoDataLogs = mutableStateListOf<DataUsageLogEntity>()

    fun clearBanner() {
        bannerMessage = null
    }

    fun showMessage(msg: String) {
        bannerMessage = msg
    }

    fun updateThemeMode(mode: OnyxThemeMode) {
        themeMode = mode
        prefs.saveThemeMode(mode)
    }

    fun setWidgetVisible(id: WidgetId, visible: Boolean) {
        val next = visibleWidgets.toMutableSet()
        if (visible) next.add(id) else next.remove(id)
        visibleWidgets = next
        prefs.saveVisibleWidgets(next)
    }

    fun saveWidgetLayout(widgets: Set<WidgetId>, order: List<WidgetId>) {
        visibleWidgets = widgets
        widgetOrder = order
        prefs.saveVisibleWidgets(widgets)
        prefs.saveWidgetOrder(order)
    }

    fun resetWidgetsToDefault() {
        val (defVis, defOrder) = prefs.resetWidgets()
        visibleWidgets = defVis
        widgetOrder = defOrder
        discoverDismissed = false
    }

    fun dismissDiscoverBanner() {
        discoverDismissed = true
        prefs.setDiscoverDismissed(true)
    }

    fun startDemo() {
        stopActiveSession()
        isDemoMode = true
        activeDevice = null
        isPaused = false
        clearHistories()
        val driver = DemoJodu5164xOnyxDriver()
        activeDriver = driver
        startLoops(driver, deviceId = null, pollIntervalSec = 3)
    }

    fun stopDemo() {
        if (!isDemoMode) return
        stopActiveSession()
        isDemoMode = false
        snapshot = OduSnapshot(linkState = OduLinkState.IDLE)
        clearHistories()
    }

    fun connectDevice(entity: OduDeviceEntity) {
        stopActiveSession()
        isDemoMode = false
        activeDevice = entity
        isPaused = false
        clearHistories()

        val creds = credentialsFromEntity(entity)
        snapshot = OduSnapshot(
            hardwareName = entity.name,
            linkState = OduLinkState.CONNECTING,
            statusMessage = "Connecting to ${creds.host}...",
            diagnostics = DiagnosticsInfo(
                webUiStatus = "connecting",
                telnetEnabled = creds.telnetEnabled,
                telnetStatus = if (creds.telnetEnabled) "pending" else "disabled",
            ),
        )

        val driver = buildDirectDriver(creds)
        activeDriver = driver
        startLoops(driver, deviceId = entity.id, pollIntervalSec = creds.pollIntervalSec)
    }

    private fun buildDirectDriver(creds: OduCredentials): Jodu5164xOnyxDriver {
        val https = TrustAllHttpsClient(host = creds.host, port = 443, scheme = "https")
        val httpFallback = TrustAllHttpsClient(host = creds.host, port = 80, scheme = "http")
        val telnet = if (creds.telnetEnabled) {
            SocketTelnetClient(
                host = creds.host,
                port = creds.telnetPort,
                username = creds.telnetUser,
                password = creds.telnetPassword,
            )
        } else null
        return Jodu5164xOnyxDriver(creds, https, httpFallback, telnet)
    }

    private fun startLoops(driver: OduDriver, deviceId: Long?, pollIntervalSec: Int) {
        pollJob?.cancel()
        telnetJob?.cancel()

        telnetJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                if (!isPaused) {
                    runCatching { driver.refreshTelnet(visibleWidgets, aimingActive) }
                }
                delay(15_000L)
            }
        }

        pollJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                if (!isPaused) {
                    val snap = runCatching { driver.poll(visibleWidgets, aimingActive) }
                        .getOrElse { err ->
                            OduSnapshot(
                                hardwareName = activeDevice?.name ?: "SERCOMM JODU5164X",
                                linkState = OduLinkState.OFFLINE,
                                statusMessage = err.message ?: "Polling error",
                            )
                        }
                    launch(Dispatchers.Main) {
                        applySnapshot(snap, deviceId)
                    }
                }
                val delayMs = if (aimingActive) 1_000L else (pollIntervalSec.coerceIn(1, 10) * 1000L)
                delay(delayMs)
            }
        }
    }

    private fun applySnapshot(snap: OduSnapshot, deviceId: Long?) {
        if (rebootInProgress) {
            if (snap.linkState == OduLinkState.OFFLINE) {
                rebootSawOffline = true
            } else if (rebootSawOffline && snap.linkState == OduLinkState.ONLINE) {
                rebootInProgress = false
                rebootSawOffline = false
                rebootTimeoutJob?.cancel()
                bannerMessage = "ODU is back online!"
            }
        }

        snapshot = snap
        neighbors.clear()
        neighbors.addAll(snap.neighbors)

        if (snap.linkState == OduLinkState.ONLINE) {
            snap.primaryCell.rsrp?.let { rsrp ->
                rsrpSpark.add(rsrp.toFloat())
                if (rsrpSpark.size > 120) rsrpSpark.removeAt(0)
            }
            snap.primaryCell.sinr?.let { sinr ->
                sinrSpark.add(sinr.toFloat())
                if (sinrSpark.size > 120) sinrSpark.removeAt(0)
            }
            snap.cpu?.totalPct?.let { pct ->
                cpuSpark.add(pct.toFloat())
                if (cpuSpark.size > 300) cpuSpark.removeAt(0)
            }
            snap.memory?.usedPct?.let { pct ->
                memSpark.add(pct.toFloat())
                if (memSpark.size > 300) memSpark.removeAt(0)
            }
            updateDataUsageWindows(snap)
            if (aimingActive) {
                updateAimingSession(snap)
            }
            val now = System.currentTimeMillis()
            if (now - lastSampleSavedMs >= 10_000L) {
                lastSampleSavedMs = now
                val maxTemp = snap.thermals.maxOfOrNull { it.tempC }
                val memUsedMb = snap.memory?.usedKb?.div(1024L)
                val sample = SignalSampleEntity(
                    deviceId = deviceId ?: 0L,
                    timestampMs = now,
                    rsrp = snap.primaryCell.rsrp,
                    rsrq = snap.primaryCell.rsrq,
                    sinr = snap.primaryCell.sinr,
                    band = snap.primaryCell.band,
                    pci = snap.primaryCell.pci,
                    arfcn = snap.primaryCell.arfcn,
                    maxTempC = maxTemp,
                    cpuPct = snap.cpu?.totalPct,
                    memUsedMb = memUsedMb,
                )
                if (deviceId != null) {
                    scope.launch(Dispatchers.IO) { dao.insertSample(sample) }
                } else if (isDemoMode) {
                    demoSamples.add(0, sample)
                    if (demoSamples.size > 120) demoSamples.removeAt(demoSamples.lastIndex)
                }
            }

            // Persist local Data Usage Monitoring log every 30s (or on first sample)
            val du = snap.dataUsage
            val sentBytes = du?.dataSentBytes
            val recvBytes = du?.dataReceivedBytes
            if (sentBytes != null && recvBytes != null && (lastDataLogSavedMs == 0L || now - lastDataLogSavedMs >= 30_000L)) {
                lastDataLogSavedMs = now
                if (deviceId != null) {
                    scope.launch(Dispatchers.IO) {
                        val prev = dao.latestDataLog(deviceId)
                        val dSent = if (prev != null && sentBytes >= prev.sentBytes) sentBytes - prev.sentBytes else 0L
                        val dRecv = if (prev != null && recvBytes >= prev.receivedBytes) recvBytes - prev.receivedBytes else 0L
                        dao.insertDataLog(
                            DataUsageLogEntity(
                                deviceId = deviceId,
                                timestampMs = now,
                                sentBytes = sentBytes,
                                receivedBytes = recvBytes,
                                deltaSentBytes = dSent,
                                deltaReceivedBytes = dRecv,
                                sentLabel = du.dataSentLabel ?: "0 B",
                                receivedLabel = du.dataReceivedLabel ?: "0 B",
                                dlRateLabel = du.dlAvgRate,
                                ulRateLabel = du.ulAvgRate,
                                packetLoss = du.packetLoss,
                            )
                        )
                    }
                } else if (isDemoMode) {
                    val prev = demoDataLogs.firstOrNull()
                    val dSent = if (prev != null && sentBytes >= prev.sentBytes) sentBytes - prev.sentBytes else 0L
                    val dRecv = if (prev != null && recvBytes >= prev.receivedBytes) recvBytes - prev.receivedBytes else 0L
                    demoDataLogs.add(
                        0,
                        DataUsageLogEntity(
                            deviceId = 0L,
                            timestampMs = now,
                            sentBytes = sentBytes,
                            receivedBytes = recvBytes,
                            deltaSentBytes = dSent,
                            deltaReceivedBytes = dRecv,
                            sentLabel = du.dataSentLabel ?: "0 B",
                            receivedLabel = du.dataReceivedLabel ?: "0 B",
                            dlRateLabel = du.dlAvgRate,
                            ulRateLabel = du.ulAvgRate,
                            packetLoss = du.packetLoss,
                        )
                    )
                    if (demoDataLogs.size > 120) demoDataLogs.removeAt(demoDataLogs.lastIndex)
                }
            }
        }
    }

    private fun updateDataUsageWindows(snap: OduSnapshot) {
        val sent = snap.dataUsage?.dataSentBytes
        val recv = snap.dataUsage?.dataReceivedBytes
        val total = if (sent != null && recv != null) sent + recv else return
        val now = System.currentTimeMillis()
        val last = dataHistory.lastOrNull()
        if (last == null || now - last.tsMs >= 60_000L) {
            dataHistory.addLast(DataSamplePoint(now, total))
            val cutoff = now - 24L * 60L * 60L * 1000L
            while (dataHistory.isNotEmpty() && dataHistory.first().tsMs < cutoff) {
                dataHistory.removeFirst()
            }
        }

        val windows = listOf(
            "Last 5 min" to 5L * 60L * 1000L,
            "Last 1 hour" to 60L * 60L * 1000L,
            "Last 5 hours" to 5L * 60L * 60L * 1000L,
            "Last 24 hours" to 24L * 60L * 60L * 1000L,
        )
        dataWindows = windows.map { (label, ms) ->
            val first = dataHistory.firstOrNull()
            if (first == null) {
                DataWindowUsage(label, null)
            } else {
                val targetTs = now - ms
                val candidate = dataHistory.firstOrNull { it.tsMs >= targetTs } ?: first
                val delta = (total - candidate.totalBytes).coerceAtLeast(0L)
                DataWindowUsage(
                    label = label,
                    bytes = delta,
                    fullWindow = first.tsMs <= targetTs,
                    elapsedSec = (now - first.tsMs) / 1000L,
                )
            }
        }
    }

    // ---- Aiming Mode ----

    fun enterAimingMode() {
        aimingActive = true
        aimingStartRsrp = snapshot.primaryCell.rsrp
        aimingPeakRsrp = snapshot.primaryCell.rsrp
        aimingPeakSinr = snapshot.primaryCell.sinr
        aimingInitialPci = snapshot.primaryCell.pci
        refreshNow()
    }

    fun exitAimingMode() {
        aimingActive = false
        aimingAudioMuted = true
    }

    fun toggleAimingAudio() {
        aimingAudioMuted = !aimingAudioMuted
        if (!aimingAudioMuted) {
            scope.launch { beeper.playBeep(snapshot.primaryCell.rsrp) }
        }
    }

    fun resetAimingPeak() {
        aimingStartRsrp = snapshot.primaryCell.rsrp
        aimingPeakRsrp = snapshot.primaryCell.rsrp
        aimingPeakSinr = snapshot.primaryCell.sinr
        aimingInitialPci = snapshot.primaryCell.pci
        bannerMessage = "Peak memory baseline reset."
    }

    private fun updateAimingSession(snap: OduSnapshot) {
        val curRsrp = snap.primaryCell.rsrp
        val curSinr = snap.primaryCell.sinr
        val curPci = snap.primaryCell.pci
        if (curRsrp != null) {
            if (aimingStartRsrp == null) aimingStartRsrp = curRsrp
            if (aimingPeakRsrp == null || curRsrp > aimingPeakRsrp!!) aimingPeakRsrp = curRsrp
        }
        if (curSinr != null) {
            if (aimingPeakSinr == null || curSinr > aimingPeakSinr!!) aimingPeakSinr = curSinr
        }
        if (aimingInitialPci == null && !curPci.isNullOrBlank()) {
            aimingInitialPci = curPci
        }
        if (!aimingAudioMuted) {
            scope.launch { beeper.playBeep(curRsrp) }
        }
    }

    // ---- Actions ----

    fun togglePause() {
        val driver = activeDriver ?: return
        isPaused = !isPaused
        if (isPaused) {
            scope.launch(Dispatchers.IO) {
                driver.releaseSession()
                launch(Dispatchers.Main) {
                    snapshot = snapshot.copy(
                        linkState = OduLinkState.PAUSED,
                        statusMessage = "Monitoring paused — native ODU WebUI session released",
                    )
                    bannerMessage = "WebUI session freed — you can now log into native ODU WebUI"
                }
            }
        } else {
            snapshot = snapshot.copy(linkState = OduLinkState.CONNECTING, statusMessage = "Resuming polling...")
            refreshNow()
        }
    }

    fun refreshNow() {
        val driver = activeDriver ?: return
        if (isPaused) return
        scope.launch(Dispatchers.IO) {
            runCatching { driver.refreshTelnet(visibleWidgets, aimingActive) }
            val snap = runCatching { driver.poll(visibleWidgets, aimingActive) }.getOrNull() ?: return@launch
            launch(Dispatchers.Main) {
                applySnapshot(snap, activeDevice?.id)
            }
        }
    }

    fun scanNeighbors() {
        val driver = activeDriver ?: return
        if (isScanning) return
        isScanning = true
        scope.launch(Dispatchers.IO) {
            val res = driver.scanNeighbors()
            launch(Dispatchers.Main) {
                isScanning = false
                res.onSuccess { list ->
                    val merged = com.joduextended.app.ops.OduParsers.mergeAndSortNeighbors(
                        cells = list,
                        servingPci = snapshot.primaryCell.pci,
                        servingArfcn = snapshot.primaryCell.arfcn,
                        servingRsrp = snapshot.primaryCell.rsrp,
                        servingRsrq = snapshot.primaryCell.rsrq,
                        sccPci = snapshot.secondaryCell?.pci,
                        sccArfcn = snapshot.secondaryCell?.arfcn,
                        sccRsrp = snapshot.secondaryCell?.rsrp,
                        sccRsrq = snapshot.secondaryCell?.rsrq,
                    )
                    neighbors.clear()
                    neighbors.addAll(merged)
                    bannerMessage = "Detected ${merged.size} cell(s)"
                }.onFailure { err ->
                    bannerMessage = err.message ?: "Neighbor scan failed"
                }
            }
        }
    }

    fun lockCell(pci: String, arfcn: String) {
        val driver = activeDriver ?: return
        if (isExecutingAction) return
        isExecutingAction = true
        scope.launch(Dispatchers.IO) {
            val res = driver.lockCell(pci, arfcn)
            launch(Dispatchers.Main) {
                isExecutingAction = false
                bannerMessage = if (res.ok) "Locked to PCI $pci / ARFCN $arfcn" else (res.error ?: "Cell lock failed")
                refreshNow()
            }
        }
    }

    fun unlockCell() {
        val driver = activeDriver ?: return
        if (isExecutingAction) return
        isExecutingAction = true
        scope.launch(Dispatchers.IO) {
            val res = driver.unlockCell()
            launch(Dispatchers.Main) {
                isExecutingAction = false
                bannerMessage = if (res.ok) "Cell lock cleared (Auto mode)" else (res.error ?: "Unlock failed")
                refreshNow()
            }
        }
    }

    fun runDiagnostic(cmd: DiagCommandId) {
        val driver = activeDriver ?: return
        if (isExecutingAction) return
        isExecutingAction = true
        scope.launch(Dispatchers.IO) {
            val res = driver.runDiagnostic(cmd)
            launch(Dispatchers.Main) {
                isExecutingAction = false
                diagResults.removeAll { it.first == cmd }
                diagResults.add(0, cmd to res)
            }
        }
    }

    fun runTerminalCommand(command: String) {
        val driver = activeDriver ?: return
        val trimmed = command.trim()
        if (trimmed.isEmpty() || isExecutingAction) return
        isExecutingAction = true
        scope.launch(Dispatchers.IO) {
            val res = driver.runTerminalCommand(trimmed)
            launch(Dispatchers.Main) {
                isExecutingAction = false
                terminalEntries.add(
                    0,
                    TerminalEntry(
                        command = trimmed,
                        output = if (res.ok) res.output else (res.error ?: "Command failed"),
                        ok = res.ok,
                    )
                )
            }
        }
    }

    fun rebootOdu() {
        val driver = activeDriver ?: return
        if (isExecutingAction) return
        isExecutingAction = true
        rebootInProgress = true
        rebootSawOffline = false
        rebootTimeoutJob?.cancel()
        rebootTimeoutJob = scope.launch {
            delay(180_000L)
            rebootInProgress = false
            rebootSawOffline = false
        }
        scope.launch(Dispatchers.IO) {
            val res = driver.reboot()
            launch(Dispatchers.Main) {
                isExecutingAction = false
                bannerMessage = if (res.ok) "Reboot command sent. Monitoring recovery..." else (res.error ?: "Reboot failed")
                if (!res.ok) {
                    rebootInProgress = false
                    rebootTimeoutJob?.cancel()
                }
            }
        }
    }

    // ---- Saved Devices ----

    fun saveDevice(draft: DeviceDraft, connectImmediately: Boolean = true) {
        scope.launch(Dispatchers.IO) {
            val entity = OduDeviceEntity(
                id = draft.id,
                name = draft.name.trim().ifEmpty { "JODU5164x" },
                host = draft.host.trim().ifEmpty { "192.168.225.1" },
                webUser = draft.webUser.trim().ifEmpty { "Admin" },
                sealedWebPassword = crypto.sealString(draft.webPassword),
                telnetEnabled = draft.telnetEnabled,
                telnetPort = draft.telnetPort,
                telnetUser = draft.telnetUser.trim(),
                sealedTelnetPassword = crypto.sealString(draft.telnetPassword),
                pollIntervalSec = draft.pollIntervalSec.coerceIn(1, 10),
            )
            val newId = dao.upsertDevice(entity)
            val saved = entity.copy(id = if (entity.id == 0L) newId else entity.id)
            if (connectImmediately) {
                launch(Dispatchers.Main) { connectDevice(saved) }
            }
        }
    }

    fun deleteDevice(id: Long) {
        scope.launch(Dispatchers.IO) {
            if (activeDevice?.id == id) {
                launch(Dispatchers.Main) {
                    stopActiveSession()
                    activeDevice = null
                    snapshot = OduSnapshot(linkState = OduLinkState.IDLE)
                }
            }
            dao.clearSamplesForDevice(id)
            dao.clearDataLogsForDevice(id)
            dao.deleteDevice(id)
        }
    }

    fun draftFromEntity(entity: OduDeviceEntity): DeviceDraft = DeviceDraft(
        id = entity.id,
        name = entity.name,
        host = entity.host,
        webUser = entity.webUser,
        webPassword = crypto.openString(entity.sealedWebPassword),
        telnetEnabled = entity.telnetEnabled,
        telnetPort = entity.telnetPort,
        telnetUser = entity.telnetUser,
        telnetPassword = crypto.openString(entity.sealedTelnetPassword),
        pollIntervalSec = entity.pollIntervalSec,
    )

    fun activeDeviceDraft(): DeviceDraft? = activeDevice?.let(::draftFromEntity)

    fun credentialsFromEntity(entity: OduDeviceEntity): OduCredentials = OduCredentials(
        host = entity.host,
        webUser = entity.webUser,
        webPassword = crypto.openString(entity.sealedWebPassword),
        telnetEnabled = entity.telnetEnabled,
        telnetPort = entity.telnetPort,
        telnetUser = entity.telnetUser,
        telnetPassword = crypto.openString(entity.sealedTelnetPassword),
        pollIntervalSec = entity.pollIntervalSec,
    )

    fun observeHistory(deviceId: Long): Flow<List<SignalSampleEntity>> = dao.observeSamples(deviceId)

    fun observeDataLogs(deviceId: Long): Flow<List<DataUsageLogEntity>> = dao.observeDataLogs(deviceId)

    fun clearDeviceHistory(deviceId: Long?) {
        if (deviceId != null) {
            scope.launch(Dispatchers.IO) {
                dao.clearSamplesForDevice(deviceId)
                dao.clearDataLogsForDevice(deviceId)
                launch(Dispatchers.Main) { bannerMessage = "Cleared saved signal & data usage logs" }
            }
        } else {
            demoSamples.clear()
            demoDataLogs.clear()
            bannerMessage = "Cleared demo logs"
        }
    }

    private fun clearHistories() {
        neighbors.clear()
        terminalEntries.clear()
        diagResults.clear()
        rsrpSpark.clear()
        sinrSpark.clear()
        cpuSpark.clear()
        memSpark.clear()
        dataHistory.clear()
        dataWindows = emptyList()
        demoSamples.clear()
        demoDataLogs.clear()
        lastSampleSavedMs = 0L
        lastDataLogSavedMs = 0L
    }

    private fun stopActiveSession() {
        pollJob?.cancel()
        telnetJob?.cancel()
        rebootTimeoutJob?.cancel()
        rebootInProgress = false
        aimingActive = false
        aimingAudioMuted = true
        val old = activeDriver
        activeDriver = null
        if (old != null) {
            scope.launch(Dispatchers.IO) { old.releaseSession() }
        }
    }
}
