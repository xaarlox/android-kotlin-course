package com.xaarlox.task17_microgrid_sensors.domain

/**
 * Accumulated statistics of one channel since monitoring was turned on.
 * Immutable: every new reading produces a new object, so StateFlow sees the change
 */
data class ChannelStats(
    val current: Float? = null,
    /** The latest values for the mini chart (already smoothed) */
    val history: List<Float> = emptyList(),
    val min: Float? = null,
    val max: Float? = null,
    val sum: Double = 0.0,
    val count: Int = 0,
    /** How many events failed validation */
    val rejected: Int = 0,
    val lastUpdateMs: Long = 0L
) {
    val average: Float? get() = if (count == 0) null else (sum / count).toFloat()

    fun accept(value: Float, timestampMs: Long, historySize: Int = HISTORY_SIZE): ChannelStats =
        copy(
            current = value,
            history = (history + value).takeLast(historySize),
            min = min?.coerceAtMost(value) ?: value,
            max = max?.coerceAtLeast(value) ?: value,
            sum = sum + value,
            count = count + 1,
            lastUpdateMs = timestampMs
        )

    fun reject(): ChannelStats = copy(rejected = rejected + 1)

    companion object {
        const val HISTORY_SIZE = 60
    }
}

/** Where the current value is relative to the alarm threshold */
enum class ValueZone(val title: String) {
    NORMAL("Норма"),
    NEAR("Біля порогу"),
    ALERT("Понад поріг"),
    NO_DATA("Немає даних")
}

/**
 * How "loaded" the channel is relative to its threshold: 1.0 = exactly at the threshold, > 1 — the alarm zone.
 * For BELOW channels the ratio is inverted, so the larger number always means "more dangerous"
 */
fun thresholdRatio(value: Float?, threshold: Float, direction: ThresholdDirection): Float? {
    if (value == null) return null
    return when (direction) {
        ThresholdDirection.ABOVE -> if (threshold <= 0f) Float.MAX_VALUE else value / threshold
        ThresholdDirection.BELOW -> if (value <= 0f) Float.MAX_VALUE else threshold / value
    }
}

/** "Near the threshold" = within the last 15 % before it */
fun zoneOf(value: Float?, threshold: Float, direction: ThresholdDirection): ValueZone {
    val ratio = thresholdRatio(value, threshold, direction) ?: return ValueZone.NO_DATA
    return when {
        isAlarm(value!!, threshold, direction) -> ValueZone.ALERT
        ratio >= NEAR_RATIO -> ValueZone.NEAR
        else -> ValueZone.NORMAL
    }
}

fun isAlarm(value: Float, threshold: Float, direction: ThresholdDirection): Boolean =
    when (direction) {
        ThresholdDirection.ABOVE -> value > threshold
        ThresholdDirection.BELOW -> value < threshold
    }

private const val NEAR_RATIO = 0.85f