package com.xaarlox.task20_microgrid_sensor_widgets.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xaarlox.task20_microgrid_sensor_widgets.domain.WidgetStyle
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val START_ANGLE = 150f
private const val SWEEP = 240f

/**
 * Reusable arc gauge: an animated scale with an optional target mark.
 * Used for the panel tilt (target 35°), the orientation index and the gyroscope intensity —
 * one component, different parameters
 */
@Composable
fun ArcGauge(
    value: Float?,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    target: Float? = null,
    size: Dp = 150.dp,
    strokeWidth: Dp = 10.dp,
    style: WidgetStyle = WidgetStyle.OUTLINE
) {
    val fraction =
        value?.let { ((it - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f) }
            ?: 0f
    // Smooth filling of the arc when the value changes
    val animated by animateFloatAsState(
        fraction,
        spring(stiffness = Spring.StiffnessLow),
        label = "gauge"
    )
    val track = MaterialTheme.colorScheme.surfaceVariant
    val markColor = MaterialTheme.colorScheme.onSurface

    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f + 2.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            val cap = if (style == WidgetStyle.MINIMAL) StrokeCap.Butt else StrokeCap.Round

            drawArc(
                track,
                START_ANGLE,
                SWEEP,
                false,
                topLeft,
                arcSize,
                style = Stroke(stroke, cap = cap)
            )
            if (style == WidgetStyle.FILLED) {
                // Filled style: a translucent sector under the arc
                drawArc(
                    color.copy(alpha = 0.15f),
                    START_ANGLE,
                    SWEEP * animated,
                    true,
                    topLeft,
                    arcSize
                )
            }
            drawArc(
                color,
                START_ANGLE,
                SWEEP * animated,
                false,
                topLeft,
                arcSize,
                style = Stroke(stroke, cap = cap)
            )

            if (target != null) {
                val t =
                    ((target - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
                val angle = Math.toRadians((START_ANGLE + SWEEP * t).toDouble())
                val r = arcSize.width / 2f
                val c = center
                val inner = Offset(
                    c.x + (r - stroke) * cos(angle).toFloat(),
                    c.y + (r - stroke) * sin(angle).toFloat()
                )
                val outer = Offset(
                    c.x + (r + stroke) * cos(angle).toFloat(),
                    c.y + (r + stroke) * sin(angle).toFloat()
                )
                drawLine(markColor, inner, outer, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                valueText,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Bubble level: the bubble floats to the higher side, like in a real spirit level.
 * Turns green when the base (e.g. the foundation of the WT) is level within [tolerance] m/s²
 */
@Composable
fun BubbleLevel(
    ax: Float?,
    ay: Float?,
    color: Color,
    levelColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 150.dp,
    sensitivity: Float = 1f,
    tolerance: Float = 0.35f
) {
    val gravity = 9.80665f
    // Bubble position as a share of the radius: X follows ax, screen Y is opposite to the device Y
    val bubbleX by animateFloatAsState(
        ((ax ?: 0f) / gravity * sensitivity * 2f).coerceIn(-1f, 1f),
        label = "bx"
    )
    val bubbleY by animateFloatAsState(
        (-(ay ?: 0f) / gravity * sensitivity * 2f).coerceIn(-1f, 1f),
        label = "by"
    )
    val isLevel = ax != null && ay != null && hypot(ax, ay) < tolerance
    val bubbleColor by animateColorAsState(
        if (isLevel) levelColor else color,
        label = "bubbleColor"
    )
    val ring = MaterialTheme.colorScheme.outline

    Canvas(modifier.size(size)) {
        val radius = this.size.minDimension / 2f - 4.dp.toPx()
        val bubble = radius * 0.22f
        drawCircle(ring.copy(alpha = 0.1f), radius)
        drawCircle(ring, radius, style = Stroke(2.dp.toPx()))
        drawCircle(
            ring.copy(alpha = 0.6f),
            bubble * 1.4f,
            style = Stroke(1.5.dp.toPx())
        ) // the "level" zone
        drawLine(
            ring.copy(alpha = 0.3f),
            Offset(center.x - radius, center.y),
            Offset(center.x + radius, center.y)
        )
        drawLine(
            ring.copy(alpha = 0.3f),
            Offset(center.x, center.y - radius),
            Offset(center.x, center.y + radius)
        )

        // Keep the bubble inside the ring
        var offset = Offset(bubbleX, bubbleY) * (radius - bubble)
        val length = hypot(offset.x, offset.y)
        if (length > radius - bubble) offset *= (radius - bubble) / length
        drawCircle(bubbleColor.copy(alpha = 0.85f), bubble, center + offset)
        drawCircle(
            Color.White.copy(alpha = 0.6f),
            bubble * 0.3f,
            center + offset + Offset(-bubble * 0.3f, -bubble * 0.3f)
        )
    }
}