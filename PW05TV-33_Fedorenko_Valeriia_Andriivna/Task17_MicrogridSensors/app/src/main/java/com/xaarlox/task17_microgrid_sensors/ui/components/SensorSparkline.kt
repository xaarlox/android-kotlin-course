package com.xaarlox.task17_microgrid_sensors.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Mini real-time chart of one channel with the threshold line.
 * The Y scale includes the threshold, so it is always visible how far the value is from it
 */
@Composable
fun SensorSparkline(
    history: List<Float>,
    threshold: Float,
    lineColor: Color,
    thresholdColor: Color,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
    Canvas(modifier) {
        // Background grid: 3 horizontal lines
        repeat(3) { i ->
            val y = size.height * (i + 1) / 4f
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        }
        if (history.isEmpty()) return@Canvas

        var minY = minOf(history.min(), threshold)
        var maxY = maxOf(history.max(), threshold)
        if (maxY - minY < 1e-3f) { // a flat line — add some space around it
            minY -= 1f
            maxY += 1f
        }
        val padding = (maxY - minY) * 0.1f
        minY -= padding
        maxY += padding

        fun yOf(v: Float): Float = size.height - (v - minY) / (maxY - minY) * size.height

        // Dashed threshold line
        val thresholdY = yOf(threshold)
        drawLine(
            color = thresholdColor,
            start = Offset(0f, thresholdY),
            end = Offset(size.width, thresholdY),
            strokeWidth = 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
        )

        // Values: the newest one is at the right edge
        val stepX = if (history.size > 1) size.width / (history.size - 1) else 0f
        val path = Path()
        history.forEachIndexed { index, value ->
            val x = stepX * index
            val y = yOf(value)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, lineColor, style = Stroke(width = 4f))
        drawCircle(
            lineColor,
            radius = 6f,
            center = Offset(stepX * (history.size - 1), yOf(history.last()))
        )
    }
}