package com.xaarlox.task17_microgrid_sensors.domain

/** One row of the panel: everything the UI needs to know about a channel */
data class ChannelRow(
    val channel: SensorChannel,
    /** Whether the device has such a sensor at all */
    val available: Boolean,
    /** Whether the user has chosen to monitor it */
    val enabled: Boolean,
    val stats: ChannelStats,
    val threshold: Float
) {
    val zone: ValueZone get() = zoneOf(stats.current, threshold, channel.direction)
    val ratio: Float? get() = thresholdRatio(stats.current, threshold, channel.direction)
}

enum class SortMode(val title: String) {
    ALERTS_FIRST("Спочатку тривоги"),
    BY_RATIO("За наближенням до порогу"),
    BY_CATEGORY("За типом сенсора"),
    BY_NAME("За назвою")
}

/**
 * Filtering and sorting of the panel.
 * An empty set in a filter means "no restriction" (all categories / all zones)
 */
data class PanelCriteria(
    val categories: Set<SensorCategory> = emptySet(),
    val zones: Set<ValueZone> = emptySet(),
    val sort: SortMode = SortMode.ALERTS_FIRST
) {
    val isFiltered: Boolean get() = categories.isNotEmpty() || zones.isNotEmpty()
}

/** Zone priority for sorting: the most dangerous first */
private fun ValueZone.priority(): Int = when (this) {
    ValueZone.ALERT -> 0
    ValueZone.NEAR -> 1
    ValueZone.NORMAL -> 2
    ValueZone.NO_DATA -> 3
}

/**
 * Applies the criteria to the rows that are being monitored (enabled && available).
 * A pure function — it is easy to test and it does not depend on Android
 */
fun List<ChannelRow>.applyCriteria(criteria: PanelCriteria): List<ChannelRow> {
    val filtered = filter { row ->
        row.enabled && row.available &&
                (criteria.categories.isEmpty() || row.channel.category in criteria.categories) &&
                (criteria.zones.isEmpty() || row.zone in criteria.zones)
    }
    val comparator: Comparator<ChannelRow> = when (criteria.sort) {
        SortMode.ALERTS_FIRST -> compareBy<ChannelRow> { it.zone.priority() }
            .thenByDescending { it.ratio ?: -1f }

        SortMode.BY_RATIO -> compareByDescending { it.ratio ?: -1f }
        SortMode.BY_CATEGORY -> compareBy<ChannelRow> { it.channel.category.ordinal }
            .thenBy { it.channel.sensorName }

        SortMode.BY_NAME -> compareBy { it.channel.sensorName }
    }
    return filtered.sortedWith(comparator)
}

/** An entry of the threshold log: the value crossed the threshold or returned to normal */
data class ThresholdEvent(
    val id: Long,
    val channel: SensorChannel,
    val value: Float,
    val threshold: Float,
    val raised: Boolean,
    val timestampMs: Long
)