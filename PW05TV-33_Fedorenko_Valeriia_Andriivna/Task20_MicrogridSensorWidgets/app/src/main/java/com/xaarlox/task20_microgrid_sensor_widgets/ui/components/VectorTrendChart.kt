package com.xaarlox.task20_microgrid_sensor_widgets.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.xaarlox.task20_microgrid_sensor_widgets.domain.Vec3
import com.xaarlox.task20_microgrid_sensor_widgets.domain.WidgetStyle
import kotlin.math.abs

/**
 * Rolling chart of the X/Y/Z components of a vector sensor (the newest value is on the right).
 * The axes differ by the line pattern (solid / dashed / dotted), so the chart is readable
 * even when all three lines have the user-selected color
 */
@Composable
fun VectorTrendChart(
    history: List<Vec3>,
    color: Color,
    unit: String,
    strokeWidthDp: Float,
    style: WidgetStyle,
    showGrid: Boolean,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val patterns = listOf<PathEffect?>(
        null,
        PathEffect.dashPathEffect(floatArrayOf(18f, 10f)),
        PathEffect.dashPathEffect(floatArrayOf(4f, 8f))
    )
    val alphas = listOf(1f, 0.75f, 0.55f)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("X", "Y", "Z").forEachIndexed { i, axis ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .background(color.copy(alpha = alphas[i]), CircleShape)
                    )
                    Text(axis, style = MaterialTheme.typography.labelMedium)
                }
            }
            Text(
                "останні ${history.size} вимірів, $unit",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(120.dp)
        ) {
            if (showGrid) {
                repeat(5) { i ->
                    val y = size.height * i / 4f
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                }
            }
            if (history.size < 2) return@Canvas
            // Symmetric scale around zero by the largest absolute value
            val maxAbs =
                history.maxOf { maxOf(abs(it.x), abs(it.y), abs(it.z)) }.coerceAtLeast(0.5f)
            val stepX = size.width / (history.size - 1)
            fun y(v: Float) = size.height / 2f - v / maxAbs * (size.height / 2f) * 0.9f

            drawLine(
                gridColor.copy(alpha = 0.6f),
                Offset(0f, size.height / 2f),
                Offset(size.width, size.height / 2f)
            )
            val selectors = listOf<(Vec3) -> Float>({ it.x }, { it.y }, { it.z })
            selectors.forEachIndexed { axis, selector ->
                val path = Path()
                history.forEachIndexed { i, v ->
                    val x = stepX * i
                    if (i == 0) path.moveTo(x, y(selector(v))) else path.lineTo(x, y(selector(v)))
                }
                val lineColor = color.copy(alpha = alphas[axis])
                drawPath(
                    path,
                    lineColor,
                    style = Stroke(
                        width = strokeWidthDp.dp.toPx() * if (style == WidgetStyle.MINIMAL) 0.6f else 1f,
                        pathEffect = patterns[axis]
                    )
                )
            }
        }
    }
}