package com.xaarlox.task19_microgrid_charts.domain

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/**
 * The visible part of the chart along X. It is shared by the line and the bar chart,
 * so zooming one of them zooms the other one as well.
 *
 * @param zoom 1 = the whole period fits the width, 4 = a quarter of the period is visible
 * @param offset the share of the content hidden to the left of the viewport (0 … 1 − 1/zoom)
 */
data class ChartViewport(val zoom: Float = 1f, val offset: Float = 0f) {

    /**
     * Pinch-zoom around the fingers: the point under [anchor] (0..1 of the plot width) stays in place.
     * [maxZoom] limits the zoom so that at least a few points stay visible
     */
    fun zoomedBy(factor: Float, anchor: Float, maxZoom: Float): ChartViewport {
        val newZoom = (zoom * factor).coerceIn(1f, max(1f, maxZoom))
        val contentAnchor = offset + anchor / zoom
        return ChartViewport(newZoom, contentAnchor - anchor / newZoom).clamped()
    }

    /** Pan by [delta] (a share of the plot width); moving the finger right shows earlier data */
    fun pannedBy(delta: Float): ChartViewport = copy(offset = offset - delta / zoom).clamped()

    fun clamped(): ChartViewport = copy(offset = offset.coerceIn(0f, max(0f, 1f - 1f / zoom)))

    /** Index of the point under [xFraction] (0..1 of the plot width) */
    fun indexAt(xFraction: Float, count: Int): Int {
        if (count == 0) return -1
        return floor((offset + xFraction.coerceIn(0f, 1f) / zoom) * count).toInt()
            .coerceIn(0, count - 1)
    }

    /** The points that are at least partially visible */
    fun visibleRange(count: Int): IntRange {
        if (count == 0) return IntRange.EMPTY
        val first = floor(offset * count).toInt().coerceIn(0, count - 1)
        val last = (ceil((offset + 1f / zoom) * count).toInt() - 1).coerceIn(first, count - 1)
        return first..last
    }

    companion object {
        /** At maximum zoom at least this many points are visible */
        const val MIN_VISIBLE_POINTS = 6

        fun maxZoomFor(count: Int): Float = max(1f, count / MIN_VISIBLE_POINTS.toFloat())
    }
}

/**
 * "Nice" Y-axis ticks (1, 2, 2.5, 5 × 10ⁿ) that cover [min]..[max]; zero is always included.
 * Classic algorithm from "Nice numbers for graph labels" (Heckbert)
 */
fun niceTicks(min: Double, max: Double, targetCount: Int = 4): List<Double> {
    val lo = kotlin.math.min(min, 0.0)
    val hi = kotlin.math.max(max, 0.0)
    if (hi - lo < 1e-9) return listOf(0.0, 1.0)
    val rawStep = (hi - lo) / targetCount
    val magnitude = 10.0.pow(floor(log10(rawStep)))
    val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).map { it * magnitude }.first { it >= rawStep }
    val start = floor(lo / step) * step
    val end = ceil(hi / step) * step
    val ticks = mutableListOf<Double>()
    var v = start
    while (v <= end + step / 2) {
        ticks += if (abs(v) < step / 1e6) 0.0 else v
        v += step
    }
    return ticks
}