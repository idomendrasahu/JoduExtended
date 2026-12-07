package com.joduextended.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.joduextended.app.data.OduStore
import com.joduextended.app.data.OnyxThemeMode
import com.joduextended.app.ui.screens.AimingScreen
import com.joduextended.app.ui.screens.CellsScreen
import com.joduextended.app.ui.screens.DashboardScreen
import com.joduextended.app.ui.screens.DevicesScreen
import com.joduextended.app.ui.screens.DiagnosticsScreen
import com.joduextended.app.ui.screens.HistoryScreen
import com.joduextended.app.ui.theme.JoduExtendedTheme
import com.joduextended.app.ui.theme.OnyxColors

private enum class AppTab(val label: String, val icon: ImageVector) {
    Devices("Devices", Icons.Default.CellTower),
    Dashboard("Dashboard", Icons.Default.Dashboard),
    Cells("Cells", Icons.Default.Radar),
    Diagnostics("Diag", Icons.Default.Build),
    History("History", Icons.AutoMirrored.Filled.ShowChart),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )
        setContent {
            val scope = rememberCoroutineScope()
            val store = remember { OduStore(applicationContext, scope) }
            JoduExtendedTheme(themeMode = store.themeMode) {
                JoduExtendedApp(store = store)
            }
        }
    }
}

@Composable
private fun JoduExtendedApp(store: OduStore) {
    val p = OnyxColors.current
    val devices by store.savedDevicesFlow.collectAsState(initial = emptyList())
    var currentTab by remember { mutableStateOf(AppTab.Devices) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(store.bannerMessage) {
        val msg = store.bannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        store.clearBanner()
    }

    if (store.aimingActive) {
        BackHandler { store.exitAimingMode() }
        Scaffold(
            containerColor = p.bg,
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
            AimingScreen(
                snapshot = store.snapshot,
                startRsrp = store.aimingStartRsrp,
                peakRsrp = store.aimingPeakRsrp,
                peakSinr = store.aimingPeakSinr,
                initialPci = store.aimingInitialPci,
                audioMuted = store.aimingAudioMuted,
                onToggleAudio = store::toggleAimingAudio,
                onResetPeak = store::resetAimingPeak,
                onExit = store::exitAimingMode,
                modifier = Modifier.padding(innerPadding),
            )
        }
        return
    }

    Scaffold(
        containerColor = p.bg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column {
                HorizontalDivider(color = p.borderSubtle, thickness = 1.dp)
                NavigationBar(containerColor = p.bgBar) {
                    AppTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = p.teal,
                                selectedTextColor = p.teal,
                                indicatorColor = p.teal.copy(alpha = 0.14f),
                                unselectedIconColor = p.textDim,
                                unselectedTextColor = p.textDim,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (currentTab) {
                AppTab.Devices -> DevicesScreen(
                    devices = devices,
                    activeDeviceId = store.activeDevice?.id,
                    isDemoMode = store.isDemoMode,
                    themeMode = store.themeMode,
                    onSelectTheme = store::updateThemeMode,
                    onConnectDevice = { dev ->
                        store.connectDevice(dev)
                        currentTab = AppTab.Dashboard
                    },
                    onSaveDevice = { draft ->
                        store.saveDevice(draft, connectImmediately = true)
                        currentTab = AppTab.Dashboard
                    },
                    onDeleteDevice = store::deleteDevice,
                    draftFromEntity = store::draftFromEntity,
                )
                AppTab.Dashboard -> DashboardScreen(
                    snapshot = store.snapshot,
                    visibleWidgets = store.visibleWidgets,
                    widgetOrder = store.widgetOrder,
                    discoverDismissed = store.discoverDismissed,
                    isPaused = store.isPaused,
                    isDemoMode = store.isDemoMode,
                    rebootInProgress = store.rebootInProgress,
                    rsrpSpark = store.rsrpSpark,
                    sinrSpark = store.sinrSpark,
                    cpuSpark = store.cpuSpark,
                    memSpark = store.memSpark,
                    dataWindows = store.dataWindows,
                    activeDraft = store.activeDeviceDraft(),
                    themeMode = store.themeMode,
                    onSelectThemeMode = store::updateThemeMode,
                    onSaveSettings = { draft -> store.saveDevice(draft, connectImmediately = true) },
                    onTogglePause = store::togglePause,
                    onOpenAiming = store::enterAimingMode,
                    onSetWidgetVisible = store::setWidgetVisible,
                    onSaveLayout = store::saveWidgetLayout,
                    onResetWidgets = store::resetWidgetsToDefault,
                    onDismissDiscover = store::dismissDiscoverBanner,
                    onRefreshNow = store::refreshNow,
                    onReboot = store::rebootOdu,
                    onLockCell = store::lockCell,
                    onUnlockCell = store::unlockCell,
                    onScanNeighbors = store::scanNeighbors,
                    onOpenDevices = { currentTab = AppTab.Devices },
                )
                AppTab.Cells -> CellsScreen(
                    snapshot = store.snapshot,
                    neighbors = store.neighbors,
                    isScanning = store.isScanning,
                    isBusy = store.isExecutingAction,
                    onScan = store::scanNeighbors,
                    onLockCell = store::lockCell,
                    onUnlockCell = store::unlockCell,
                )
                AppTab.Diagnostics -> DiagnosticsScreen(
                    snapshot = store.snapshot,
                    isDemoMode = store.isDemoMode,
                    diagResults = store.diagResults,
                    terminalEntries = store.terminalEntries,
                    isBusy = store.isExecutingAction,
                    onStartDemo = {
                        store.startDemo()
                        currentTab = AppTab.Dashboard
                    },
                    onStopDemo = store::stopDemo,
                    onOpenDashboard = { currentTab = AppTab.Dashboard },
                    onRunDiagnostic = store::runDiagnostic,
                    onRunTerminalCommand = store::runTerminalCommand,
                )
                AppTab.History -> HistoryScreen(
                    activeDeviceId = store.activeDevice?.id,
                    isDemoMode = store.isDemoMode,
                    demoSamples = store.demoSamples,
                    demoDataLogs = store.demoDataLogs,
                    observeHistory = store::observeHistory,
                    observeDataLogs = store::observeDataLogs,
                    onClearHistory = store::clearDeviceHistory,
                    onShowMessage = store::showMessage,
                )
            }
        }
    }
}
