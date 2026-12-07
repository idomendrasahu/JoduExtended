package com.joduextended.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joduextended.app.ops.WidgetId
import com.joduextended.app.ui.theme.OnyxColors

@Composable
fun WidgetsCustomizerDialog(
    currentVisible: Set<WidgetId>,
    currentOrder: List<WidgetId>,
    onDismiss: () -> Unit,
    onResetDefaults: () -> Unit,
    onSaveLayout: (Set<WidgetId>, List<WidgetId>) -> Unit,
) {
    val p = OnyxColors.current
    var selected by remember { mutableStateOf(currentVisible) }
    var order by remember { mutableStateOf(currentOrder) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.surface,
        title = {
            Column {
                Text(
                    text = "Telemetry Widgets & Order",
                    color = p.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                )
                Text(
                    text = "Toggle widgets on/off and use ↑ ↓ arrows to reorder your dashboard.",
                    color = p.textMuted,
                    fontSize = 11.5.sp,
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { selected = WidgetId.entries.toSet() },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Show All", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { selected = emptySet() },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Hide All", fontSize = 12.sp)
                    }
                    TextButton(
                        onClick = {
                            onResetDefaults()
                            onDismiss()
                        },
                    ) {
                        Text("Reset", fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    order.forEachIndexed { idx, w ->
                        val checked = w in selected
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selected = if (checked) selected - w else selected + w
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = p.subCardBg,
                            border = BorderStroke(1.dp, if (checked) p.blue.copy(alpha = 0.5f) else p.border),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selected = if (isChecked) selected + w else selected - w
                                    },
                                )
                                Spacer(Modifier.width(4.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = w.title,
                                            color = p.textPrimary,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (w.requiresTelnet) {
                                            StatusBadge("TELNET", p.purple)
                                        }
                                    }
                                    Text(
                                        text = w.description,
                                        color = p.textMuted,
                                        fontSize = 10.5.sp,
                                        lineHeight = 13.5.sp,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(
                                        enabled = idx > 0,
                                        onClick = {
                                            if (idx > 0) {
                                                val mutable = order.toMutableList()
                                                val item = mutable.removeAt(idx)
                                                mutable.add(idx - 1, item)
                                                order = mutable
                                            }
                                        },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            Icons.Default.ArrowUpward,
                                            contentDescription = "Move Up",
                                            tint = if (idx > 0) p.blue else p.textDim.copy(alpha = 0.35f),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    IconButton(
                                        enabled = idx < order.lastIndex,
                                        onClick = {
                                            if (idx < order.lastIndex) {
                                                val mutable = order.toMutableList()
                                                val item = mutable.removeAt(idx)
                                                mutable.add(idx + 1, item)
                                                order = mutable
                                            }
                                        },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            Icons.Default.ArrowDownward,
                                            contentDescription = "Move Down",
                                            tint = if (idx < order.lastIndex) p.blue else p.textDim.copy(alpha = 0.35f),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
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
                    onSaveLayout(selected, order)
                    onDismiss()
                },
            ) {
                Text("Save Layout", color = p.bg, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
