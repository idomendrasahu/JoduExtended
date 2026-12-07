package com.joduextended.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.joduextended.app.data.DeviceDraft
import com.joduextended.app.data.OnyxThemeMode
import com.joduextended.app.db.OduDeviceEntity
import com.joduextended.app.ui.OduEditorDialog
import com.joduextended.app.ui.OnyxCard
import com.joduextended.app.ui.StatusBadge
import com.joduextended.app.ui.theme.OnyxColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DevicesScreen(
    devices: List<OduDeviceEntity>,
    activeDeviceId: Long?,
    isDemoMode: Boolean,
    themeMode: OnyxThemeMode,
    onSelectTheme: (OnyxThemeMode) -> Unit,
    onConnectDevice: (OduDeviceEntity) -> Unit,
    onSaveDevice: (DeviceDraft) -> Unit,
    onDeleteDevice: (Long) -> Unit,
    draftFromEntity: (OduDeviceEntity) -> DeviceDraft,
    modifier: Modifier = Modifier,
) {
    val p = OnyxColors.current
    var editingDraft by remember { mutableStateOf<DeviceDraft?>(null) }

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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "JoduExtended",
                            color = p.textPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        StatusBadge("v3.5.0", p.teal)
                    }
                    Text(
                        text = "Sercomm JODU51641 / JODU51642 5G ODU Manager",
                        color = p.textMuted,
                        fontSize = 12.sp,
                    )
                }
                Button(
                    onClick = { editingDraft = DeviceDraft() },
                    colors = ButtonDefaults.buttonColors(containerColor = p.teal),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = p.bg)
                    Spacer(Modifier.width(4.dp))
                    Text("Add ODU", color = p.bg, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (devices.isEmpty()) {
            item {
                OnyxCard(title = "Connect Your JODU5164x", icon = Icons.Default.CellTower) {
                    Text(
                        text = "Add your Sercomm JODU51641 or JODU51642 Outdoor Unit (default 192.168.225.1). Configure Direct WebUI HTTPS login and optionally toggle Telnet ON for TAC, Timing Advance, Thermal Sensors, CPU Breakdown, and CLI Diagnostics.",
                        color = p.textMuted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { editingDraft = DeviceDraft() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = p.blue),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Configure JODU5164x ODU", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            items(devices, key = { it.id }) { dev ->
                val isActive = activeDeviceId == dev.id && !isDemoMode
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onConnectDevice(dev) },
                    shape = RoundedCornerShape(16.dp),
                    color = p.surface,
                    border = BorderStroke(1.5.dp, if (isActive) p.teal else p.border),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.CellTower,
                            contentDescription = null,
                            tint = if (isActive) p.teal else p.textMuted,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = dev.name,
                                    color = p.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                )
                                if (isActive) StatusBadge("ACTIVE", p.green)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${dev.host} · WebUI: ${dev.webUser} · Poll: ${dev.pollIntervalSec}s",
                                color = p.textMuted,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                            Spacer(Modifier.height(5.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusBadge("WEBUI HTTPS", p.blue)
                                StatusBadge(
                                    text = if (dev.telnetEnabled) "TELNET ON :${dev.telnetPort}" else "TELNET OFF",
                                    color = if (dev.telnetEnabled) p.green else p.neutral,
                                )
                            }
                        }
                        IconButton(onClick = { editingDraft = draftFromEntity(dev) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = p.textMuted)
                        }
                        IconButton(onClick = { onDeleteDevice(dev.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = p.rose)
                        }
                    }
                }
            }
        }

        // App Theme Picker Card
        item {
            OnyxCard(
                title = "App Theme",
                badge = { StatusBadge(themeMode.label, p.teal) },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Default.Palette, contentDescription = null, tint = p.textMuted)
                    Text(
                        text = "Choose a dark or light palette across the whole app:",
                        color = p.textMuted,
                        fontSize = 12.sp,
                    )
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OnyxThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { onSelectTheme(mode) },
                            label = { Text(mode.label, fontSize = 11.5.sp) },
                        )
                    }
                }
            }
        }
    }

    editingDraft?.let { draft ->
        OduEditorDialog(
            initial = draft,
            currentThemeMode = themeMode,
            onSelectThemeMode = onSelectTheme,
            onDismiss = { editingDraft = null },
            onSave = { updated ->
                editingDraft = null
                onSaveDevice(updated)
            },
        )
    }
}
