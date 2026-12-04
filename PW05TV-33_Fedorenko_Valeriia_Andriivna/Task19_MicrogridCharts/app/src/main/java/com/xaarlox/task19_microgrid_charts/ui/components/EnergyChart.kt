package com.xaarlox.task19_microgrid_charts.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.xaarlox.task19_microgrid_charts.domain.ChartPoint
import com.xaarlox.task19_microgrid_charts.domain.ChartViewport
import com.xaarlox.task19_microgrid_charts.domain.SeriesStats
import com.xaarlox.task19_microgrid_charts.domain.niceTicks
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Colors and visibility of the chart layers */
data class ChartStyle(
    val showLine: Boolean,
    val showBars: Boolean,
    val showAverage: Boolean,
    val showPeak: Boolean,
    val seriesColor: Color,
    val peakColor: Color
)

/**
 * Energy chart on Canvas: line and/or bars for ONE data set.
 *
 * Gestures:
 *  - pinch — zoom (around the fingers), one-finger drag — pan along the time axis;
 *  - tap — tooltip with the value of the nearest point.
 * The chart itself keeps no state: the viewport and the selected point come from the ViewModel,
 * so two charts with the same viewport move synchronously.
 *
 * @param animationKey when it changes (another metric / interval) the values "grow" from zero
 */
@Composable
fun EnergyChart(
    points: List<ChartPoint>,
    stats: SeriesStats?,
    viewport: ChartViewport,
    selectedIndex: Int?,
    style: ChartStyle,
    animationKey: Any,
    onTransform: (anchor: Float, pan: Float, zoom: Float) -> Unit,
    onTap: (xFraction: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer(cacheSize = 64)
    val axisStyle =
        MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val tooltipStyle =
        MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.inverseOnSurface)
    val tooltipBackground = MaterialTheme.colorScheme.inverseSurface
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
    val axisColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)

    // Appearance animation: 0 → 1 multiplies the values
    val progress = remember { Animatable(0f) }
    LaunchedEffect(animationKey) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 700, easing = FastOutSlowInEasing))
    }

    // pointerInput(Unit) is created once, so it must read the latest lambdas
    val currentOnTransform by rememberUpdatedState(onTransform)
    val currentOnTap by rememberUpdatedState(onTap)

    Canvas(
        modifier
            .pointerInput(Unit) {
                val axis = AXIS_WIDTH.toPx()
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val width = (size.width - axis).coerceAtLeast(1f)
                    currentOnTransform(
                        ((centroid.x - axis) / width).coerceIn(0f, 1f),
                        pan.x / width,
                        zoom
                    )
                }
            }
            .pointerInput(Unit) {
                val axis = AXIS_WIDTH.toPx()
                detectTapGestures { offset ->
                    val width = (size.width - axis).coerceAtLeast(1f)
                    currentOnTap((offset.x - axis) / width)
                }
            }
    ) {
        if (points.isEmpty()) return@Canvas
        val frame = ChartFrame(
            left = AXIS_WIDTH.toPx(),
            top = 8.dp.toPx(),
            right = size.width,
            bottom = size.height - X_LABELS_HEIGHT.toPx(),
            count = points.size,
            viewport = viewport,
            ticks = niceTicks(points.minOf { it.value }, points.maxOf { it.value })
        )
        val p = progress.value

        drawYAxis(frame, textMeasurer, axisStyle, gridColor, axisColor)

        // Everything that moves with zoom/pan is clipped by the plot area
        clipRect(frame.left, 0f, frame.right, size.height) {
            val visible = viewport.visibleRange(points.size)
            if (style.showBars) drawBars(frame, points, visible, stats, selectedIndex, style, p)
            if (style.showLine) drawSeriesLine(frame, points, visible, style, p)
            if (style.showAverage && stats != null) {
                val y = frame.y(stats.average * p)
                drawLine(
                    color = style.peakColor.copy(alpha = 0.7f),
                    start = Offset(frame.left, y),
                    end = Offset(frame.right, y),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                )
            }
            if (style.showPeak && stats != null && style.showLine) {
                val i = stats.peakIndex
                drawCircle(
                    style.peakColor,
                    radius = 5.dp.toPx(),
                    center = Offset(frame.x(i), frame.y(points[i].value * p))
                )
            }
            if (selectedIndex != null && selectedIndex in points.indices) {
                val x = frame.x(selectedIndex)
                drawLine(
                    axisColor,
                    Offset(x, frame.top),
                    Offset(x, frame.bottom),
                    strokeWidth = 1.dp.toPx()
                )
                if (style.showLine) {
                    drawCircle(
                        Color.White,
                        radius = 6.dp.toPx(),
                        center = Offset(x, frame.y(points[selectedIndex].value * p))
                    )
                    drawCircle(
                        style.seriesColor,
                        radius = 4.dp.toPx(),
                        center = Offset(x, frame.y(points[selectedIndex].value * p))
                    )
                }
            }
            drawXLabels(frame, points, visible, textMeasurer, axisStyle)
        }

        if (selectedIndex != null && selectedIndex in points.indices) {
            drawTooltip(
                frame,
                points[selectedIndex],
                selectedIndex,
                stats,
                textMeasurer,
                tooltipStyle,
                tooltipBackground
            )
        }
    }
}

private val AXIS_WIDTH = 44.dp
private val X_LABELS_HEIGHT = 22.dp

/** Geometry of the plot area: value → pixel conversion along both axes */
private class ChartFrame(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val count: Int,
    val viewport: ChartViewport,
    val ticks: List<Double>
) {
    val width = right - left
    val height = bottom - top
    private val yMin = ticks.first()
    private val yMax = ticks.last()

    /** Distance between the centers of neighbouring points at the current zoom */
    val spacing = width * viewport.zoom / count

    fun x(index: Int): Float =
        left + ((index + 0.5f) / count - viewport.offset) * viewport.zoom * width

    fun y(value: Double): Float = top + height * (1f - ((value - yMin) / (yMax - yMin)).toFloat())

    val zeroY: Float get() = y(0.0)
}

private fun DrawScope.drawYAxis(
    frame: ChartFrame,
    measurer: TextMeasurer,
    style: TextStyle,
    gridColor: Color,
    axisColor: Color
) {
    frame.ticks.forEach { tick ->
        val y = frame.y(tick)
        drawLine(
            color = if (tick == 0.0) axisColor else gridColor,
            start = Offset(frame.left, y),
            end = Offset(frame.right, y),
            strokeWidth = 1.dp.toPx()
        )
        val layout = measurer.measure(formatAxis(tick), style)
        drawText(
            layout,
            topLeft = Offset(
                frame.left - layout.size.width - 6.dp.toPx(),
                y - layout.size.height / 2f
            )
        )
    }
}

private fun DrawScope.drawBars(
    frame: ChartFrame,
    points: List<ChartPoint>,
    visible: IntRange,
    stats: SeriesStats?,
    selectedIndex: Int?,
    style: ChartStyle,
    progress: Float
) {
    // In the combined mode the bars are narrower, so the line remains visible
    val barWidth = frame.spacing * if (style.showLine) 0.5f else 0.7f
    for (i in visible) {
        val top = frame.y(points[i].value * progress)
        val color = when {
            i == selectedIndex -> style.seriesColor
            style.showPeak && i == stats?.peakIndex -> style.peakColor.copy(alpha = 0.85f)
            selectedIndex != null -> style.seriesColor.copy(alpha = 0.35f)
            else -> style.seriesColor.copy(alpha = if (style.showLine) 0.45f else 0.8f)
        }
        // Negative values (deficit in the balance) grow down from the zero line
        drawRoundRect(
            color = color,
            topLeft = Offset(frame.x(i) - barWidth / 2f, min(top, frame.zeroY)),
            size = Size(barWidth, abs(frame.zeroY - top)),
            cornerRadius = CornerRadius(min(barWidth / 4f, 4.dp.toPx()))
        )
    }
}

private fun DrawScope.drawSeriesLine(
    frame: ChartFrame,
    points: List<ChartPoint>,
    visible: IntRange,
    style: ChartStyle,
    progress: Float
) {
    // One extra point on each side so that the line goes to the edges of the plot
    val first = max(visible.first - 1, 0)
    val last = min(visible.last + 1, points.lastIndex)
    val line = Path()
    for (i in first..last) {
        val x = frame.x(i)
        val y = frame.y(points[i].value * progress)
        if (i == first) line.moveTo(x, y) else line.lineTo(x, y)
    }
    // Semi-transparent fill under the line
    val area = Path().apply {
        addPath(line)
        lineTo(frame.x(last), frame.zeroY)
        lineTo(frame.x(first), frame.zeroY)
        close()
    }
    drawPath(
        area,
        Brush.verticalGradient(
            colors = listOf(style.seriesColor.copy(alpha = 0.3f), Color.Transparent),
            startY = frame.top,
            endY = frame.bottom
        )
    )
    drawPath(
        line,
        style.seriesColor,
        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // When zoomed in enough — markers on every point
    if (frame.spacing > 14.dp.toPx()) {
        for (i in first..last) {
            drawCircle(
                style.seriesColor,
                radius = 3.dp.toPx(),
                center = Offset(frame.x(i), frame.y(points[i].value * progress))
            )
        }
    }
}

private fun DrawScope.drawXLabels(
    frame: ChartFrame,
    points: List<ChartPoint>,
    visible: IntRange,
    measurer: TextMeasurer,
    style: TextStyle
) {
    val sampleWidth = measurer.measure("00.00", style).size.width
    // Every n-th label, so that the labels do not overlap at any zoom
    val step = max(1, ceil(sampleWidth * 1.6f / frame.spacing).toInt())
    var previous: String? = null
    for (i in visible) {
        if (i % step != 0) continue
        val label = points[i].label
        if (label == previous) continue
        previous = label
        val layout = measurer.measure(label, style)
        drawText(
            layout,
            topLeft = Offset(frame.x(i) - layout.size.width / 2f, frame.bottom + 4.dp.toPx())
        )
    }
}

private fun DrawScope.drawTooltip(
    frame: ChartFrame,
    point: ChartPoint,
    index: Int,
    stats: SeriesStats?,
    measurer: TextMeasurer,
    style: TextStyle,
    background: Color
) {
    val x = frame.x(index)
    if (x < frame.left || x > frame.right) return // the point is scrolled out of view
    val text = buildString {
        append(point.longLabel)
        append('\n')
        append(formatKwh(point.value))
        if (stats != null && stats.average != 0.0) {
            append('\n')
            append("від середнього: ")
            append(formatSignedPercent((point.value - stats.average) / abs(stats.average) * 100))
        }
    }
    val layout = measurer.measure(text, style)
    val padding = 8.dp.toPx()
    val boxWidth = layout.size.width + padding * 2
    val boxHeight = layout.size.height + padding * 2
    val left = (x - boxWidth / 2f).coerceIn(frame.left, max(frame.left, frame.right - boxWidth))
    drawRoundRect(
        color = background,
        topLeft = Offset(left, frame.top),
        size = Size(boxWidth, boxHeight),
        cornerRadius = CornerRadius(8.dp.toPx())
    )
    drawText(layout, topLeft = Offset(left + padding, frame.top + padding))
}