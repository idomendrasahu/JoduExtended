package com.joduextended.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joduextended.app.data.DeviceDraft
import com.joduextended.app.data.OnyxThemeMode
import com.joduextended.app.ui.theme.OnyxColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OduEditorDialog(
    initial: DeviceDraft,
    currentThemeMode: OnyxThemeMode? = null,
    onSelectThemeMode: ((OnyxThemeMode) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (DeviceDraft) -> Unit,
) {
    val p = OnyxColors.current
    var name by remember { mutableStateOf(initial.name) }
    var host by remember { mutableStateOf(initial.host) }
    var webUser by remember { mutableStateOf(initial.webUser) }
    var webPass by remember { mutableStateOf(initial.webPassword) }
    var showWebPass by remember { mutableStateOf(false) }

    var telnetEnabled by remember { mutableStateOf(initial.telnetEnabled) }
    var telnetPort by remember { mutableStateOf(initial.telnetPort.toString()) }
    var telnetUser by remember { mutableStateOf(initial.telnetUser) }
    var telnetPass by remember { mutableStateOf(initial.telnetPassword) }
    var showTelnetPass by remember { mutableStateOf(false) }

    var pollSec by remember { mutableFloatStateOf(initial.pollIntervalSec.coerceIn(1, 10).toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.surface,
        title = {
            Text(
                text = if (initial.id == 0L) "Add JODU5164x ODU" else "ODU Configuration & Settings",
                color = p.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Device Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                // WebUI HTTPS section
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = p.subCardBg,
                    border = BorderStroke(1.dp, p.border),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "WEBUI HTTPS CREDENTIALS",
                            color = p.blue,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                        )
                        OutlinedTextField(
                            value = host,
                            onValueChange = { host = it },
                            label = { Text("ODU IP Address") },
                            placeholder = { Text("192.168.225.1") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = webUser,
                            onValueChange = { webUser = it },
                            label = { Text("WebUI Username") },
                            placeholder = { Text("Admin") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = webPass,
                            onValueChange = { webPass = it },
                            label = { Text("WebUI Password") },
                            visualTransformation = if (showWebPass) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showWebPass = !showWebPass }) {
                                    Icon(
                                        if (showWebPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle password",
                                    )
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // Telnet Toggle + Credentials section
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = p.subCardBg,
                    border = BorderStroke(1.dp, if (telnetEnabled) p.blue.copy(alpha = 0.5f) else p.border),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ENABLE TELNET TELEMETRY",
                                    color = p.blue,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                )
                                Text(
                                    text = if (telnetEnabled) {
                                        "On — Nearby Cells, Cell Lock, CDT, Thermals, CPU/RAM & Diagnostics"
                                    } else {
                                        "Off — WebUI HTTPS only (RF metrics, CA, LAN, Data)"
                                    },
                                    color = p.textDim,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                )
                            }
                            Switch(
                                checked = telnetEnabled,
                                onCheckedChange = { telnetEnabled = it },
                            )
                        }

                        AnimatedVisibility(visible = telnetEnabled) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = telnetPort,
                                    onValueChange = { telnetPort = it.filter(Char::isDigit) },
                                    label = { Text("Telnet Port") },
                                    placeholder = { Text("23") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = telnetUser,
                                    onValueChange = { telnetUser = it },
                                    label = { Text("Telnet Username (optional)") },
                                    placeholder = { Text("Blank for d1, or root/admin for d2") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = telnetPass,
                                    onValueChange = { telnetPass = it },
                                    label = { Text("Telnet Password (optional)") },
                                    placeholder = { Text("Leave blank if none") },
                                    visualTransformation = if (showTelnetPass) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showTelnetPass = !showTelnetPass }) {
                                            Icon(
                                                if (showTelnetPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = "Toggle password",
                                            )
                                        }
                                    },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                // Polling interval
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = p.subCardBg,
                    border = BorderStroke(1.dp, p.border),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        val sec = pollSec.roundToInt().coerceIn(1, 10)
                        val hint = when (sec) {
                            1 -> "1s (Real-Time)"
                            3 -> "3s (Recommended)"
                            10 -> "10s (Low Load)"
                            else -> "${sec}s"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "POLLING INTERVAL",
                                color = p.blue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                            )
                            Text(
                                text = hint,
                                color = p.textPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Slider(
                            value = pollSec,
                            onValueChange = { pollSec = it },
                            valueRange = 1f..10f,
                            steps = 8,
                        )
                    }
                }

                // Theme selector when opened from Settings
                if (currentThemeMode != null && onSelectThemeMode != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = p.subCardBg,
                        border = BorderStroke(1.dp, p.border),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "THEME APPEARANCE",
                                color = p.blue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                            )
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OnyxThemeMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = currentThemeMode == mode,
                                        onClick = { onSelectThemeMode(mode) },
                                        label = { Text(mode.label, fontSize = 11.sp) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = p.green),
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.trim().ifEmpty { "JODU5164x" },
                            host = host.trim().ifEmpty { "192.168.225.1" },
                            webUser = webUser.trim().ifEmpty { "Admin" },
                            webPassword = webPass,
                            telnetEnabled = telnetEnabled,
                            telnetPort = telnetPort.toIntOrNull() ?: 23,
                            telnetUser = telnetUser.trim(),
                            telnetPassword = telnetPass,
                            pollIntervalSec = pollSec.roundToInt().coerceIn(1, 10),
                        )
                    )
                },
            ) {
                Text("Save & Connect", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
