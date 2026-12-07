package com.joduextended.app.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joduextended.app.ops.OduParsers
import com.joduextended.app.ops.OduSnapshot
import com.joduextended.app.ui.AlertBanner
import com.joduextended.app.ui.HorizontalProgressBar
import com.joduextended.app.ui.StatusBadge
import com.joduextended.app.ui.rsrpColor
import com.joduextended.app.ui.sinrColor
import com.joduextended.app.ui.theme.OnyxColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AimingScreen(
    snapshot: OduSnapshot,
    startRsrp: Int?,
    peakRsrp: Int?,
    peakSinr: Int?,
    initialPci: String?,
    audioMuted: Boolean,
    onToggleAudio: () -> Unit,
    onResetPeak: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = OnyxColors.current
    val curRsrp = snapshot.primaryCell.rsrp
    val curSinr = snapshot.primaryCell.sinr
    val curRsrq = snapshot.primaryCell.rsrq
    val curPci = snapshot.primaryCell.pci

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(p.bg),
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
                        text = "Outdoor Antenna Alignment",
                        color = p.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(p.blue),
                        )
                        Text(
                            text = "REAL-TIME 1S ALIGNMENT STREAM",
                            color = p.blue,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        )
                    }
                }
                OutlinedButton(onClick = onExit) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Exit")
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onToggleAudio,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (!audioMuted) p.green else p.surface,
                        contentColor = if (!audioMuted) p.bg else p.textPrimary,
                    ),
                    border = BorderStroke(1.dp, if (!audioMuted) p.green else p.border),
                ) {
                    Icon(
                        imageVector = if (audioMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (audioMuted) "Audio: OFF" else "Audio: ON", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onResetPeak,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset Peak", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (initialPci != null && curPci != null && curPci != initialPci) {
            item {
                AlertBanner(
                    title = "TOWER HANDOVER DETECTED",
                    text = "Serving Cell changed from PCI $initialPci to $curPci! You may have turned away from your target tower.",
                    accent = p.amber,
                )
            }
        }

        // Card 1: Primary Signal Strength (RSRP)
        item {
            val col = rsrpColor(curRsrp)
            val qualPct = OduParsers.signalQualityPercent(curRsrp)
            val qualText = when {
                qualPct == null -> "Sampling..."
                qualPct >= 75 -> "Excellent Coverage ($qualPct%)"
                qualPct >= 45 -> "Good Signal ($qualPct%)"
                else -> "Weak Signal ($qualPct%)"
            }
            val delta = if (curRsrp != null && startRsrp != null) curRsrp - startRsrp else null
            val deltaText = when {
                delta == null -> "● 0 dBm (baseline)"
                delta > 0 -> "▲ +$delta dBm from start"
                delta < 0 -> "▼ $delta dBm from start"
                else -> "● 0 dBm (baseline)"
            }
            val deltaCol = when {
                delta == null || delta == 0 -> p.neutral
                delta > 0 -> p.green
                else -> p.rose
            }
            val fillFrac = curRsrp?.let { ((it + 120f) / 60f).coerceIn(0f, 1f) } ?: 0f
            val peakFrac = peakRsrp?.let { ((it + 120f) / 60f).coerceIn(0f, 1f) }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = p.surface,
                border = BorderStroke(1.dp, p.border),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "PRIMARY SIGNAL STRENGTH (RSRP)",
                        color = p.textDim,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = curRsrp?.toString() ?: "--",
                            color = col,
                            fontSize = 48.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "dBm",
                            color = p.textDim,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusBadge(qualText, col)
                        StatusBadge(deltaText, deltaCol)
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalProgressBar(
                        fraction = fillFrac,
                        color = col,
                        peakFraction = peakFrac,
                        height = 10.dp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("-120 dBm (Poor)", color = p.textDim, fontSize = 11.sp)
                        Text(
                            text = "PEAK: ${peakRsrp?.let { "$it dBm" } ?: "-- dBm"}",
                            color = p.amber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        )
                        Text("-60 dBm (Max)", color = p.textDim, fontSize = 11.sp)
                    }
                }
            }
        }

        // Card 2: Radio Purity & Interference (SINR)
        item {
            val colS = sinrColor(curSinr)
            val sinrQual = when {
                curSinr == null -> "Sampling..."
                curSinr >= 15 -> "Pristine Radio (Low Noise)"
                curSinr >= 5 -> "Moderate Quality"
                else -> "High Noise / Interference"
            }
            val fillFracS = curSinr?.let { ((it + 5f) / 35f).coerceIn(0f, 1f) } ?: 0f
            val peakFracS = peakSinr?.let { ((it + 5f) / 35f).coerceIn(0f, 1f) }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = p.surface,
                border = BorderStroke(1.dp, p.border),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "RADIO PURITY & INTERFERENCE (SINR)",
                        color = p.textDim,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = curSinr?.let { if (it > 0) "+$it" else "$it" } ?: "--",
                            color = colS,
                            fontSize = 48.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "dB",
                            color = p.textDim,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusBadge(sinrQual, colS)
                        StatusBadge("RSRQ: ${curRsrq?.let { "$it dB" } ?: "-- dB"}", p.neutral)
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalProgressBar(
                        fraction = fillFracS,
                        color = colS,
                        peakFraction = peakFracS,
                        height = 10.dp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("-5 dB (Noisy)", color = p.textDim, fontSize = 11.sp)
                        Text(
                            text = "PEAK: ${peakSinr?.let { (if (it > 0) "+$it" else "$it") + " dB" } ?: "-- dB"}",
                            color = p.amber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        )
                        Text("+30 dB (Pristine)", color = p.textDim, fontSize = 11.sp)
                    }
                }
            }
        }

        // Active Serving Cell Context Bar
        item {
            val scc = snapshot.secondaryCell
            val pBw = OduParsers.parseBwMHz(snapshot.primaryCell.bandwidthMhz)
            val sBw = OduParsers.parseBwMHz(scc?.bandwidthMhz)
            val totalBw = pBw + sBw
            val taStr = OduParsers.formatTowerDistance(snapshot.timingAdvance)

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = p.subCardBg,
                border = BorderStroke(1.dp, p.border),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "ACTIVE SERVING CELL",
                        color = p.textDim,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                    Text(
                        text = buildString {
                            append(snapshot.plmn ?: "JioTrue 5G")
                            append(" · Band ")
                            append(snapshot.primaryCell.band ?: "--")
                            append(" · PCI ")
                            append(curPci ?: "--")
                            append(" · ARFCN ")
                            append(snapshot.primaryCell.arfcn ?: "--")
                            if (taStr != "--") append(" · $taStr")
                        },
                        color = p.textPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                    if (scc != null) {
                        Text(
                            text = "Carrier Aggregation: Active${if (totalBw > 0) " · Total: $totalBw MHz DL" else ""} (SCC ${scc.band ?: "--"} · RSRP ${scc.rsrp?.let { "$it dBm" } ?: "--"})",
                            color = p.purple,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    } else {
                        Text(
                            text = "Carrier Aggregation: Single Carrier",
                            color = p.textMuted,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }

        // Field Guide
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = p.subCardBg,
                border = BorderStroke(1.dp, p.border),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Default.Radar, contentDescription = null, tint = p.blue, modifier = Modifier.size(15.dp))
                        Text(
                            text = "Outdoor Antenna Aiming Field Guide",
                            color = p.blue,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text("• Rotate horizontally in slow 5°–10° increments and pause 2s at each angle for modem AGC to settle.", color = p.textMuted, fontSize = 11.5.sp)
                    Text("• Use Reset Peak whenever relocating or adjusting elevation for a fresh baseline.", color = p.textMuted, fontSize = 11.5.sp)
                    Text("• If target tower is known, lock the cell in the Cells tab to avoid handovers while turning.", color = p.textMuted, fontSize = 11.5.sp)
                }
            }
        }
    }
}
