package com.joduextended.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joduextended.app.ops.NeighborCell
import com.joduextended.app.ops.OduSnapshot
import com.joduextended.app.ui.AlertBanner
import com.joduextended.app.ui.OnyxCard
import com.joduextended.app.ui.StatusBadge
import com.joduextended.app.ui.rsrpColor
import com.joduextended.app.ui.rsrqColor
import com.joduextended.app.ui.theme.OnyxColors

@Composable
fun CellsScreen(
    snapshot: OduSnapshot,
    neighbors: List<NeighborCell>,
    isScanning: Boolean,
    isBusy: Boolean,
    onScan: () -> Unit,
    onLockCell: (pci: String, arfcn: String) -> Unit,
    onUnlockCell: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = OnyxColors.current
    var showManualLock by remember { mutableStateOf(false) }
    var pendingLock by remember { mutableStateOf<Pair<String, String>?>(null) }
    var confirmUnlock by remember { mutableStateOf(false) }

    val lockStatus = snapshot.cellLockStatus ?: "UNKNOWN"
    val isLocked = lockStatus != "UNLOCK" && lockStatus != "UNKNOWN"

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            OnyxCard(
                title = "5G NR Cell Lock & Tower Control",
                icon = Icons.Default.Radar,
                badge = {
                    StatusBadge(
                        text = if (isLocked) "LOCKED ($lockStatus)" else "UNLOCKED (AUTO)",
                        color = if (isLocked) p.rose else p.green,
                    )
                },
            ) {
                Text(
                    text = if (snapshot.diagnostics.telnetEnabled) {
                        "Using Telnet cricli / atcli (with WebUI HTTPS support)."
                    } else {
                        "Using WebUI HTTPS neighbor scanner & cell lock."
                    },
                    color = p.textMuted,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onScan,
                        enabled = !isScanning && !isBusy,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = p.blue),
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = p.bg)
                        } else {
                            Icon(Icons.Default.Radar, contentDescription = null)
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(if (isScanning) "Scanning..." else "Scan Cells", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { showManualLock = true },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Manual Lock")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { confirmUnlock = true },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = p.rose),
                ) {
                    Icon(Icons.Default.LockOpen, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Unlock Cell (Restore Auto Selection)", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (neighbors.isEmpty()) {
            item {
                OnyxCard {
                    Text(
                        text = "No neighboring cells detected yet. Tap \"Scan Cells\" above or use Manual Lock to bind to a specific tower.",
                        color = p.textMuted,
                        fontSize = 13.sp,
                    )
                }
            }
        } else {
            items(neighbors, key = { "${it.pci}_${it.arfcn}" }) { cell ->
                OnyxCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "PCI ${cell.pci}",
                                    color = p.amber,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 15.sp,
                                )
                                cell.band?.let { StatusBadge(it, p.blue) }
                                if (cell.isServing) StatusBadge("Serving (PCC)", p.green)
                                else if (cell.isSecondary) StatusBadge("Secondary (SCC)", p.purple)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "NR-ARFCN: ${cell.arfcn}",
                                color = p.textMuted,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "RSRP: ${cell.rsrp?.let { "$it dBm" } ?: "--"}",
                                    color = rsrpColor(cell.rsrp),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Text(
                                    text = "RSRQ: ${cell.rsrq?.let { "$it dB" } ?: "--"}",
                                    color = rsrqColor(cell.rsrq),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        }
                        if (cell.isServing) {
                            StatusBadge("ACTIVE", p.green)
                        } else {
                            Button(
                                onClick = { pendingLock = cell.pci to cell.arfcn },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = p.blue),
                            ) {
                                Text("Lock", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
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
                    Text("Lock modem to any specific Physical Cell ID (PCI) and Frequency Channel (ARFCN):", color = p.textMuted, fontSize = 12.sp)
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
                ) { Text("Lock to Cell") }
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
                Text(
                    "Lock modem to PCI $pci / ARFCN $arfcn? Connectivity may drop until you unlock it.",
                    color = p.textMuted,
                )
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
            text = { Text("Remove the current cell lock and restore automatic cell selection?", color = p.textMuted) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = p.green),
                    onClick = {
                        confirmUnlock = false
                        onUnlockCell()
                    },
                ) { Text("Unlock") }
            },
            dismissButton = {
                TextButton(onClick = { confirmUnlock = false }) { Text("Cancel") }
            },
        )
    }
}
