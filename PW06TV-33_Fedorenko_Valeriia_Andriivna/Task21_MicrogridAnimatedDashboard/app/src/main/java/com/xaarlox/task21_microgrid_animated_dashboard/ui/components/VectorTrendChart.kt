package com.xaarlox.task21_microgrid_animated_dashboard.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaarlox.task21_microgrid_animated_dashboard.domain.Vec3
import com.xaarlox.task21_microgrid_animated_dashboard.ui.fmt

/**
 * Rolling chart of a vector sensor (three components).
 *  - Colors come from the user palette, the vertical scale is automatic or fixed.
 *  - Pinch to zoom changes the scale, double tap returns to automatic mode.
 *  - The scale itself is animated, so switching / zooming rescales the lines smoothly
 */
@Composable
fun VectorTrendChart(
    title: String,
    unit: String,
    history: List<Vec3>,
    current: Vec3?,
    scale: Double,
    colors: Triple<Color, Color, Color>,
    onZoom: (Float) -> Unit,
    onResetScale: () -> Unit,
    modifier: Modifier = Modifier,
    capacity: Int = 120
) {
    val animatedScale by animateFloatAsState(scale.toFloat(), tween(350), label = "chartScale")
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    val onZoomState by rememberUpdatedState(onZoom)
    val onResetState by rememberUpdatedState(onResetScale)

    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text("±${fmt(animatedScale)} $unit", style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(4.dp))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(120.dp)
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ -> onZoomState(zoom) }
                }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { onResetState() })
                }
        ) {
            val mid = size.height / 2f
            val dx = size.width / (capacity - 1).coerceAtLeast(1)
            listOf(-1f, -0.5f, 0f, 0.5f, 1f).forEach { level ->
                val y = mid - level * mid
                drawLine(
                    gridColor, Offset(0f, y), Offset(size.width, y),
                    pathEffect = if (level == 0f) null else PathEffect.dashPathEffect(
                        floatArrayOf(
                            6f,
                            6f
                        )
                    )
                )
            }
            if (history.size < 2) return@Canvas
            val start = capacity - history.size
            listOf<(Vec3) -> Double>(
                { it.x },
                { it.y },
                { it.z }).forEachIndexed { axis, component ->
                val path = Path()
                history.forEachIndexed { i, v ->
                    val value = (component(v) / animatedScale).toFloat().coerceIn(-1f, 1f)
                    val point = Offset((start + i) * dx, mid - value * mid)
                    if (i == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
                }
                val color = when (axis) {
                    0 -> colors.first; 1 -> colors.second; else -> colors.third
                }
                drawPath(path, color, style = Stroke(width = 3f))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Legend("X", current?.x, colors.first)
            Legend("Y", current?.y, colors.second)
            Legend("Z", current?.z, colors.third)
        }
    }
}

@Composable
private fun Legend(axis: String, value: Double?, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier
            .size(10.dp)
            .background(color, CircleShape))
        Spacer(Modifier.width(4.dp))
        Text("$axis: ${value?.let { fmt(it, 2) } ?: "—"}",
            style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.width(12.dp))
    }
}