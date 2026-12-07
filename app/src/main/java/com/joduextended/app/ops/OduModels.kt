package com.joduextended.app.ops

enum class OduLinkState {
    IDLE,
    CONNECTING,
    ONLINE,
    PAUSED,
    REBOOTING,
    OFFLINE,
}

enum class WidgetId(
    val key: String,
    val title: String,
    val description: String,
    val defaultVisible: Boolean,
    val requiresTelnet: Boolean,
) {
    SUMMARY(
        key = "summary",
        title = "Quick Metrics & Sparklines",
        description = "Top Signal, CA/MIMO, CPU/Temp tiles and live RSRP / SINR sparklines",
        defaultVisible = true,
        requiresTelnet = false,
    ),
    ETH_MGMT(
        key = "eth_mgmt",
        title = "Session Traffic, Throughput & Ethernet",
        description = "Download/Upload data, live DL/UL rates, Ethernet link, WebUI CDT pinout, and reboot",
        defaultVisible = true,
        requiresTelnet = false,
    ),
    PRIMARY_CELL(
        key = "primary_cell",
        title = "Primary Cell (PCC)",
        description = "Primary cell radio metrics, NCI/NCGI, Beam ID, Resource Blocks, APN, TAC & TA",
        defaultVisible = true,
        requiresTelnet = false,
    ),
    SECONDARY_CELL(
        key = "secondary_cell",
        title = "Secondary Cell (CA / SCC)",
        description = "Secondary carrier metrics and aggregate CA bandwidth",
        defaultVisible = true,
        requiresTelnet = false,
    ),
    NEARBY_CELLS(
        key = "nearby_cells",
        title = "Nearby Cells & Sector Scan",
        description = "Neighbouring towers with 1-click WebUI/Telnet lock and unlock",
        defaultVisible = true,
        requiresTelnet = false,
    ),
    DEVICE_WAN(
        key = "device_wan",
        title = "Device, SIM, WAN & LAN Clients",
        description = "JODU model, firmware, IMEI/IMSI, WAN IPv4/IPv6, and connected LAN devices",
        defaultVisible = true,
        requiresTelnet = false,
    ),
    CPU_GAUGE(
        key = "cpu_gauge",
        title = "CPU Usage Gauge",
        description = "Circular CPU gauge (WebUI utilization + Telnet load/cores) and 5-min sparkline",
        defaultVisible = false,
        requiresTelnet = false,
    ),
    MEMORY(
        key = "memory",
        title = "Memory (RAM) Telemetry",
        description = "RAM usage gauge (WebUI MB + Telnet breakdown) and 5-min sparkline",
        defaultVisible = false,
        requiresTelnet = false,
    ),
    CPU_DETAIL(
        key = "cpu_detail",
        title = "CPU Detailed Breakdown",
        description = "Kernel User/System/Idle/IOWait/IRQ states, context switches & conntrack",
        defaultVisible = false,
        requiresTelnet = true,
    ),
    DATA_USAGE(
        key = "data_usage",
        title = "Usage Over Time Windows",
        description = "Rolling 5m, 1h, 5h, and 24h session data consumption",
        defaultVisible = false,
        requiresTelnet = false,
    ),
    THERMAL(
        key = "thermal",
        title = "Internal Thermal Sensors",
        description = "Multi-zone temperature grid and hottest sensor alert",
        defaultVisible = false,
        requiresTelnet = true,
    ),
}

enum class DiagCommandId(
    val id: String,
    val label: String,
    val subtitle: String,
    val shellCommand: String,
) {
    CELL_LOCATION("cell_location", "Cell Location", "Physical cell coordinates, TAC & Global Cell ID", "cricli cell_location"),
    NR_INFO("nr_info", "5G NR Info", "Dump 5G NR network parameters (AT+BNRINFO)", "atcli 'AT+BNRINFO'"),
    CA_INFO("ca_info", "Carrier Aggregation", "CA status & SCC channels (AT+NRCAINFO)", "atcli 'AT+NRCAINFO'"),
    NEARBY("nearby", "Serving & Nearby", "Serving & neighbouring RF info (AT+QENG)", "atcli 'AT+QENG=\"servingcell\"'"),
    SIGNAL("signal", "Signal Metrics", "Real-time radio signal quality (cricli signal)", "cricli signal"),
    BAND("band", "Band Details", "Operational 5G frequency band details (cricli band)", "cricli band"),
    WWAN_STATS("wwan_stats", "WWAN Stats", "Packet throughput & data counters (cricli wwan_stats)", "cricli wwan_stats"),
    PERSO_INFO("perso_info", "Provisioning / SIM", "Hardware provisioning & personalization (cricli get_perso_info)", "cricli get_perso_info"),
    LOCK_STATUS("lock_status", "Cell Lock State", "Current 5G NR cell lock configuration", "cricli get_nr5g_cell_config"),
}

data class OduCredentials(
    val host: String = "192.168.225.1",
    val webUser: String = "Admin",
    val webPassword: String = "",
    val telnetEnabled: Boolean = false,
    val telnetPort: Int = 23,
    val telnetUser: String = "",
    val telnetPassword: String = "",
    val pollIntervalSec: Int = 3,
)

data class CellMetrics(
    val band: String? = null,
    val bandwidthMhz: String? = null,
    val arfcn: String? = null,
    val pci: String? = null,
    val bler: String? = null,
    val modulation: String? = null,
    val mimo: String? = null,
    val cqi: String? = null,
    val rb: String? = null,
    val beamId: String? = null,
    val relVer: String? = null,
    val defaultApn: String? = null,
    val ncgi: String? = null,
    val rsrp: Int? = null,
    val rsrq: Int? = null,
    val sinr: Int? = null,
)

data class NeighborCell(
    val pci: String,
    val arfcn: String,
    val rsrp: Int?,
    val rsrq: Int?,
    val band: String? = null,
    val isServing: Boolean = false,
    val isSecondary: Boolean = false,
)

data class CdtPair(
    val pair: String,
    val lengthM: String?,
    val status: String,
    val fault: String?,
) {
    val isNormal: Boolean get() = status.equals("normal", ignoreCase = true)
    val displayName: String
        get() = when (pair) {
            "1-2" -> "Pair 1-2 (Data)"
            "3-6" -> "Pair 3-6 (Data)"
            "4-5" -> "Pair 4-5 (PoE)"
            "7-8" -> "Pair 7-8 (PoE)"
            else -> "Pair $pair"
        }
}

data class CdtDiagnostics(
    val speedMbps: String? = null,
    val pairs: List<CdtPair> = emptyList(),
) {
    val allNormal: Boolean get() = pairs.isNotEmpty() && pairs.all { it.isNormal }
}

data class ThermalZone(
    val zone: String,
    val rawType: String,
    val label: String,
    val tempC: Double,
)

data class CpuStats(
    val totalPct: Double,
    val minPct: Double? = null,
    val maxPct: Double? = null,
    val userPct: Double? = null,
    val nicePct: Double? = null,
    val systemPct: Double? = null,
    val idlePct: Double? = null,
    val iowaitPct: Double? = null,
    val irqPct: Double? = null,
    val softirqPct: Double? = null,
    val stealPct: Double? = null,
    val cores: Int? = null,
    val model: String? = null,
    val ctxtRate: Long? = null,
    val intrRate: Long? = null,
    val procsRunning: Int? = null,
    val tasksTotal: Int? = null,
    val load1: String? = null,
    val load5: String? = null,
    val load15: String? = null,
)

data class MemoryStats(
    val totalKb: Long,
    val usedKb: Long,
    val usedPct: Double,
    val freeKb: Long? = null,
    val cachedKb: Long? = null,
    val buffersKb: Long? = null,
    val swapTotalKb: Long? = null,
    val swapUsedKb: Long? = null,
)

data class EthLinkInfo(
    val mode: String? = null,
    val operatingMode: String? = null,
    val linkStatus: String? = null,
    val speedMbps: String? = null,
    val duplex: String? = null,
    val connectionUptime: String? = null,
    val cdt: CdtDiagnostics? = null,
)

data class DataWindowUsage(
    val label: String,
    val bytes: Long?,
    val fullWindow: Boolean = false,
    val elapsedSec: Long = 0L,
)

data class DataUsageStats(
    val dataSentLabel: String? = null,
    val dataReceivedLabel: String? = null,
    val dataSentBytes: Long? = null,
    val dataReceivedBytes: Long? = null,
    val packetLoss: String? = null,
    val dlAvgRate: String? = null,
    val dlMaxRate: String? = null,
    val ulAvgRate: String? = null,
    val ulMaxRate: String? = null,
)

data class DeviceHardwareInfo(
    val model: String? = null,
    val swVersion: String? = null,
    val hwVersion: String? = null,
    val serialNumber: String? = null,
    val imei: String? = null,
    val imsi: String? = null,
    val msisdn: String? = null,
    val iccid: String? = null,
    val eid: String? = null,
    val macAddress: String? = null,
    val supportedBands: String? = null,
    val operatorName: String? = null,
    val connectionStatus: String? = null,
    val connectionDuration: String? = null,
    val hostName: String? = null,
    val firewallStatus: String? = null,
    val swCreationDate: String? = null,
)

data class WanNetworkInfo(
    val ipv4Addr: String? = null,
    val ipv4Gateway: String? = null,
    val ipv4Dns: String? = null,
    val ipv6Addr: String? = null,
    val ipv6Prefix: String? = null,
    val ipv6Dns: String? = null,
    val clatIp: String? = null,
)

data class ConnectedLanClient(
    val deviceType: String,
    val ip: String,
    val mac: String,
    val hostname: String,
    val leaseTime: String,
)

data class DiagnosticsInfo(
    val webUiStatus: String = "idle",
    val webUiMessage: String? = null,
    val telnetEnabled: Boolean = false,
    val telnetStatus: String = "disabled",
    val telnetMessage: String? = null,
)

data class OduSnapshot(
    val hardwareName: String = "SERCOMM JODU5164X",
    val linkState: OduLinkState = OduLinkState.IDLE,
    val statusMessage: String? = null,
    val simStatus: String = "ok",
    val signalBars: Int? = null,
    val operatingMode: String? = null,
    val rrcState: String? = null,
    val plmn: String? = null,
    val signalScorePct: Int? = null,
    val primaryCell: CellMetrics = CellMetrics(),
    val secondaryCell: CellMetrics? = null,
    val tac: String? = null,
    val globalCellId: String? = null,
    val timingAdvance: Int? = null,
    val ethLink: EthLinkInfo? = null,
    val dataUsage: DataUsageStats? = null,
    val cpu: CpuStats? = null,
    val memory: MemoryStats? = null,
    val uptimeSeconds: Long? = null,
    val uptimeDisplay: String? = null,
    val conntrack: Pair<Int, Int>? = null,
    val thermals: List<ThermalZone> = emptyList(),
    val cellLockStatus: String? = null,
    val neighbors: List<NeighborCell> = emptyList(),
    val deviceInfo: DeviceHardwareInfo? = null,
    val wanInfo: WanNetworkInfo? = null,
    val lanClients: List<ConnectedLanClient> = emptyList(),
    val diagnostics: DiagnosticsInfo = DiagnosticsInfo(),
    val timestampMs: Long = System.currentTimeMillis(),
)

data class OduCommandResult(
    val ok: Boolean,
    val command: String = "",
    val output: String,
    val error: String? = null,
)
