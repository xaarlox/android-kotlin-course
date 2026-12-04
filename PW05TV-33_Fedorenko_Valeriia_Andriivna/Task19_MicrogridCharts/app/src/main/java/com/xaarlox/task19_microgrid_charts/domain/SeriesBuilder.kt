package com.xaarlox.task19_microgrid_charts.domain

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val HourFormat = DateTimeFormatter.ofPattern("HH:00")
private val DayFormat = DateTimeFormatter.ofPattern("dd.MM")
private val DayHourFormat = DateTimeFormatter.ofPattern("dd.MM HH:00")

/**
 * Prepares data for visualization: takes the records of the chosen interval, groups them into buckets
 * (hour / 4 hours / calendar day), sums the chosen metric and calculates the additional indicators.
 * The function is pure — it is called on every data change, and the charts are redrawn from its result
 */
fun buildSeries(
    records: List<HourlyRecord>,
    metric: EnergyMetric,
    interval: TimeInterval
): EnergySeries {
    if (records.isEmpty()) return EnergySeries(metric, interval, emptyList(), null, emptyList())

    val end = records.last().start.plusHours(1)
    val from = end.minusHours(interval.hours.toLong())
    val current = records.filter { !it.start.isBefore(from) }
    val previous =
        records.filter { it.start.isBefore(from) && !it.start.isBefore(from.minusHours(interval.hours.toLong())) }

    // Grouping keeps the chronological order (groupBy uses LinkedHashMap)
    val points = current.groupBy { bucketStart(it.start, interval) }.map { (start, bucket) ->
        ChartPoint(
            start = start,
            label = shortLabel(start, interval),
            longLabel = longLabel(start, interval),
            value = bucket.sumOf { metric.valueOf(it) }
        )
    }

    val total = points.sumOf { it.value }
    val previousTotal = previous.sumOf { metric.valueOf(it) }
    // The previous period is compared only if it is complete
    val hasFullPrevious = previous.size >= interval.hours
    val consumption = current.sumOf { it.totalConsumption }
    val generation = current.sumOf { it.totalGeneration }

    val stats = SeriesStats(
        total = total,
        average = total / points.size,
        peakIndex = points.indices.maxBy { points[it].value },
        minIndex = points.indices.minBy { points[it].value },
        changePercent = if (hasFullPrevious && previousTotal != 0.0) {
            (total - previousTotal) / kotlin.math.abs(previousTotal) * 100.0
        } else null,
        selfSufficiencyPercent = if (consumption > 0) (generation / consumption * 100.0).coerceAtMost(
            100.0
        ) else null
    )

    val zoneTotals =
        EnergyZone.entries.associateWith { zone -> current.sumOf { it.consumption[zone] ?: 0.0 } }
    val zoneSum = zoneTotals.values.sum()
    val zones = zoneTotals.map { (zone, kwh) ->
        ZoneShare(
            zone,
            kwh,
            if (zoneSum > 0) kwh / zoneSum else 0.0
        )
    }
        .sortedByDescending { it.kwh }

    return EnergySeries(metric, interval, points, stats, zones)
}

/** The beginning of the bucket the hour belongs to */
fun bucketStart(time: LocalDateTime, interval: TimeInterval): LocalDateTime {
    val hourStart = time.withMinute(0).withSecond(0).withNano(0)
    return when (interval) {
        TimeInterval.DAY -> hourStart
        TimeInterval.WEEK -> hourStart.withHour(hourStart.hour / interval.bucketHours * interval.bucketHours)
        TimeInterval.MONTH -> hourStart.withHour(0)
    }
}

private fun shortLabel(start: LocalDateTime, interval: TimeInterval): String = when (interval) {
    TimeInterval.DAY -> start.format(HourFormat)
    TimeInterval.WEEK -> start.format(DayFormat)
    TimeInterval.MONTH -> start.format(DayFormat)
}

private fun longLabel(start: LocalDateTime, interval: TimeInterval): String = when (interval) {
    TimeInterval.DAY -> "${start.format(DayHourFormat)}–${start.plusHours(1).format(HourFormat)}"
    TimeInterval.WEEK -> "${start.format(DayHourFormat)}–${start.plusHours(4).format(HourFormat)}"
    TimeInterval.MONTH -> start.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
}