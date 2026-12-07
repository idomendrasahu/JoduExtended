package com.joduextended.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joduextended.app.ops.OduLinkState
import com.joduextended.app.ui.theme.OnyxColors

@Composable
fun rsrpColor(rsrp: Int?): Color {
    val p = OnyxColors.current
    return when {
        rsrp == null -> p.neutral
        rsrp >= -85 -> p.green
        rsrp >= -100 -> p.amber
        else -> p.rose
    }
}

@Composable
fun rsrqColor(rsrq: Int?): Color {
    val p = OnyxColors.current
    return when {
        rsrq == null -> p.neutral
        rsrq >= -10 -> p.green
        rsrq >= -15 -> p.amber
        else -> p.rose
    }
}

@Composable
fun sinrColor(sinr: Int?): Color {
    val p = OnyxColors.current
    return when {
        sinr == null -> p.neutral
        sinr >= 15 -> p.green
        sinr >= 5 -> p.amber
        else -> p.rose
    }
}

@Composable
fun scoreColor(score: Int?): Color {
    val p = OnyxColors.current
    return when {
        score == null -> p.neutral
        score >= 70 -> p.green
        score >= 45 -> p.amber
        else -> p.rose
    }
}

@Composable
fun blerColor(blerRaw: String?): Color {
    val p = OnyxColors.current
    val v = blerRaw?.replace("%", "")?.trim()?.toDoubleOrNull() ?: return p.neutral
    return when {
        v <= 2.0 -> p.green
        v <= 10.0 -> p.amber
        else -> p.rose
    }
}

@Composable
fun speedColor(speedRaw: String?): Color {
    val p = OnyxColors.current
    val v = Regex("([\\d.]+)").find(speedRaw.orEmpty())?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: return p.neutral
    return when {
        v >= 2000.0 -> p.purple
        v >= 1000.0 -> p.green
        v >= 100.0 -> p.amber
        else -> p.rose
    }
}

@Composable
fun tempColor(tempC: Double?): Color {
    val p = OnyxColors.current
    return when {
        tempC == null -> p.neutral
        tempC <= 45.0 -> p.green
        tempC <= 62.0 -> p.amber
        else -> p.rose
    }
}

@Composable
fun usagePctColor(pct: Double?): Color {
    val p = OnyxColors.current
    return when {
        pct == null -> p.neutral
        pct <= 60.0 -> p.green
        pct <= 85.0 -> p.amber
        else -> p.rose
    }
}

@Composable
fun linkStateColor(state: OduLinkState): Color {
    val p = OnyxColors.current
    return when (state) {
        OduLinkState.ONLINE -> p.green
        OduLinkState.CONNECTING -> p.blue
        OduLinkState.PAUSED -> p.amber
        OduLinkState.REBOOTING -> p.amber
        OduLinkState.OFFLINE -> p.rose
        OduLinkState.IDLE -> p.neutral
    }
}

/**
 * Clean WrtPulse / JoduPulse-inspired card: flat surface, 1px hairline border,
 * crisp title inline with optional trailing pill badge.
 */
@Composable
fun OnyxCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    badge: (@Composable () -> Unit)? = null,
    onHide: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = OnyxColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = p.surface,
        border = BorderStroke(1.dp, p.border),
        shadowElevation = if (p.isDark) 0.dp else 1.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (title != null || badge != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (title != null) {
                        Text(
                            text = title,
                            color = p.textPrimary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (badge != null) badge()
                }
            }
            content()
        }
    }
}

@Composable
fun StatusBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.14f),
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ParamRow(
    label: String,
    value: String?,
    valueColor: Color? = null,
    showDot: Boolean = false,
    showDivider: Boolean = true,
) {
    val p = OnyxColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = p.textMuted,
                fontSize = 13.sp,
                modifier = Modifier.weight(0.45f),
            )
            Row(
                modifier = Modifier.weight(0.55f),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showDot && valueColor != null) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(valueColor),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = value?.takeIf { it.isNotBlank() } ?: "—",
                    color = valueColor ?: p.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(color = p.borderSubtle, thickness = 0.8.dp)
        }
    }
}

@Composable
fun SignalBarsMeter(bars: Int, color: Color, modifier: Modifier = Modifier) {
    val p = OnyxColors.current
    val count = bars.coerceIn(0, 4)
    val heights = listOf(6.dp, 10.dp, 14.dp, 18.dp)
    Row(
        modifier = modifier.height(18.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        heights.forEachIndexed { idx, h ->
            val active = idx < count
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(h)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(if (active) color else p.trackBg),
            )
        }
    }
}

@Composable
fun CircularArcGauge(
    pct: Double,
    color: Color,
    bigText: String,
    subText: String? = null,
    size: Dp = 108.dp,
) {
    val p = OnyxColors.current
    val clamped = pct.coerceIn(0.0, 100.0).toFloat()
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = 8.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = p.trackBg,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * (clamped / 100f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = bigText,
                color = color,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
            )
            if (!subText.isNullOrBlank()) {
                Text(
                    text = subText,
                    color = p.textDim,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

/**
 * Smooth gradient-filled sparkline with rounded joins and a glowing live endpoint dot,
 * matching the screenshot & WrtPulse charts.
 */
@Composable
fun SparklineChart(
    values: List<Float>,
    color: Color,
    modifier: Modifier = Modifier,
    minVal: Float? = null,
    maxVal: Float? = null,
    height: Dp = 52.dp,
) {
    val p = OnyxColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        if (values.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text("Sampling...", color = p.textDim, fontSize = 11.sp)
            }
        } else if (values.size == 1) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val lo = minVal ?: (values[0] - 5f)
                val hi = maxVal ?: (values[0] + 5f)
                val span = (hi - lo).takeIf { it > 0.001f } ?: 1f
                val padY = 6.dp.toPx()
                val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
                val norm = ((values[0] - lo) / span).coerceIn(0f, 1f)
                val y = size.height - padY - norm * usableH
                val fillPath = Path().apply {
                    moveTo(0f, size.height)
                    lineTo(0f, y)
                    lineTo(size.width, y)
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(listOf(color.copy(alpha = 0.22f), Color.Transparent)),
                )
                drawLine(
                    color = color,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                val tip = Offset(size.width - 4.dp.toPx(), y)
                drawCircle(color = color.copy(alpha = 0.28f), radius = 6.dp.toPx(), center = tip)
                drawCircle(color = color, radius = 3.5.dp.toPx(), center = tip)
            }
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val lo = minVal ?: values.minOrNull() ?: 0f
                val hi = maxVal ?: values.maxOrNull() ?: 1f
                val span = (hi - lo).takeIf { it > 0.001f } ?: 1f
                val stepX = size.width / (values.size - 1).coerceAtLeast(1)
                val padY = 6.dp.toPx()
                val usableH = (size.height - padY * 2f).coerceAtLeast(1f)

                val linePath = Path()
                val fillPath = Path()

                values.forEachIndexed { idx, v ->
                    val x = idx * stepX
                    val norm = ((v - lo) / span).coerceIn(0f, 1f)
                    val y = size.height - padY - norm * usableH
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, size.height)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                    if (idx == values.lastIndex) {
                        fillPath.lineTo(x, size.height)
                        fillPath.close()
                    }
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(color.copy(alpha = 0.28f), Color.Transparent),
                    ),
                )
                drawPath(
                    path = linePath,
                    color = color,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                val lastNorm = ((values.last() - lo) / span).coerceIn(0f, 1f)
                val lastY = size.height - padY - lastNorm * usableH
                val tip = Offset((values.size - 1) * stepX, lastY)
                drawCircle(color = color.copy(alpha = 0.28f), radius = 6.dp.toPx(), center = tip)
                drawCircle(color = color, radius = 3.5.dp.toPx(), center = tip)
            }
        }
    }
}

@Composable
fun HorizontalProgressBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    peakFraction: Float? = null,
    height: Dp = 8.dp,
) {
    val p = OnyxColors.current
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height + 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(4.dp))
                .background(p.trackBg),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(height)
                    .clip(RoundedCornerShape(4.dp))
                    .background(color),
            )
        }
        if (peakFraction != null) {
            val peak = peakFraction.coerceIn(0f, 1f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height + 6.dp),
            ) {
                val x = size.width * peak
                drawLine(
                    color = p.amber,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
fun AlertBanner(
    text: String,
    accent: Color,
    title: String? = null,
    action: (@Composable RowScope.() -> Unit)? = null,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        color = accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = text,
                    color = accent,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
            if (action != null) {
                Spacer(Modifier.width(8.dp))
                Row(content = action)
            }
        }
    }
}
