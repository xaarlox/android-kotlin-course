package com.xaarlox.task22_microgrid_csv_json.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xaarlox.task22_microgrid_csv_json.domain.DateTimes
import com.xaarlox.task22_microgrid_csv_json.domain.EnergyBucket
import com.xaarlox.task22_microgrid_csv_json.domain.SourceType
import com.xaarlox.task22_microgrid_csv_json.ui.fmt
import com.xaarlox.task22_microgrid_csv_json.ui.kwh

/**
 * Stacked bar chart: PV + wind generation per bucket, consumption as a line on top.
 * Bars "grow" every time the filtered data changes (Animatable restarted by LaunchedEffect),
 * tap on a bar shows the exact values of that bucket
 */
@Composable
fun EnergyBarChart(
    buckets: List<EnergyBucket>,
    hourly: Boolean,
    dates: DateTimes,
    colors: Map<SourceType, Color>,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(buckets) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    var selected by remember(buckets) { mutableStateOf<Int?>(null) }
    val measurer = rememberTextMeasurer()
    val axisColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val highlight = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    val generation = listOf(SourceType.SOLAR, SourceType.WIND)
    val maxValue = buckets.maxOfOrNull {
        maxOf(it.total(generation), it.energyByType[SourceType.LOAD] ?: 0.0)
    }?.takeIf { it > 0 } ?: 1.0

    Column(modifier.fillMaxWidth()) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(200.dp)
                .pointerInput(buckets) {
                    detectTapGestures { tap ->
                        if (buckets.isEmpty()) return@detectTapGestures
                        val slot = size.width.toFloat() / buckets.size
                        val index = (tap.x / slot).toInt().coerceIn(0, buckets.lastIndex)
                        selected = if (selected == index) null else index
                    }
                }
        ) {
            if (buckets.isEmpty()) return@Canvas
            val chartHeight = size.height - 18.dp.toPx()
            val slot = size.width / buckets.size
            val barWidth = slot * 0.62f
            drawLine(axisColor, Offset(0f, chartHeight), Offset(size.width, chartHeight))

            val loadPath = Path()
            buckets.forEachIndexed { i, bucket ->
                val left = i * slot + (slot - barWidth) / 2
                if (selected == i) drawRect(
                    highlight,
                    Offset(i * slot, 0f),
                    Size(slot, chartHeight)
                )
                var top = chartHeight
                generation.forEach { type ->
                    val value = bucket.energyByType[type] ?: 0.0
                    val h = (value / maxValue * chartHeight * progress.value).toFloat()
                    drawRect(colors.getValue(type), Offset(left, top - h), Size(barWidth, h))
                    top -= h
                }
                val load = bucket.energyByType[SourceType.LOAD] ?: 0.0
                val y = chartHeight - (load / maxValue * chartHeight * progress.value).toFloat()
                val x = i * slot + slot / 2
                if (i == 0) loadPath.moveTo(x, y) else loadPath.lineTo(x, y)

                // Every n-th axis label, so they do not overlap
                val step = (buckets.size / 6).coerceAtLeast(1)
                if (i % step == 0) {
                    val text =
                        if (hourly) dates.hourLabel(bucket.start) else dates.dayLabel(bucket.start)
                    val layout =
                        measurer.measure(text, TextStyle(color = labelColor, fontSize = 9.sp))
                    drawText(
                        layout,
                        topLeft = Offset(x - layout.size.width / 2f, chartHeight + 3.dp.toPx())
                    )
                }
            }
            drawPath(
                loadPath,
                colors.getValue(SourceType.LOAD),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        val index = selected
        if (index != null && index in buckets.indices) {
            val b = buckets[index]
            Text(
                (if (hourly) dates.display(b.start) else dates.dayLabel(b.start)) +
                        ": СЕС ${kwh(b.energyByType[SourceType.SOLAR] ?: 0.0)}, ВЕУ ${kwh(b.energyByType[SourceType.WIND] ?: 0.0)}, " +
                        "споживання ${kwh(b.energyByType[SourceType.LOAD] ?: 0.0)}",
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            Text(
                "Натисніть на стовпчик, щоб побачити значення",
                style = MaterialTheme.typography.labelSmall,
                color = labelColor
            )
        }
        Legend(
            listOf(
                "СЕС" to colors.getValue(SourceType.SOLAR),
                "ВЕУ" to colors.getValue(SourceType.WIND),
                "Споживання (лінія)" to colors.getValue(SourceType.LOAD)
            )
        )
    }
}

/** Donut chart with an animated sweep; the center shows the total */
@Composable
fun DonutChart(
    slices: List<Pair<String, Double>>,
    colors: List<Color>,
    centerLabel: String,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(slices) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
    }
    val total = slices.sumOf { it.second }
    val track = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(130.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(130.dp)) {
                val stroke = 22.dp.toPx()
                val arcSize = Size(size.width - stroke, size.height - stroke)
                val topLeft = Offset(stroke / 2, stroke / 2)
                drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
                if (total > 0) {
                    var start = -90f
                    slices.forEachIndexed { i, (_, value) ->
                        val sweep = (value / total * 360f * progress.value).toFloat()
                        drawArc(
                            colors[i % colors.size],
                            start,
                            sweep,
                            false,
                            topLeft,
                            arcSize,
                            style = Stroke(stroke)
                        )
                        start += sweep
                    }
                }
            }
            Text(centerLabel, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.width(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            slices.forEachIndexed { i, (label, value) ->
                val share = if (total > 0) value / total * 100 else 0.0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier
                        .size(10.dp)
                        .background(colors[i % colors.size], CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Text("$label — ${fmt(share, 0)}%", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/** Horizontal bars for counts (e.g. records by status) */
@Composable
fun CountBars(items: List<Triple<String, Int, Color>>, modifier: Modifier = Modifier) {
    val max = items.maxOfOrNull { it.second }?.takeIf { it > 0 } ?: 1
    val progress = remember { Animatable(0f) }
    LaunchedEffect(items) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(600))
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { (label, count, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.width(120.dp), style = MaterialTheme.typography.bodySmall)
                Canvas(
                    Modifier
                        .weight(1f)
                        .height(14.dp)
                ) {
                    drawRoundRect(
                        color.copy(alpha = 0.15f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(7f)
                    )
                    drawRoundRect(
                        color,
                        size = Size(size.width * count / max * progress.value, size.height),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(7f)
                    )
                }
                Text("  $count", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Legend(items: List<Pair<String, Color>>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items.forEach { (label, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier
                    .size(10.dp)
                    .background(color, CircleShape))
                Spacer(Modifier.width(4.dp))
                Text(label, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}