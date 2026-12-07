package com.joduextended.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joduextended.app.data.DeviceDraft
import com.joduextended.app.data.OnyxThemeMode
import com.joduextended.app.ops.CdtPair
import com.joduextended.app.ops.DataWindowUsage
import com.joduextended.app.ops.NeighborCell
import com.joduextended.app.ops.OduLinkState
import com.joduextended.app.ops.OduParsers
import com.joduextended.app.ops.OduSnapshot
import com.joduextended.app.ops.WidgetId
import com.joduextended.app.ui.AlertBanner
import com.joduextended.app.ui.CircularArcGauge
import com.joduextended.app.ui.HorizontalProgressBar
import com.joduextended.app.ui.OduEditorDialog
import com.joduextended.app.ui.OnyxCard
import com.joduextended.app.ui.ParamRow
import com.joduextended.app.ui.SignalBarsMeter
import com.joduextended.app.ui.SparklineChart
import com.joduextended.app.ui.StatusBadge
import com.joduextended.app.ui.WidgetsCustomizerDialog
import com.joduextended.app.ui.blerColor
import com.joduextended.app.ui.linkStateColor
import com.joduextended.app.ui.rsrpColor
import com.joduextended.app.ui.rsrqColor
import com.joduextended.app.ui.scoreColor
import com.joduextended.app.ui.sinrColor
import com.joduextended.app.ui.speedColor
import com.joduextended.app.ui.tempColor
import com.joduextended.app.ui.theme.OnyxColors
import com.joduextended.app.ui.usagePctColor
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    snapshot: OduSnapshot,
    visibleWidgets: Set<WidgetId>,
    widgetOrder: List<WidgetId>,
    discoverDismissed: Boolean,
    isPaused: Boolean,
    isDemoMode: Boolean,
    rebootInProgress: Boolean,
    rsrpSpark: List<Float>,
    sinrSpark: List<Float>,
    cpuSpark: List<Float>,
    memSpark: List<Float>,
    dataWindows: List<DataWindowUsage>,
    activeDraft: DeviceDraft?,
    themeMode: OnyxThemeMode,
    onSelectThemeMode: (OnyxThemeMode) -> Unit,
    onSaveSettings: (DeviceDraft) -> Unit,
    onTogglePause: () -> Unit,
    onOpenAiming: () -> Unit,
    onSetWidgetVisible: (WidgetId, Boolean) -> Unit,
    onSaveLayout: (Set<WidgetId>, List<WidgetId>) -> Unit,
    onResetWidgets: () -> Unit,
    onDismissDiscover: () -> Unit,
    onRefreshNow: () -> Unit,
    onReboot: () -> Unit,
    onLockCell: (String, String) -> Unit,
    onUnlockCell: () -> Unit,
    onScanNeighbors: () -> Unit,
    onOpenDevices: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = OnyxColors.current
    var showWidgetsDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var confirmReboot by remember { mutableStateOf(false) }
    var cdtExpanded by remember { mutableStateOf(false) }
    var showManualLock by remember { mutableStateOf(false) }
    var pendingLock by remember { mutableStateOf<Pair<String, String>?>(null) }
    var confirmUnlock by remember { mutableStateOf(false) }

    if (snapshot.linkState == OduLinkState.IDLE) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Default.CellTower, contentDescription = null, tint = p.blue, modifier = Modifier.size(44.dp))
            Spacer(Modifier.height(12.dp))
            Text("No Active JODU5164x Session", color = p.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Select a saved JODU51641/51642 ODU or launch Demo Mode from the Devices tab.",
                color = p.textMuted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onOpenDevices,
                colors = ButtonDefaults.buttonColors(containerColor = p.blue),
            ) {
                Text("Go to Devices", fontWeight = FontWeight.Bold)
            }
        }
        return
    }

    val online = snapshot.linkState == OduLinkState.ONLINE
    val stateColor = linkStateColor(snapshot.linkState)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // WrtPulse-style clean top header card
        item {
            OnyxCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = snapshot.hardwareName,
                                color = p.textPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            StatusBadge(
                                text = if (isDemoMode) "DEMO" else snapshot.linkState.name,
                                color = stateColor,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        val modeLine = listOfNotNull(
                            snapshot.plmn,
                            snapshot.operatingMode?.let { "NR5G-$it" },
                            snapshot.rrcState,
                            snapshot.uptimeDisplay?.let { "Up $it" },
                        ).joinToString(" · ")
                        Text(
                            text = modeLine.ifEmpty { "Sercomm JODU5164x 5G ODU" },
                            color = p.textMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { showWidgetsDialog = true }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.DashboardCustomize, contentDescription = "Widgets", tint = p.textMuted, modifier = Modifier.size(19.dp))
                        }
                        IconButton(onClick = { showSettingsDialog = true }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = p.textMuted, modifier = Modifier.size(19.dp))
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onTogglePause,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, if (isPaused) p.amber.copy(alpha = 0.5f) else p.border),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = null,
                            tint = if (isPaused) p.amber else p.textPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isPaused) "Resume" else "Pause",
                            color = if (isPaused) p.amber else p.textPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenAiming,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, p.teal.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Default.Radar, contentDescription = null, tint = p.teal, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Aim", color = p.teal, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onRefreshNow,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, p.border),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sync", color = p.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (rebootInProgress) {
            item {
                AlertBanner(
                    text = "ODU is rebooting — monitoring automatic recovery...",
                    accent = p.blue,
                )
            }
        }

        if (isPaused || snapshot.linkState == OduLinkState.PAUSED) {
            item {
                OnyxCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Default.Pause, contentDescription = null, tint = p.amber, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("Monitoring Paused", color = p.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Single-login WebUI session released so you can open the native ODU WebUI. Tap Resume above to continue polling.",
                            color = p.textMuted,
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }
            return@LazyColumn
        }

        if (!online) {
            item {
                val msg = snapshot.diagnostics.webUiMessage
                    ?: snapshot.statusMessage
                    ?: "Cannot reach ODU."
                AlertBanner(
                    title = if (snapshot.linkState == OduLinkState.CONNECTING) "Connecting..." else "ODU Offline",
                    text = msg,
                    accent = if (snapshot.linkState == OduLinkState.CONNECTING) p.blue else p.rose,
                    action = if (activeDraft != null) {
                        {
                            TextButton(onClick = { showSettingsDialog = true }) {
                                Text("Settings", fontWeight = FontWeight.Bold)
                            }
                        }
                    } else null,
                )
            }
            if (snapshot.diagnostics.telnetEnabled && snapshot.diagnostics.telnetStatus !in listOf("ok", "pending", "disabled")) {
                item {
                    AlertBanner(
                        title = "Telnet (${snapshot.diagnostics.telnetStatus})",
                        text = snapshot.diagnostics.telnetMessage ?: "Check Telnet port and credentials.",
                        accent = p.amber,
                    )
                }
            }
            return@LazyColumn
        }

        if (snapshot.diagnostics.telnetEnabled && snapshot.diagnostics.telnetStatus !in listOf("ok", "pending", "disabled")) {
            item {
                AlertBanner(
                    title = "Telnet (${snapshot.diagnostics.telnetStatus})",
                    text = snapshot.diagnostics.telnetMessage ?: "Check Telnet credentials in Settings.",
                    accent = p.amber,
                    action = if (activeDraft != null) {
                        {
                            TextButton(onClick = { showSettingsDialog = true }) {
                                Text("Fix", color = p.amber, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else null,
                )
            }
        }

        if (visibleWidgets.isEmpty()) {
            item {
                OnyxCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("All Widgets Hidden", color = p.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text("Restore default telemetry cards anytime.", color = p.textMuted, fontSize = 12.5.sp)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onResetWidgets, colors = ButtonDefaults.buttonColors(containerColor = p.teal)) {
                            Text("Restore Widgets", color = p.bg, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            return@LazyColumn
        }

        val orderedVisible = widgetOrder.filter { it in visibleWidgets }
        items(orderedVisible, key = { it.key }) { widgetId ->
            when (widgetId) {
                WidgetId.SUMMARY -> TopKpiAndSparklines(
                    snapshot = snapshot,
                    rsrpSpark = rsrpSpark,
                    sinrSpark = sinrSpark,
                )
                WidgetId.ETH_MGMT -> SessionTrafficAndEthCard(
                    snapshot = snapshot,
                    cdtExpanded = cdtExpanded,
                    onToggleCdt = { cdtExpanded = !cdtExpanded },
                    onRebootClick = { confirmReboot = true },
                    onEnableTelnetClick = { showSettingsDialog = true },
                )
                WidgetId.PRIMARY_CELL -> PrimaryCellCard(snapshot = snapshot)
                WidgetId.SECONDARY_CELL -> SecondaryCellCard(snapshot = snapshot)
                WidgetId.NEARBY_CELLS -> NearbyCellsDashboardCard(
                    snapshot = snapshot,
                    onScan = onScanNeighbors,
                    onManualLock = { showManualLock = true },
                    onUnlock = { confirmUnlock = true },
                    onLockCell = { pci, arfcn -> pendingLock = pci to arfcn },
                )
                WidgetId.DEVICE_WAN -> DeviceAndWanCard(snapshot = snapshot)
                WidgetId.DATA_USAGE -> DataUsageCard(snapshot = snapshot, windows = dataWindows)
                WidgetId.CPU_GAUGE -> CpuGaugeCard(snapshot = snapshot, cpuSpark = cpuSpark)
                WidgetId.MEMORY -> MemoryGaugeCard(snapshot = snapshot, memSpark = memSpark)
                WidgetId.CPU_DETAIL -> CpuDetailCard(
                    snapshot = snapshot,
                    onEnableTelnet = { showSettingsDialog = true },
                )
                WidgetId.THERMAL -> ThermalSensorsCard(
                    snapshot = snapshot,
                    onEnableTelnet = { showSettingsDialog = true },
                )
            }
        }
    }

    // Dialogs
    if (showWidgetsDialog) {
        WidgetsCustomizerDialog(
            currentVisible = visibleWidgets,
            currentOrder = widgetOrder,
            onDismiss = { showWidgetsDialog = false },
            onResetDefaults = onResetWidgets,
            onSaveLayout = onSaveLayout,
        )
    }

    if (showSettingsDialog) {
        val draft = activeDraft ?: DeviceDraft()
        OduEditorDialog(
            initial = draft,
            currentThemeMode = themeMode,
            onSelectThemeMode = onSelectThemeMode,
            onDismiss = { showSettingsDialog = false },
            onSave = { updated ->
                showSettingsDialog = false
                if (!isDemoMode) onSaveSettings(updated)
            },
        )
    }

    if (confirmReboot) {
        AlertDialog(
            onDismissRequest = { confirmReboot = false },
            containerColor = p.surface,
            title = { Text("Reboot 5G ODU?", color = p.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "This will reboot ${snapshot.hardwareName}. Cellular connectivity will drop for 1–2 minutes.",
                    color = p.textMuted,
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = p.rose),
                    onClick = {
                        confirmReboot = false
                        onReboot()
                    },
                ) { Text("Reboot", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReboot = false }) { Text("Cancel") }
            },
        )
    }

    if (showManualLock) {
        var pciInput by remember { mutableStateOf(snapshot.primaryCell.pci.orEmpty()) }
        var arfcnInput by remember { mutableStateOf(snapshot.primaryCell.arfcn.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showManualLock = false },
            containerColor = p.surface,
            title = { Text("Manual Cell Lock", color = p.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Lock modem to a specific PCI and NR-ARFCN:", color = p.textMuted, fontSize = 12.sp)
                    OutlinedTextField(
                        value = pciInput,
                        onValueChange = { pciInput = it.filter(Char::isDigit) },
                        label = { Text("Physical Cell ID (PCI)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = arfcnInput,
                        onValueChange = { arfcnInput = it.filter(Char::isDigit) },
                        label = { Text("NR-ARFCN Channel") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = pciInput.isNotBlank() && arfcnInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = p.rose),
                    onClick = {
                        showManualLock = false
                        pendingLock = pciInput to arfcnInput
                    },
                ) { Text("Lock") }
            },
            dismissButton = {
                TextButton(onClick = { showManualLock = false }) { Text("Cancel") }
            },
        )
    }

    pendingLock?.let { (pci, arfcn) ->
        AlertDialog(
            onDismissRequest = { pendingLock = null },
            containerColor = p.surface,
            title = { Text("Lock to Cell?", color = p.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text("Lock modem to PCI $pci / ARFCN $arfcn? Connectivity may drop briefly.", color = p.textMuted)
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = p.rose),
                    onClick = {
                        pendingLock = null
                        onLockCell(pci, arfcn)
                    },
                ) { Text("Lock") }
            },
            dismissButton = {
                TextButton(onClick = { pendingLock = null }) { Text("Cancel") }
            },
        )
    }

    if (confirmUnlock) {
        AlertDialog(
            onDismissRequest = { confirmUnlock = false },
            containerColor = p.surface,
            title = { Text("Unlock Cell?", color = p.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text("Remove the current cell lock and restore automatic cell selection?", color = p.textMuted)
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = p.green),
                    onClick = {
                        confirmUnlock = false
                        onUnlockCell()
                    },
                ) { Text("Unlock", color = p.bg, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmUnlock = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun TopKpiAndSparklines(
    snapshot: OduSnapshot,
    rsrpSpark: List<Float>,
    sinrSpark: List<Float>,
) {
    val p = OnyxColors.current
    val maxTemp = snapshot.thermals.maxOfOrNull { it.tempC }
    val caActive = snapshot.secondaryCell != null

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 3-Up KPI Row matching the screenshot
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OnyxCard(modifier = Modifier.weight(1f)) {
                Text("SIGNAL", color = p.textMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (snapshot.simStatus == "missing") "No SIM" else (snapshot.signalScorePct?.let { "$it%" } ?: "—"),
                    color = if (snapshot.simStatus == "missing") p.rose else scoreColor(snapshot.signalScorePct),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = snapshot.primaryCell.band ?: "NR5G",
                    color = p.blue,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            OnyxCard(modifier = Modifier.weight(1f)) {
                Text("CA / MIMO", color = p.textMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (caActive) "Active" else "Single",
                    color = if (caActive) p.teal else p.textMuted,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = snapshot.primaryCell.mimo ?: "—",
                    color = p.textMuted,
                    fontSize = 12.sp,
                )
            }

            OnyxCard(modifier = Modifier.weight(1f)) {
                val cpuVal = snapshot.cpu?.totalPct?.toInt()
                if (cpuVal != null || maxTemp != null) {
                    Text(
                        text = if (maxTemp != null) "CPU / TEMP" else "CPU / RAM",
                        color = p.textMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = cpuVal?.let { "$it%" } ?: "—",
                        color = p.blue,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(4.dp))
                    val subVal = maxTemp?.let { "${it}°C" }
                        ?: snapshot.memory?.let { "${it.usedKb / 1024} MB" }
                        ?: "—"
                    val subCol = maxTemp?.let { tempColor(it) } ?: p.textMuted
                    Text(
                        text = subVal,
                        color = subCol,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                } else {
                    val bars = snapshot.signalBars ?: 0
                    val barCol = if (bars >= 3) p.green else if (bars == 2) p.amber else p.rose
                    Text("LEVEL", color = p.textMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                    Spacer(Modifier.height(6.dp))
                    SignalBarsMeter(bars = bars, color = barCol)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${snapshot.signalBars?.let { "$it / 4" } ?: "—"} Bars",
                        color = barCol,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // 2-Up Live RSRP & SINR Sparkline Cards matching the screenshot
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val rsrpVal = snapshot.primaryCell.rsrp
            val rsrpCol = rsrpColor(rsrpVal)
            OnyxCard(
                title = "RSRP",
                badge = {
                    Text(
                        text = rsrpVal?.let { "$it dBm" } ?: "—",
                        color = rsrpCol,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                    )
                },
                modifier = Modifier.weight(1f),
            ) {
                SparklineChart(
                    values = rsrpSpark,
                    color = rsrpCol,
                    minVal = -125f,
                    maxVal = -60f,
                    height = 50.dp,
                )
            }

            val sinrVal = snapshot.primaryCell.sinr
            val sinrCol = sinrColor(sinrVal)
            OnyxCard(
                title = "SINR",
                badge = {
                    Text(
                        text = sinrVal?.let { "$it dB" } ?: "—",
                        color = sinrCol,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                    )
                },
                modifier = Modifier.weight(1f),
            ) {
                SparklineChart(
                    values = sinrSpark,
                    color = sinrCol,
                    minVal = -5f,
                    maxVal = 35f,
                    height = 50.dp,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionTrafficAndEthCard(
    snapshot: OduSnapshot,
    cdtExpanded: Boolean,
    onToggleCdt: () -> Unit,
    onRebootClick: () -> Unit,
    onEnableTelnetClick: () -> Unit,
) {
    val p = OnyxColors.current
    val du = snapshot.dataUsage
    val eth = snapshot.ethLink
    val speedMbps = eth?.speedMbps
    val speedNum = Regex("([\\d.]+)").find(speedMbps.orEmpty())?.groupValues?.getOrNull(1)?.toDoubleOrNull()

    OnyxCard(title = "Session Traffic & Ethernet Link") {
        // Download / Upload split header matching the screenshot
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("DOWNLOAD", color = p.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = du?.dataReceivedLabel ?: "—",
                    color = p.green,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("UPLOAD", color = p.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = du?.dataSentLabel ?: "—",
                    color = p.blue,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        if (du?.dlAvgRate != null || du?.ulAvgRate != null) {
            val dlRateStr = listOfNotNull(du.dlAvgRate?.let { "$it avg" }, du.dlMaxRate?.let { "$it peak" }).joinToString(" · ")
            val ulRateStr = listOfNotNull(du.ulAvgRate?.let { "$it avg" }, du.ulMaxRate?.let { "$it peak" }).joinToString(" · ")
            if (dlRateStr.isNotEmpty()) ParamRow("Downlink Rate", dlRateStr, valueColor = p.green)
            if (ulRateStr.isNotEmpty()) ParamRow("Uplink Rate", ulRateStr, valueColor = p.blue)
        }
        val ethDesc = listOfNotNull(
            eth?.linkStatus,
            eth?.speedMbps?.let { OduParsers.formatSpeed(it) },
            eth?.duplex,
            eth?.mode,
        ).joinToString(" · ").ifBlank { "—" }
        ParamRow("Ethernet Port", ethDesc, valueColor = speedColor(speedMbps))
        ParamRow("Link Uptime", eth?.connectionUptime ?: snapshot.uptimeDisplay)
        ParamRow(
            "Packet Loss",
            du?.packetLoss,
            showDivider = eth?.cdt != null,
        )

        val cdt = eth?.cdt
        if (cdt != null && cdt.pairs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("Cable Diagnostics (CDT)", color = p.textMuted, fontSize = 12.5.sp)
                    val lenStr = cdt.pairs.firstOrNull()?.lengthM?.let { " · ~${it}m" }.orEmpty()
                    StatusBadge(
                        text = if (cdt.allNormal) "PASS A-D$lenStr" else "FAULT",
                        color = if (cdt.allNormal) p.green else p.rose,
                    )
                }
                TextButton(onClick = onToggleCdt) {
                    Text(if (cdtExpanded) "Hide" else "Pinout", color = p.blue, fontSize = 12.sp)
                }
            }

            AnimatedVisibility(visible = cdtExpanded) {
                Column(
                    modifier = Modifier.padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    cdt.pairs.chunked(2).forEach { rowPairs ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowPairs.forEach { pair ->
                                CdtPairCard(pair = pair, modifier = Modifier.weight(1f))
                            }
                            if (rowPairs.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (speedNum != null && speedNum > 0 && speedNum < 1000) {
            Spacer(Modifier.height(10.dp))
            AlertBanner(
                text = "Negotiated at ${speedNum.toInt()} Mbps. Use Cat6+ cable / Gigabit port for 1 Gbps+.",
                accent = p.rose,
            )
        }

        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onRebootClick,
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, p.rose.copy(alpha = 0.45f)),
        ) {
            Icon(Icons.Default.RestartAlt, contentDescription = null, tint = p.rose, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Reboot 5G ODU", color = p.rose, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CdtPairCard(pair: CdtPair, modifier: Modifier = Modifier) {
    val p = OnyxColors.current
    val col = if (pair.isNormal) p.green else p.rose
    val faultInfo = pair.fault?.takeIf { !it.equals("none", ignoreCase = true) }?.let { " @ ${it}m" }.orEmpty()
    val statusText = if (pair.isNormal) "Normal" else "${pair.status.uppercase()}$faultInfo"

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = p.subCardBg,
        border = BorderStroke(1.dp, p.border),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(pair.displayName, color = p.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(col))
                    Text(statusText, color = col, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Est. Run", color = p.textDim, fontSize = 9.5.sp)
                Text(
                    text = pair.lengthM?.let { "$it m" } ?: "--",
                    color = p.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

@Composable
private fun PrimaryCellCard(snapshot: OduSnapshot) {
    val p = OnyxColors.current
    val cell = snapshot.primaryCell
    val scc = snapshot.secondaryCell
    val caActive = scc != null && (!scc.band.isNullOrBlank() || !scc.pci.isNullOrBlank() || scc.rsrp != null)
    val pBw = OduParsers.parseBwMHz(cell.bandwidthMhz)
    val sBw = OduParsers.parseBwMHz(scc?.bandwidthMhz)
    val totalBw = pBw + sBw
    val bwDisplay = if (caActive && totalBw > pBw) {
        "${cell.bandwidthMhz ?: "${pBw} MHz"} (${totalBw} MHz 2x CA)"
    } else {
        cell.bandwidthMhz
    }

    OnyxCard(
        title = "Primary Cell (PCC)",
        badge = snapshot.cellLockStatus?.let { lock ->
            {
                StatusBadge(
                    text = lock,
                    color = if (lock.contains("UNLOCK", true)) p.textMuted else p.blue,
                )
            }
        },
    ) {
        if (snapshot.simStatus == "missing") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("No SIM Card Detected", color = p.rose, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                Text("Insert a pSIM or activate eSIM on your ODU.", color = p.textMuted, fontSize = 12.sp)
            }
        } else {
            ParamRow("Band / Mode", listOfNotNull(cell.band, snapshot.operatingMode, cell.relVer).joinToString(" · "))
            ParamRow("Bandwidth", bwDisplay, valueColor = if (caActive && totalBw > pBw) p.purple else null)
            ParamRow("NR-ARFCN", cell.arfcn)
            ParamRow("Physical Cell ID (PCI)", cell.pci, valueColor = p.amber)
            ParamRow("Global Cell ID", OduParsers.formatCellId(snapshot.globalCellId))
            if (!cell.ncgi.isNullOrBlank()) {
                ParamRow("NCGI", cell.ncgi)
            }
            ParamRow("Tracking Area Code (TAC)", OduParsers.formatTac(snapshot.tac))
            val taStr = OduParsers.formatTowerDistance(snapshot.timingAdvance)
            ParamRow("Tower Distance (TA)", taStr, valueColor = if (taStr != "--") p.green else null)
            val beamRb = listOfNotNull(cell.beamId?.let { "Beam $it" }, cell.rb?.let { "$it RB" }).joinToString(" · ")
            if (beamRb.isNotEmpty()) {
                ParamRow("Beam / Resource Blocks", beamRb)
            }
            if (!cell.defaultApn.isNullOrBlank()) {
                ParamRow("Default APN", cell.defaultApn)
            }
            ParamRow("Modulation / MIMO", listOfNotNull(cell.modulation, cell.mimo).joinToString(" · "))
            ParamRow("CQI / BLER", listOfNotNull(cell.cqi?.let { "CQI $it" }, cell.bler?.let { if (it.endsWith("%")) it else "$it%" }).joinToString(" · "))
            ParamRow("RSRP", cell.rsrp?.let { "$it dBm" }, valueColor = rsrpColor(cell.rsrp))
            ParamRow("RSRQ", cell.rsrq?.let { "$it dB" }, valueColor = rsrqColor(cell.rsrq))
            ParamRow("SINR", cell.sinr?.let { "$it dB" }, valueColor = sinrColor(cell.sinr), showDivider = false)
        }
    }
}

@Composable
private fun SecondaryCellCard(snapshot: OduSnapshot) {
    val p = OnyxColors.current
    val scc = snapshot.secondaryCell?.takeIf { !it.band.isNullOrBlank() || !it.pci.isNullOrBlank() || it.rsrp != null }
    val pBw = OduParsers.parseBwMHz(snapshot.primaryCell.bandwidthMhz)
    val sBw = OduParsers.parseBwMHz(scc?.bandwidthMhz)
    val totalBw = pBw + sBw

    OnyxCard(
        title = "Secondary Cell (SCC / CA)",
        badge = {
            if (scc != null) {
                StatusBadge(if (totalBw > 0) "CA ACTIVE · $totalBw MHz" else "CA ACTIVE", p.teal)
            } else {
                StatusBadge("INACTIVE", p.textMuted)
            }
        },
    ) {
        if (scc == null) {
            Text(
                text = "Carrier Aggregation activates dynamically during high throughput demand.",
                color = p.textMuted,
                fontSize = 13.sp,
            )
        } else {
            ParamRow("Band", scc.band)
            ParamRow("Bandwidth", scc.bandwidthMhz?.let { "$it (SCC)" })
            ParamRow("NR-ARFCN", scc.arfcn)
            ParamRow("Physical Cell ID (PCI)", scc.pci, valueColor = p.amber)
            ParamRow("Modulation / MIMO", listOfNotNull(scc.modulation, scc.mimo).joinToString(" · "))
            ParamRow("CQI / BLER", listOfNotNull(scc.cqi?.let { "CQI $it" }, scc.bler?.let { if (it.endsWith("%")) it else "$it%" }).joinToString(" · "))
            ParamRow("RSRP", scc.rsrp?.let { "$it dBm" }, valueColor = rsrpColor(scc.rsrp))
            ParamRow("RSRQ", scc.rsrq?.let { "$it dB" }, valueColor = rsrqColor(scc.rsrq))
            ParamRow("SINR", scc.sinr?.let { "$it dB" }, valueColor = sinrColor(scc.sinr), showDivider = false)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NearbyCellsDashboardCard(
    snapshot: OduSnapshot,
    onScan: () -> Unit,
    onManualLock: () -> Unit,
    onUnlock: () -> Unit,
    onLockCell: (String, String) -> Unit,
) {
    val p = OnyxColors.current
    val lockStatus = snapshot.cellLockStatus ?: "UNKNOWN"
    val isLocked = lockStatus != "UNLOCK" && lockStatus != "UNKNOWN"
    val cells = snapshot.neighbors

    OnyxCard(
        title = "Nearby Cells (${cells.size})",
        badge = {
            StatusBadge(
                text = if (isLocked) "LOCKED" else "AUTO",
                color = if (isLocked) p.rose else p.green,
            )
        },
    ) {

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = onScan, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                Icon(Icons.Default.Radar, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Scan", fontSize = 12.sp)
            }
            OutlinedButton(onClick = onManualLock, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Manual Lock", fontSize = 12.sp)
            }
            if (isLocked) {
                Button(
                    onClick = onUnlock,
                    colors = ButtonDefaults.buttonColors(containerColor = p.green),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Default.LockOpen, contentDescription = null, tint = p.bg, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Unlock", color = p.bg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        if (cells.isEmpty()) {
            Text("No neighboring cells detected yet. Tap Scan.", color = p.textDim, fontSize = 12.5.sp)
        } else {
            cells.take(6).forEach { cell ->
                NeighborRowCompact(cell = cell, onLock = { onLockCell(cell.pci, cell.arfcn) })
            }
        }
    }
}

@Composable
private fun NeighborRowCompact(cell: NeighborCell, onLock: () -> Unit) {
    val p = OnyxColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        shape = RoundedCornerShape(10.dp),
        color = p.subCardBg,
        border = BorderStroke(1.dp, p.borderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "PCI ${cell.pci}",
                        color = p.amber,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                    if (cell.isServing) StatusBadge("PCC", p.blue)
                    else if (cell.isSecondary) StatusBadge("SCC", p.purple)
                }
                Text(
                    text = "ARFCN ${cell.arfcn} · RSRP ${cell.rsrp?.let { "$it dBm" } ?: "--"} · RSRQ ${cell.rsrq?.let { "$it dB" } ?: "--"}",
                    color = rsrpColor(cell.rsrp),
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            if (cell.isServing) {
                StatusBadge("ACTIVE", p.green)
            } else {
                OutlinedButton(
                    onClick = onLock,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text("Lock", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun DataUsageCard(snapshot: OduSnapshot, windows: List<DataWindowUsage>) {
    val p = OnyxColors.current
    val du = snapshot.dataUsage
    OnyxCard(title = "Usage Over Time") {
        ParamRow("Uploaded", du?.dataSentLabel)
        ParamRow("Downloaded", du?.dataReceivedLabel)
        if (windows.isEmpty()) {
            ParamRow("Rolling Windows", "Sampling...", showDivider = false)
        } else {
            val windowColors = listOf(p.blue, p.green, p.amber, p.purple)
            windows.forEachIndexed { idx, w ->
                val text = if (w.bytes == null) {
                    "sampling..."
                } else {
                    val bStr = OduParsers.formatBytes(w.bytes)
                    if (w.fullWindow) bStr else "$bStr (${OduParsers.formatShortDuration(w.elapsedSec)})"
                }
                ParamRow(
                    label = w.label,
                    value = text,
                    valueColor = if (w.bytes != null) windowColors[idx % windowColors.size] else p.neutral,
                    showDivider = idx < windows.lastIndex,
                )
            }
        }
    }
}

@Composable
private fun DeviceAndWanCard(snapshot: OduSnapshot) {
    val p = OnyxColors.current
    val dev = snapshot.deviceInfo
    val wan = snapshot.wanInfo
    val eth = snapshot.ethLink
    val clients = snapshot.lanClients

    val oduDeviceStatus = listOfNotNull(
        snapshot.linkState.name,
        dev?.connectionStatus,
        if (snapshot.simStatus == "missing") "No SIM" else "SIM Ready",
    ).joinToString(" · ")

    val operatingModeStatus = listOfNotNull(
        snapshot.operatingMode?.let { "NR5G-$it" },
        eth?.mode,
        eth?.operatingMode,
    ).joinToString(" · ")

    OnyxCard(
        title = "Device, MSISDN & WAN / LAN",
        badge = dev?.operatorName?.let { op -> { StatusBadge(op, p.teal) } },
    ) {
        if (dev == null && wan == null && clients.isEmpty()) {
            Text("Fetching ODU hardware & WAN info...", color = p.textDim, fontSize = 12.5.sp)
            return@OnyxCard
        }
        ParamRow("ODU Device Status", oduDeviceStatus, valueColor = linkStateColor(snapshot.linkState))
        ParamRow("Operating Mode Status", operatingModeStatus.ifBlank { null }, valueColor = p.blue)
        dev?.let { d ->
            if (!d.msisdn.isNullOrBlank()) {
                ParamRow("MSISDN", d.msisdn, valueColor = p.teal)
            }
            ParamRow("Model / HW", listOfNotNull(d.model, d.hwVersion).joinToString(" · "))
            ParamRow("Firmware", d.swVersion)
            ParamRow("Serial / MAC", listOfNotNull(d.serialNumber, d.macAddress).joinToString(" · "))
            ParamRow("IMEI / IMSI", listOfNotNull(d.imei, d.imsi).joinToString(" · "))
            if (!d.iccid.isNullOrBlank()) ParamRow("ICCID", d.iccid)
            if (!d.eid.isNullOrBlank()) ParamRow("eSIM EID", d.eid)
            ParamRow(
                "Connection / FW",
                listOfNotNull(d.connectionDuration, d.firewallStatus?.let { "FW $it" }).joinToString(" · "),
            )
        }
        wan?.let { w ->
            ParamRow("WAN IPv4", listOfNotNull(w.ipv4Addr, w.ipv4Gateway?.let { "GW $it" }).joinToString(" · "))
            ParamRow("WAN DNS", listOfNotNull(w.ipv4Dns, w.ipv6Dns).joinToString(" · "))
            if (!w.ipv6Addr.isNullOrBlank()) {
                ParamRow("WAN IPv6", w.ipv6Addr, showDivider = clients.isNotEmpty())
            }
        }
        if (clients.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "CONNECTED LAN CLIENTS (${clients.size})",
                color = p.textDim,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
            )
            Spacer(Modifier.height(6.dp))
            clients.forEachIndexed { idx, c ->
                ParamRow(
                    label = "${c.hostname} (${c.deviceType})",
                    value = "${c.ip} · ${c.mac}",
                    showDivider = idx < clients.lastIndex,
                )
            }
        }
    }
}

@Composable
private fun CpuGaugeCard(
    snapshot: OduSnapshot,
    cpuSpark: List<Float>,
) {
    val p = OnyxColors.current
    val cpu = snapshot.cpu
    OnyxCard(title = cpu?.model?.takeIf { it.isNotBlank() && it != "Unknown" } ?: "ODU CPU") {
        if (cpu == null) {
            Text("Sampling CPU telemetry...", color = p.textDim, fontSize = 12.5.sp)
            return@OnyxCard
        }
        val col = usagePctColor(cpu.totalPct)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CircularArcGauge(
                pct = cpu.totalPct,
                color = col,
                bigText = "${cpu.totalPct}%",
                subText = cpu.cores?.let { "$it Cores" },
                size = 96.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                if (cpu.minPct != null || cpu.maxPct != null) {
                    ParamRow("Min / Max", "${cpu.minPct ?: "—"}% / ${cpu.maxPct ?: "—"}%")
                }
                if (cpu.procsRunning != null || cpu.tasksTotal != null) {
                    ParamRow("Tasks", "${cpu.procsRunning ?: "—"} / ${cpu.tasksTotal ?: "—"}")
                }
                val load = listOfNotNull(cpu.load1, cpu.load5, cpu.load15).joinToString(" ")
                if (load.isNotEmpty()) ParamRow("Load", load)
                ParamRow("Uptime", snapshot.uptimeDisplay ?: OduParsers.formatUptime(snapshot.uptimeSeconds), showDivider = false)
            }
        }
        Spacer(Modifier.height(10.dp))
        SparklineChart(values = cpuSpark, color = col, minVal = 0f, maxVal = 100f)
    }
}

@Composable
private fun MemoryGaugeCard(
    snapshot: OduSnapshot,
    memSpark: List<Float>,
) {
    val p = OnyxColors.current
    val mem = snapshot.memory
    val hwBadgeText = mem?.let {
        val mb = (it.totalKb / 1024.0).roundToInt()
        if (mb >= 600) "2.5GbE HW" else "1GbE HW"
    }
    OnyxCard(
        title = "Memory (RAM)",
        badge = hwBadgeText?.let { text -> { StatusBadge(text, p.blue) } },
    ) {
        if (mem == null) {
            Text("Sampling memory telemetry...", color = p.textDim, fontSize = 12.5.sp)
            return@OnyxCard
        }
        val col = usagePctColor(mem.usedPct)
        val totalMb = (mem.totalKb / 1024.0).roundToInt()
        val usedMb = (mem.usedKb / 1024.0).roundToInt()
        Text(
            text = "RAM: $usedMb MB / $totalMb MB (${mem.usedPct}%)",
            color = p.textMuted,
            fontSize = 12.5.sp,
            fontFamily = FontFamily.Monospace,
        )
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { (mem.usedPct / 100.0).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = col,
            trackColor = p.trackBg,
        )
        if (mem.freeKb != null || mem.cachedKb != null) {
            Spacer(Modifier.height(8.dp))
            ParamRow("Free / Cached", "${mem.freeKb?.div(1024) ?: 0} MB / ${mem.cachedKb?.div(1024) ?: 0} MB")
            ParamRow("Buffers / Swap", "${mem.buffersKb?.div(1024) ?: 0} MB / ${mem.swapUsedKb?.div(1024) ?: 0} MB", showDivider = false)
        }
        Spacer(Modifier.height(8.dp))
        SparklineChart(values = memSpark, color = col, minVal = 0f, maxVal = 100f)
    }
}

@Composable
private fun CpuDetailCard(
    snapshot: OduSnapshot,
    onEnableTelnet: () -> Unit,
) {
    val p = OnyxColors.current
    val cpu = snapshot.cpu
    OnyxCard(title = "CPU Detailed Breakdown") {
        if (!snapshot.diagnostics.telnetEnabled) {
            TelnetRequiredNotice("CPU breakdown", onEnableTelnet)
            return@OnyxCard
        }
        if (cpu == null) {
            Text("Sampling CPU states...", color = p.textDim, fontSize = 12.5.sp)
            return@OnyxCard
        }
        CpuStateBar("Idle", cpu.idlePct, isIdle = true)
        CpuStateBar("User Space", cpu.userPct)
        CpuStateBar("System Kernel", cpu.systemPct)
        CpuStateBar("I/O Wait", cpu.iowaitPct)
        CpuStateBar("IRQ / SoftIRQ", ((cpu.irqPct ?: 0.0) + (cpu.softirqPct ?: 0.0)))
        Spacer(Modifier.height(6.dp))
        ParamRow("Context Sw / IRQ", "${cpu.ctxtRate ?: 0}/s · ${cpu.intrRate ?: 0}/s")
        ParamRow("Conntrack", snapshot.conntrack?.let { "${it.first} / ${it.second}" }, showDivider = false)
    }
}

@Composable
private fun CpuStateBar(label: String, pct: Double?, isIdle: Boolean = false) {
    val p = OnyxColors.current
    val col = usagePctColor(if (isIdle && pct != null) (100.0 - pct) else pct)
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = p.textMuted, fontSize = 12.sp)
            Text(
                text = pct?.let { "${(it * 10).roundToInt() / 10.0}%" } ?: "—",
                color = col,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
            )
        }
        Spacer(Modifier.height(3.dp))
        HorizontalProgressBar(fraction = ((pct ?: 0.0) / 100.0).toFloat(), color = col, height = 6.dp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThermalSensorsCard(
    snapshot: OduSnapshot,
    onEnableTelnet: () -> Unit,
) {
    val p = OnyxColors.current
    val zones = snapshot.thermals
    val hottest = zones.maxByOrNull { it.tempC }

    OnyxCard(
        title = "Thermal Sensors (${zones.size})",
        badge = hottest?.let { { StatusBadge("MAX ${it.tempC}°C", tempColor(it.tempC)) } },
    ) {
        if (!snapshot.diagnostics.telnetEnabled) {
            TelnetRequiredNotice("thermal sensors", onEnableTelnet)
            return@OnyxCard
        }
        if (zones.isEmpty()) {
            Text("Sampling thermal sensors...", color = p.textDim, fontSize = 12.5.sp)
            return@OnyxCard
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            zones.forEach { tz ->
                val c = tempColor(tz.tempC)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = c.copy(alpha = 0.12f),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                        Text(tz.label, color = p.textMuted, fontSize = 10.5.sp)
                        Text(
                            text = "${tz.tempC}°C",
                            color = c,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.5.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelnetRequiredNotice(featureName: String, onEnableTelnet: () -> Unit) {
    val p = OnyxColors.current
    AlertBanner(
        text = "Telnet is OFF for this ODU. Enable Telnet in Settings to view $featureName.",
        accent = p.blue,
        action = {
            TextButton(onClick = onEnableTelnet) {
                Text("Settings", color = p.blue, fontWeight = FontWeight.Bold)
            }
        },
    )
}
