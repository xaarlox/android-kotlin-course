package com.xaarlox.task22_microgrid_csv_json.domain

import java.util.Locale

enum class SortField(val title: String) {
    TIME("Дата"),
    POWER("Потужність"),
    ENERGY("Енергія"),
    SOURCE("Тип джерела"),
    STATUS("Статус")
}

/** Quick period presets; CUSTOM uses the dates picked in the date range dialog */
enum class PeriodPreset(val title: String, val days: Int?) {
    DAY("24 год", 1),
    WEEK("7 днів", 7),
    MONTH("30 днів", 30),
    ALL("Усі", null),
    CUSTOM("Свій період", null)
}

/**
 * Filtering + sorting criteria of the log.
 * @property fromMillis / [toMillis] inclusive bounds; null — unbounded
 */
data class RecordQuery(
    val preset: PeriodPreset = PeriodPreset.ALL,
    val fromMillis: Long? = null,
    val toMillis: Long? = null,
    val types: Set<SourceType> = SourceType.entries.toSet(),
    val statuses: Set<RecordStatus> = RecordStatus.entries.toSet(),
    val search: String = "",
    val sort: SortField = SortField.TIME,
    val descending: Boolean = true
) {
    val isFiltered: Boolean
        get() = fromMillis != null || toMillis != null || types.size != SourceType.entries.size ||
                statuses.size != RecordStatus.entries.size || search.isNotBlank()

    fun matches(r: EnergyRecord): Boolean {
        if (fromMillis != null && r.timestamp < fromMillis) return false
        if (toMillis != null && r.timestamp > toMillis) return false
        if (r.sourceType !in types || r.status !in statuses) return false
        if (search.isNotBlank()) {
            val q = search.trim().lowercase(Locale.ROOT)
            if (q !in r.sourceName.lowercase(Locale.ROOT) && q !in r.note.lowercase(Locale.ROOT)) return false
        }
        return true
    }

    fun apply(records: List<EnergyRecord>): List<EnergyRecord> {
        val comparator: Comparator<EnergyRecord> = when (sort) {
            SortField.TIME -> compareBy { it.timestamp }
            SortField.POWER -> compareBy<EnergyRecord> { it.powerKw }.thenBy { it.timestamp }
            SortField.ENERGY -> compareBy<EnergyRecord> { it.energyKwh }.thenBy { it.timestamp }
            SortField.SOURCE -> compareBy<EnergyRecord> { it.sourceType.ordinal }.thenBy { it.sourceName }
                .thenBy { it.timestamp }

            SortField.STATUS -> compareBy<EnergyRecord> { it.status.ordinal }.thenBy { it.timestamp }
        }
        val filtered = records.filter(::matches)
        return filtered.sortedWith(if (descending) comparator.reversed() else comparator)
    }

    /** Applies a preset relative to [now]: the last N days ending now */
    fun withPreset(preset: PeriodPreset, now: Long): RecordQuery = when (preset) {
        PeriodPreset.ALL -> copy(preset = preset, fromMillis = null, toMillis = null)
        PeriodPreset.CUSTOM -> copy(preset = preset)
        else -> copy(preset = preset, fromMillis = now - preset.days!! * DAY_MS, toMillis = now)
    }

    companion object {
        const val DAY_MS = 24L * 60 * 60 * 1000
    }
}