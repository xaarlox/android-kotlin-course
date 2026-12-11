package com.xaarlox.task22_microgrid_csv_json.domain

import kotlin.math.abs

data class SourceTotal(val type: SourceType, val energyKwh: Double, val sharePercent: Double)

/** Energy of every source type within one time bucket (hour or day) */
data class EnergyBucket(val start: Long, val energyByType: Map<SourceType, Double>) {
    fun total(types: Collection<SourceType>): Double = types.sumOf { energyByType[it] ?: 0.0 }
}

data class AnalyticsSummary(
    val count: Int = 0,
    val generationKwh: Double = 0.0,
    val consumptionKwh: Double = 0.0,
    val importKwh: Double = 0.0,
    val exportKwh: Double = 0.0,
    val chargeKwh: Double = 0.0,
    val dischargeKwh: Double = 0.0,
    val peakRecord: EnergyRecord? = null,
    val averagePowerKw: Double = 0.0,
    val generationShare: List<SourceTotal> = emptyList(),
    val statusCounts: Map<RecordStatus, Int> = emptyMap(),
    val buckets: List<EnergyBucket> = emptyList(),
    val hourlyBuckets: Boolean = false
) {
    /** Share of consumption covered by local generation, % */
    val selfSufficiencyPercent: Double
        get() = if (consumptionKwh <= 0) 0.0
        else ((consumptionKwh - importKwh) / consumptionKwh * 100).coerceIn(0.0, 100.0)
}

/**
 * Prepares filtered records for charts: totals, shares, status counts and time buckets.
 * Bucket size is chosen automatically: hours for periods up to 2 days, days otherwise
 */
object EnergyAnalytics {

    private val GENERATION = setOf(SourceType.SOLAR, SourceType.WIND)

    fun summarize(records: List<EnergyRecord>, dateTimes: DateTimes): AnalyticsSummary {
        if (records.isEmpty()) return AnalyticsSummary()

        fun sum(type: SourceType, positive: Boolean? = null) = records
            .filter { it.sourceType == type }
            .sumOf { r ->
                when (positive) {
                    null -> abs(r.energyKwh)
                    true -> r.energyKwh.coerceAtLeast(0.0)
                    false -> (-r.energyKwh).coerceAtLeast(0.0)
                }
            }

        val generation = GENERATION.map { it to sum(it) }
        val totalGeneration = generation.sumOf { it.second }
        val share = generation.map { (type, kwh) ->
            SourceTotal(type, kwh, if (totalGeneration > 0) kwh / totalGeneration * 100 else 0.0)
        }

        val first = records.minOf { it.timestamp }
        val last = records.maxOf { it.timestamp }
        val hourly = last - first <= 2 * RecordQuery.DAY_MS
        val buckets = records
            .groupBy { if (hourly) dateTimes.startOfHour(it.timestamp) else dateTimes.startOfDay(it.timestamp) }
            .toSortedMap()
            .map { (start, items) ->
                EnergyBucket(
                    start,
                    items.groupBy { it.sourceType }
                        .mapValues { (_, list) -> list.sumOf { abs(it.energyKwh) } }
                )
            }
            .takeLast(MAX_BUCKETS)

        return AnalyticsSummary(
            count = records.size,
            generationKwh = totalGeneration,
            consumptionKwh = sum(SourceType.LOAD),
            importKwh = sum(SourceType.GRID, positive = true),
            exportKwh = sum(SourceType.GRID, positive = false),
            chargeKwh = sum(SourceType.BATTERY, positive = true),
            dischargeKwh = sum(SourceType.BATTERY, positive = false),
            peakRecord = records.filter { it.sourceType in GENERATION }.maxByOrNull { it.powerKw },
            averagePowerKw = records.filter { it.sourceType in GENERATION }.map { it.powerKw }
                .average()
                .takeIf { !it.isNaN() } ?: 0.0,
            generationShare = share,
            statusCounts = records.groupingBy { it.status }.eachCount(),
            buckets = buckets,
            hourlyBuckets = hourly
        )
    }

    const val MAX_BUCKETS = 31
}