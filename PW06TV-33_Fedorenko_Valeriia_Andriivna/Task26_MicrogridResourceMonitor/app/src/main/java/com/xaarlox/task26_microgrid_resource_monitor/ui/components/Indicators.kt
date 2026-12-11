package com.xaarlox.task26_microgrid_resource_monitor.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xaarlox.task26_microgrid_resource_monitor.domain.Level
import com.xaarlox.task26_microgrid_resource_monitor.ui.theme.AlarmRed
import com.xaarlox.task26_microgrid_resource_monitor.ui.theme.AlarmRedDark
import com.xaarlox.task26_microgrid_resource_monitor.ui.theme.GoldenYellow
import com.xaarlox.task26_microgrid_resource_monitor.ui.theme.GoldenYellowDark
import com.xaarlox.task26_microgrid_resource_monitor.ui.theme.StatusOk
import com.xaarlox.task26_microgrid_resource_monitor.ui.theme.StatusOkDark

/** Level → color, adapted to the current (light/dark) theme */
@Composable
fun Level.color(): Color {
    // The theme may be forced light/dark by the user, so the actual background decides, not the system flag
    val dark = MaterialTheme.colorScheme.background.luminanceIsDark()
    return when (this) {
        Level.OK -> if (dark) StatusOkDark else StatusOk
        Level.WARNING -> if (dark) GoldenYellowDark else GoldenYellow
        Level.CRITICAL -> if (dark) AlarmRedDark else AlarmRed
        Level.UNKNOWN -> MaterialTheme.colorScheme.outline
    }
}

/** The theme can be dark even when the system is light (user choice), so the background decides */
private fun Color.luminanceIsDark(): Boolean =
    (0.299f * red + 0.587f * green + 0.114f * blue) < 0.5f

/** Animated color of a level: the change between OK/WARNING/CRITICAL is a smooth blend */
@Composable
fun animatedLevelColor(level: Level, animate: Boolean): Color {
    val target = level.color()
    val color by animateColorAsState(
        target,
        if (animate) tween(600) else tween(0),
        label = "levelColor"
    )
    return color
}

/** Arc gauge 0..100 with a spring animation of the sweep */
@Composable
fun ArcGauge(percent: Float?, color: Color, label: String, animate: Boolean, size: Dp = 110.dp) {
    val target = (percent ?: 0f).coerceIn(0f, 100f)
    val sweep by animateFloatAsState(
        target,
        if (animate) spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ) else tween(0),
        label = "gauge"
    )
    val track = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = 10.dp.toPx()
            val arc = Size(this.size.width - stroke, this.size.height - stroke)
            val tl = Offset(stroke / 2, stroke / 2)
            drawArc(
                track,
                135f,
                270f,
                false,
                tl,
                arc,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color,
                135f,
                270f * sweep / 100f,
                false,
                tl,
                arc,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (percent == null) "—" else "${"%.0f".format(sweep)}%",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/**
 * Sparkline with a gradient fill. When a new sample arrives, the chart shifts and the last
 * point pulses, so the user sees that data is live
 */
@Composable
fun Sparkline(
    values: List<Float>,
    color: Color,
    modifier: Modifier = Modifier,
    maxValue: Float? = null,
    secondary: List<Float>? = null,
    secondaryColor: Color = MaterialTheme.colorScheme.tertiary,
    animate: Boolean = true
) {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val radius by pulse.animateFloat(
        initialValue = 3f, targetValue = if (animate) 7f else 3f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulseRadius"
    )
    val top =
        maxValue ?: ((values + secondary.orEmpty()).maxOrNull()?.takeIf { it > 0f } ?: 1f) * 1.15f
    val animatedTop by animateFloatAsState(top, tween(if (animate) 500 else 0), label = "scale")
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)

    Canvas(modifier
        .fillMaxWidth()
        .height(72.dp)) {
        listOf(0.25f, 0.5f, 0.75f).forEach { f ->
            drawLine(grid, Offset(0f, size.height * f), Offset(size.width, size.height * f))
        }
        fun line(data: List<Float>, c: Color, fill: Boolean) {
            if (data.size < 2) return
            val step =
                size.width / (com.xaarlox.task26_microgrid_resource_monitor.ui.MonitorViewModel.HISTORY - 1)
            val start = size.width - (data.size - 1) * step
            val path = Path()
            data.forEachIndexed { i, v ->
                val x = start + i * step
                val y = size.height - (v / animatedTop).coerceIn(0f, 1f) * size.height
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            if (fill) {
                val area = Path().apply {
                    addPath(path)
                    lineTo(size.width, size.height)
                    lineTo(start, size.height)
                    close()
                }
                drawPath(
                    area,
                    Brush.verticalGradient(listOf(c.copy(alpha = 0.35f), Color.Transparent))
                )
            }
            drawPath(path, c, style = Stroke(2.5f, cap = StrokeCap.Round))
            val last = data.last()
            drawCircle(
                c,
                radius,
                Offset(
                    size.width,
                    size.height - (last / animatedTop).coerceIn(0f, 1f) * size.height
                )
            )
        }
        line(values, color, fill = true)
        secondary?.let { line(it, secondaryColor, fill = false) }
    }
}

/** Horizontal stacked bar (e.g. used / free memory) with animated segment widths */
@Composable
fun SegmentBar(
    segments: List<Pair<Float, Color>>,
    animate: Boolean,
    modifier: Modifier = Modifier
) {
    val total = segments.sumOf { it.first.toDouble() }.toFloat().takeIf { it > 0f } ?: 1f
    val fractions = segments.map { (value, _) ->
        animateFloatAsState(
            value / total,
            if (animate) tween(500) else tween(0),
            label = "segment"
        ).value
    }
    val track = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
    Canvas(modifier
        .fillMaxWidth()
        .height(14.dp)) {
        drawRoundRect(track, cornerRadius = CornerRadius(size.height / 2))
        var x = 0f
        segments.forEachIndexed { i, (_, color) ->
            val w = size.width * fractions[i]
            drawRoundRect(color, Offset(x, 0f), Size(w, size.height), CornerRadius(size.height / 2))
            x += w
        }
    }
}

/** Battery glyph: animated fill, charging "flash" pulses while charging */
@Composable
fun BatteryGlyph(
    level: Int?,
    charging: Boolean,
    color: Color,
    animate: Boolean,
    modifier: Modifier = Modifier
) {
    val fill by animateFloatAsState(
        (level ?: 0) / 100f,
        if (animate) tween(700) else tween(0),
        label = "batteryFill"
    )
    val pulse = rememberInfiniteTransition(label = "charging")
    val alpha by pulse.animateFloat(
        initialValue = 0.35f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "chargingAlpha"
    )
    val outline = MaterialTheme.colorScheme.onSurface
    Canvas(modifier.size(width = 56.dp, height = 96.dp)) {
        val capH = 8.dp.toPx()
        val stroke = 3.dp.toPx()
        drawRoundRect(
            outline,
            Offset(size.width * 0.3f, 0f),
            Size(size.width * 0.4f, capH),
            CornerRadius(3f)
        )
        val bodyTop = capH
        val bodyH = size.height - capH
        drawRoundRect(
            outline,
            Offset(0f, bodyTop),
            Size(size.width, bodyH),
            CornerRadius(10f),
            style = Stroke(stroke)
        )
        val inner = bodyH - 2 * stroke - 4f
        val h = inner * fill
        drawRoundRect(
            color.copy(alpha = if (charging && animate) alpha else 1f),
            Offset(stroke + 2f, bodyTop + stroke + 2f + (inner - h)),
            Size(size.width - 2 * stroke - 4f, h),
            CornerRadius(6f)
        )
    }
}

/** Per-core frequency bars */
@Composable
fun CoreBars(frequencies: List<Int?>, maxMhz: Int?, color: Color, animate: Boolean) {
    val max = (maxMhz ?: frequencies.filterNotNull().maxOrNull() ?: 1).toFloat()
    val animated = frequencies.map { f ->
        animateFloatAsState(
            (f ?: 0) / max,
            if (animate) tween(400) else tween(0),
            label = "core"
        ).value
    }
    val track = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
    Canvas(Modifier
        .fillMaxWidth()
        .height(40.dp)) {
        if (animated.isEmpty()) return@Canvas
        val gap = 4.dp.toPx()
        val w = (size.width - gap * (animated.size - 1)) / animated.size
        animated.forEachIndexed { i, v ->
            val x = i * (w + gap)
            drawRoundRect(track, Offset(x, 0f), Size(w, size.height), CornerRadius(4f))
            val h = size.height * v.coerceIn(0f, 1f)
            drawRoundRect(color, Offset(x, size.height - h), Size(w, h), CornerRadius(4f))
        }
    }
}