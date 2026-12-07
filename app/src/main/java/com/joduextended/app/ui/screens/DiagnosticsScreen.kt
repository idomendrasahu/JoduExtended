package com.joduextended.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joduextended.app.BuildConfig
import com.joduextended.app.data.TerminalEntry
import com.joduextended.app.ops.DiagCommandId
import com.joduextended.app.ops.OduCommandResult
import com.joduextended.app.ops.OduLinkState
import com.joduextended.app.ops.OduSnapshot
import com.joduextended.app.ui.AlertBanner
import com.joduextended.app.ui.OnyxCard
import com.joduextended.app.ui.ParamRow
import com.joduextended.app.ui.StatusBadge
import com.joduextended.app.ui.theme.OnyxColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiagnosticsScreen(
    snapshot: OduSnapshot,
    isDemoMode: Boolean,
    diagResults: List<Pair<DiagCommandId, OduCommandResult>>,
    terminalEntries: List<TerminalEntry>,
    isBusy: Boolean,
    onStartDemo: () -> Unit,
    onStopDemo: () -> Unit,
    onOpenDashboard: () -> Unit,
    onRunDiagnostic: (DiagCommandId) -> Unit,
    onRunTerminalCommand: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = OnyxColors.current
    var commandText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Interactive Onyx Demo moved to Diag Section
        item {
            OnyxCard(
                title = "Interactive Onyx Demo",
                badge = if (isDemoMode) {
                    { StatusBadge("RUNNING", p.green) }
                } else null,
            ) {
                Text(
                    text = "Simulate a live JODU51641 ODU with RF metrics, 2x CA, CDT pinout, neighbor scan, thermals, data usage logs, and all 9 CLI diagnostics without hardware.",
                    color = p.textMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isDemoMode) {
                        OutlinedButton(
                            onClick = onOpenDashboard,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("View Dashboard", fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = onStopDemo,
                            colors = ButtonDefaults.buttonColors(containerColor = p.rose),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Stop Demo", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = onStartDemo,
                            colors = ButtonDefaults.buttonColors(containerColor = p.teal),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = p.bg)
                            Spacer(Modifier.width(6.dp))
                            Text("Launch Interactive Demo", color = p.bg, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (!snapshot.diagnostics.telnetEnabled && snapshot.linkState == OduLinkState.ONLINE) {
            item {
                AlertBanner(
                    title = "Telnet Disabled",
                    text = "Onyx CLI diagnostics (jodu5164x-diag.sh) and AT/cricli terminal require Telnet. Enable Telnet in ODU Settings, or test using Interactive Demo above.",
                    accent = p.blue,
                )
            }
        }

        // 1-Tap Onyx Diagnostics (from jodu5164x-diag.sh)
        item {
            OnyxCard(
                title = "Onyx Diagnostic Runner",
                icon = Icons.Default.Build,
            ) {
                Text(
                    text = "1-tap read-only ODU diagnostic queries matching jodu5164x-diag.sh:",
                    color = p.textMuted,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DiagCommandId.entries.forEach { cmd ->
                        OutlinedButton(
                            onClick = { onRunDiagnostic(cmd) },
                            enabled = !isBusy,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(cmd.label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (diagResults.isNotEmpty()) {
            items(diagResults, key = { it.first.id }) { (cmd, res) ->
                OnyxCard(
                    title = cmd.label,
                    badge = {
                        StatusBadge(
                            text = if (res.ok) "OK" else "FAILED",
                            color = if (res.ok) p.green else p.rose,
                        )
                    },
                ) {
                    Text(
                        text = "$ ${res.command}",
                        color = p.blue,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = p.subCardBg,
                        border = BorderStroke(1.dp, p.border),
                    ) {
                        Text(
                            text = if (res.ok) res.output else (res.error ?: "Error"),
                            color = if (res.ok) p.textPrimary else p.rose,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }
        }

        // Interactive AT / cricli Terminal
        item {
            OnyxCard(
                title = "AT / cricli Shell Terminal",
                icon = Icons.Default.Terminal,
            ) {
                Text(
                    text = "Commands starting with AT are automatically wrapped in atcli '...'.",
                    color = p.textMuted,
                    fontSize = 11.5.sp,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("AT+BNRINFO", "AT+NRCAINFO", "cricli cell_location", "cricli wwan_stats").forEach { preset ->
                        FilterChip(
                            selected = false,
                            onClick = { commandText = preset },
                            label = { Text(preset, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = commandText,
                        onValueChange = { commandText = it },
                        label = { Text("Command (AT+... or cricli ...)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = commandText.isNotBlank() && !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = p.blue),
                        onClick = {
                            val cmd = commandText
                            commandText = ""
                            onRunTerminalCommand(cmd)
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                    }
                }
            }
        }

        items(terminalEntries) { entry ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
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
                            text = "$ ${entry.command}",
                            color = p.blue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                        )
                        StatusBadge(if (entry.ok) "OK" else "ERR", if (entry.ok) p.green else p.rose)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = entry.output,
                        color = if (entry.ok) p.textPrimary else p.rose,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }

        // About Section
        item {
            OnyxCard(
                title = "About JoduExtended",
                icon = Icons.Default.Info,
                badge = { StatusBadge("v${BuildConfig.VERSION_NAME}", p.teal) },
            ) {
                ParamRow("Developer", "Domendra Sahu", valueColor = p.teal)
                ParamRow("Target Device", "Jio 5G ODU (JODU51641 / JODU5164x)")
                ParamRow("Protocol", "Sercomm WebUI HTTPS + Telnet")
                ParamRow("Build Version", "v${BuildConfig.VERSION_NAME}", showDivider = false)
            }
        }
    }
}
