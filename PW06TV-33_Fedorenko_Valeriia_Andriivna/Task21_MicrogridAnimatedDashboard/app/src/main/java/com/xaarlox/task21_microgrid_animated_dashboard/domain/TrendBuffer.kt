package com.xaarlox.task21_microgrid_animated_dashboard.domain

/**
 * Fixed-size history for trend charts. Returns immutable snapshots, so Compose
 * sees a new list instance on each update and recomposes the chart
 */
class TrendBuffer<T>(private val capacity: Int) {
    init {
        require(capacity > 0) { "capacity must be positive" }
    }

    private val items = ArrayDeque<T>(capacity)

    fun add(item: T) {
        if (items.size == capacity) items.removeFirst()
        items.addLast(item)
    }

    fun snapshot(): List<T> = items.toList()

    fun clear() = items.clear()

    val size: Int get() = items.size
}

/** Scale for a vector chart: fixed by the user or automatic (max |component| with 10 % margin) */
fun autoScale(history: List<Vec3>, minimum: Double): Double {
    val peak = history.maxOfOrNull {
        maxOf(
            kotlin.math.abs(it.x),
            kotlin.math.abs(it.y),
            kotlin.math.abs(it.z)
        )
    }
        ?: 0.0
    return maxOf(peak * 1.1, minimum)
}