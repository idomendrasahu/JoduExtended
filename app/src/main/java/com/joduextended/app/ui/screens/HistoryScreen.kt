package com.joduextended.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joduextended.app.db.DataUsageLogEntity
import com.joduextended.app.db.SignalSampleEntity
import com.joduextended.app.ops.OduParsers
import com.joduextended.app.ui.OnyxCard
import com.joduextended.app.ui.ParamRow
import com.joduextended.app.ui.SparklineChart
import com.joduextended.app.ui.StatusBadge
import com.joduextended.app.ui.rsrpColor
import com.joduextended.app.ui.sinrColor
import com.joduextended.app.ui.tempColor
import com.joduextended.app.ui.theme.OnyxColors
import com.joduextended.app.ui.usagePctColor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class HistoryTab(val label: String) {
    RF("RF Signal"),
    DATA("Data Usage"),
    SYSTEM("System"),
}

@Composable
fun HistoryScreen(
    activeDeviceId: Long?,
    isDemoMode: Boolean,
    demoSamples: List<SignalSampleEntity>,
    demoDataLogs: List<DataUsageLogEntity>,
    observeHistory: (Long) -> Flow<List<SignalSampleEntity>>,
    observeDataLogs: (Long) -> Flow<List<DataUsageLogEntity>>,
    onClearHistory: (Long?) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = OnyxColors.current
    val clipboard = LocalClipboardManager.current
    var selectedTab by remember { mutableStateOf(HistoryTab.DATA) }
    var confirmClear by remember { mutableStateOf(false) }

    val samplesFlow = remember(activeDeviceId) {
        if (activeDeviceId != null) observeHistory(activeDeviceId) else flowOf(emptyList())
    }
    val dataLogsFlow = remember(activeDeviceId) {
        if (activeDeviceId != null) observeDataLogs(activeDeviceId) else flowOf(emptyList())
    }
    val dbSamples by samplesFlow.collectAsState(initial = emptyList())
    val dbDataLogs by dataLogsFlow.collectAsState(initial = emptyList())

    val samples = if (activeDeviceId != null) dbSamples else if (isDemoMode) demoSamples else emptyList()
    val dataLogs = if (activeDeviceId != null) dbDataLogs else if (isDemoMode) demoDataLogs else emptyList()

    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    val dateTimeFmt = remember { SimpleDateFormat("dd MMM HH:mm:ss", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "History & Data Monitor",
                        color = p.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = if (activeDeviceId != null) {
                            "${samples.size} RF samples · ${dataLogs.size} data logs saved locally"
                        } else if (isDemoMode) {
                            "Demo session (${samples.size} samples · ${dataLogs.size} logs)"
                        } else {
                            "Connect an ODU or launch Demo in Diag tab"
                        },
                        color = p.textMuted,
                        fontSize = 11.5.sp,
                    )
                }
                if (samples.isNotEmpty() || dataLogs.isNotEmpty()) {
                    Row {
                        IconButton(
                            onClick = {
                                val csv = buildExportCsv(selectedTab, samples, dataLogs, dateTimeFmt)
                                clipboard.setText(AnnotatedString(csv))
                                onShowMessage("Copied ${selectedTab.label} CSV to clipboard")
                            },
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Export CSV", tint = p.blue)
                        }
                        IconButton(onClick = { confirmClear = true }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Clear Logs", tint = p.rose)
                        }
                    }
                }
            }
        }

        // Sub-tab switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HistoryTab.entries.forEach { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(tab.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    )
                }
            }
        }

        if (activeDeviceId == null && !isDemoMode) {
            item {
                OnyxCard(title = "Local Telemetry & Data Logs", icon = Icons.AutoMirrored.Filled.ShowChart) {
                    Text(
                        text = "Connect a saved JODU5164x device (or launch Interactive Demo in the Diag tab) to record persistent local RF, thermal, CPU/RAM, and Data Usage Monitoring logs.",
                        color = p.textMuted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
            }
            return@LazyColumn
        }

        when (selectedTab) {
            HistoryTab.RF -> {
                if (samples.isEmpty()) {
                    item {
                        OnyxCard(title = "RF Signal History") {
                            Text("Collecting RF samples every 10 seconds...", color = p.textMuted, fontSize = 13.sp)
                        }
                    }
                } else {
                    val rsrpVals = samples.mapNotNull { it.rsrp }
                    val sinrVals = samples.mapNotNull { it.sinr }
                    val chrono = samples.reversed()

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OnyxCard(modifier = Modifier.weight(1f)) {
                                Text("AVG RSRP", color = p.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                val avg = if (rsrpVals.isNotEmpty()) rsrpVals.average().roundToInt() else null
                                Text(
                                    text = avg?.let { "$it dBm" } ?: "—",
                                    color = rsrpColor(avg),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Text(
                                    text = if (rsrpVals.isNotEmpty()) "${rsrpVals.min()}..${rsrpVals.max()}" else "—",
                                    color = p.textDim,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                            OnyxCard(modifier = Modifier.weight(1f)) {
                                Text("AVG SINR", color = p.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                val avgS = if (sinrVals.isNotEmpty()) sinrVals.average().roundToInt() else null
                                Text(
                                    text = avgS?.let { "$it dB" } ?: "—",
                                    color = sinrColor(avgS),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Text(
                                    text = if (sinrVals.isNotEmpty()) "${sinrVals.min()}..${sinrVals.max()}" else "—",
                                    color = p.textDim,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                            OnyxCard(modifier = Modifier.weight(1f)) {
                                Text("PCIs SEEN", color = p.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                val pcis = samples.mapNotNull { it.pci }.distinct()
                                Text(
                                    text = "${pcis.size}",
                                    color = p.blue,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Text(
                                    text = pcis.take(2).joinToString(",").ifEmpty { "—" },
                                    color = p.textDim,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        }
                    }

                    item {
                        OnyxCard(title = "RSRP Trend (dBm)") {
                            SparklineChart(
                                values = chrono.mapNotNull { it.rsrp?.toFloat() },
                                color = p.green,
                                minVal = -125f,
                                maxVal = -60f,
                                height = 64.dp,
                            )
                        }
                    }

                    item {
                        OnyxCard(title = "SINR Trend (dB)") {
                            SparklineChart(
                                values = chrono.mapNotNull { it.sinr?.toFloat() },
                                color = p.blue,
                                minVal = -5f,
                                maxVal = 35f,
                                height = 64.dp,
                            )
                        }
                    }

                    items(samples.take(60), key = { "rf_${it.id}_${it.timestampMs}" }) { s ->
                        OnyxCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = timeFmt.format(Date(s.timestampMs)),
                                    color = p.textDim,
                                    fontSize = 11.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Text(
                                    text = listOfNotNull(s.band, s.pci?.let { "PCI $it" }, s.arfcn).joinToString(" · "),
                                    color = p.textMuted,
                                    fontSize = 11.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "RSRP ${s.rsrp?.let { "$it dBm" } ?: "--"}",
                                    color = rsrpColor(s.rsrp),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Text(
                                    text = "RSRQ ${s.rsrq?.let { "$it dB" } ?: "--"}",
                                    color = p.textMuted,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Text(
                                    text = "SINR ${s.sinr?.let { "$it dB" } ?: "--"}",
                                    color = sinrColor(s.sinr),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        }
                    }
                }
            }

            HistoryTab.DATA -> {
                if (dataLogs.isEmpty()) {
                    item {
                        OnyxCard(title = "Data Usage Monitoring System", icon = Icons.Default.Speed) {
                            Text(
                                text = "Recording local data usage snapshots every 30 seconds...",
                                color = p.textMuted,
                                fontSize = 13.sp,
                            )
                        }
                    }
                } else {
                    val latest = dataLogs.first()
                    val now = System.currentTimeMillis()
                    val cutoff24h = now - 24L * 60L * 60L * 1000L
                    val totalDeltaRx = dataLogs.sumOf { it.deltaReceivedBytes }
                    val totalDeltaTx = dataLogs.sumOf { it.deltaSentBytes }
                    val last24hTotal = dataLogs.filter { it.timestampMs >= cutoff24h }
                        .sumOf { it.deltaReceivedBytes + it.deltaSentBytes }
                    val chronoLogs = dataLogs.reversed()

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OnyxCard(modifier = Modifier.weight(1f)) {
                                Text("LOGGED RX Δ", color = p.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = OduParsers.formatBytes(totalDeltaRx),
                                    color = p.green,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Text("Downloaded", color = p.textDim, fontSize = 10.5.sp)
                            }
                            OnyxCard(modifier = Modifier.weight(1f)) {
                                Text("LOGGED TX Δ", color = p.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = OduParsers.formatBytes(totalDeltaTx),
                                    color = p.blue,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Text("Uploaded", color = p.textDim, fontSize = 10.5.sp)
                            }
                            OnyxCard(modifier = Modifier.weight(1f)) {
                                Text("24H TOTAL", color = p.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = OduParsers.formatBytes(last24hTotal),
                                    color = p.teal,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Text("${dataLogs.size} logs", color = p.textDim, fontSize = 10.5.sp)
                            }
                        }
                    }

                    item {
                        OnyxCard(
                            title = "Session Traffic Trend (MB)",
                            badge = { StatusBadge("DL ${latest.receivedLabel}", p.green) },
                        ) {
                            val mbSeries = chronoLogs.map { (it.receivedBytes / (1024f * 1024f)) }
                            SparklineChart(values = mbSeries, color = p.teal, height = 64.dp)
                            Spacer(Modifier.height(8.dp))
                            ParamRow("Latest Session DL", latest.receivedLabel, valueColor = p.green)
                            ParamRow("Latest Session UL", latest.sentLabel, valueColor = p.blue, showDivider = false)
                        }
                    }

                    items(dataLogs.take(80), key = { "du_${it.id}_${it.timestampMs}" }) { log ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = p.surface,
                            border = BorderStroke(1.dp, p.border),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = dateTimeFmt.format(Date(log.timestampMs)),
                                        color = p.textDim,
                                        fontSize = 11.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                    val dSum = log.deltaReceivedBytes + log.deltaSentBytes
                                    StatusBadge(
                                        text = if (dSum > 0L) "+${OduParsers.formatBytes(dSum)}" else "SNAPSHOT",
                                        color = if (dSum > 0L) p.teal else p.neutral,
                                    )
                                }
                                Spacer(Modifier.height(5.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "RX ${log.receivedLabel} (+${OduParsers.formatBytes(log.deltaReceivedBytes)})",
                                        color = p.green,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                    Text(
                                        text = "TX ${log.sentLabel}",
                                        color = p.blue,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                                if (!log.dlRateLabel.isNullOrBlank() || !log.ulRateLabel.isNullOrBlank()) {
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = "Rate: DL ${log.dlRateLabel ?: "—"} · UL ${log.ulRateLabel ?: "—"}",
                                        color = p.textMuted,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HistoryTab.SYSTEM -> {
                val chrono = samples.reversed()
                val tempList = chrono.mapNotNull { it.maxTempC?.toFloat() }
                val cpuList = chrono.mapNotNull { it.cpuPct?.toFloat() }
                val memList = chrono.mapNotNull { it.memUsedMb?.toFloat() }

                if (tempList.isEmpty() && cpuList.isEmpty() && memList.isEmpty()) {
                    item {
                        OnyxCard(title = "System & Thermal History", icon = Icons.Default.Memory) {
                            Text("Waiting for CPU, RAM, or thermal samples...", color = p.textMuted, fontSize = 13.sp)
                        }
                    }
                } else {
                    if (cpuList.isNotEmpty()) {
                        item {
                            val avgCpu = cpuList.average().roundToInt()
                            OnyxCard(
                                title = "CPU Utilization History (%)",
                                badge = { StatusBadge("AVG $avgCpu%", usagePctColor(avgCpu.toDouble())) },
                            ) {
                                SparklineChart(values = cpuList, color = p.blue, minVal = 0f, maxVal = 100f, height = 64.dp)
                            }
                        }
                    }
                    if (memList.isNotEmpty()) {
                        item {
                            val latestMb = memList.last().roundToInt()
                            OnyxCard(
                                title = "Memory Used History (MB)",
                                badge = { StatusBadge("$latestMb MB", p.purple) },
                            ) {
                                SparklineChart(values = memList, color = p.purple, height = 64.dp)
                            }
                        }
                    }
                    if (tempList.isNotEmpty()) {
                        item {
                            val maxT = tempList.max().toDouble()
                            OnyxCard(
                                title = "Peak Thermal History (°C)",
                                badge = { StatusBadge("MAX ${((maxT * 10).roundToInt() / 10.0)}°C", tempColor(maxT)) },
                            ) {
                                SparklineChart(values = tempList, color = p.amber, minVal = 25f, maxVal = 85f, height = 64.dp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = p.surface,
            title = { Text("Clear Local Logs?", color = p.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Delete all saved RF signal samples and local data usage monitoring logs for this ODU?",
                    color = p.textMuted,
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = p.rose),
                    onClick = {
                        confirmClear = false
                        onClearHistory(activeDeviceId)
                    },
                ) { Text("Clear All", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            },
        )
    }
}

private fun buildExportCsv(
    tab: HistoryTab,
    samples: List<SignalSampleEntity>,
    dataLogs: List<DataUsageLogEntity>,
    fmt: SimpleDateFormat,
): String = buildString {
    when (tab) {
        HistoryTab.DATA -> {
            appendLine("timestamp,received_bytes,sent_bytes,delta_rx_bytes,delta_tx_bytes,dl_rate,ul_rate")
            dataLogs.forEach {
                appendLine("${fmt.format(Date(it.timestampMs))},${it.receivedBytes},${it.sentBytes},${it.deltaReceivedBytes},${it.deltaSentBytes},${it.dlRateLabel.orEmpty()},${it.ulRateLabel.orEmpty()}")
            }
        }
        HistoryTab.RF, HistoryTab.SYSTEM -> {
            appendLine("timestamp,band,pci,arfcn,rsrp,rsrq,sinr,cpu_pct,mem_mb,max_temp_c")
            samples.forEach {
                appendLine("${fmt.format(Date(it.timestampMs))},${it.band.orEmpty()},${it.pci.orEmpty()},${it.arfcn.orEmpty()},${it.rsrp ?: ""},${it.rsrq ?: ""},${it.sinr ?: ""},${it.cpuPct ?: ""},${it.memUsedMb ?: ""},${it.maxTempC ?: ""}")
            }
        }
    }
}
