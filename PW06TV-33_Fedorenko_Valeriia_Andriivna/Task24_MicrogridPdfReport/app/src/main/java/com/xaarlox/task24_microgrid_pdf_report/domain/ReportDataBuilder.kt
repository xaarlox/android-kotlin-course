package com.xaarlox.task24_microgrid_pdf_report.domain

import java.time.Instant
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Builds the content of the report: an hourly simulation of the selected object for the period
 * (deterministic for the same request, so regenerating gives the same report), aggregation by days,
 * power quality statistics, event detection and rule-based recommendations
 */
class ReportDataBuilder(private val zone: ZoneId = ZoneId.systemDefault()) {

    fun build(request: ReportRequest, now: Long): ReportContent {
        val endDay = Instant.ofEpochMilli(if (request.endDayEpoch > 0) request.endDayEpoch else now)
            .atZone(zone).toLocalDate()
        val start = endDay.minusDays((request.days - 1).toLong()).atStartOfDay(zone).toInstant()
            .toEpochMilli()
        val end = endDay.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

        val hours = simulate(
            request.reportObject,
            start,
            end,
            seed = request.reportObject.ordinal * 1000L + start / HOUR
        )
        val days = hours.groupBy { Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate() }
            .toSortedMap()
            .map { (date, list) ->
                aggregate(
                    date.atStartOfDay(zone).toInstant().toEpochMilli(),
                    list
                )
            }
        val totals = aggregate(start, hours)

        val generation = totals.pvKwh + totals.windKwh
        val selfSufficiency =
            if (totals.loadKwh > 0) ((totals.loadKwh - totals.importKwh) / totals.loadKwh * 100).coerceIn(
                0.0,
                100.0
            ) else 0.0
        val selfConsumption =
            if (generation > 0) ((generation - totals.exportKwh) / generation * 100).coerceIn(
                0.0,
                100.0
            ) else 0.0
        val quality = quality(hours)
        val events = detectEvents(hours)

        return ReportContent(
            request = request,
            generatedAt = now,
            periodStart = start,
            periodEnd = end,
            hours = hours,
            days = days,
            events = events,
            quality = quality,
            totals = totals,
            selfSufficiencyPercent = selfSufficiency,
            selfConsumptionPercent = selfConsumption,
            co2AvoidedKg = generation * CO2_KG_PER_KWH,
            peakLoadKw = hours.maxOfOrNull { it.loadKw } ?: 0.0,
            peakGenerationKw = hours.maxOfOrNull { it.pvKw + it.windKw } ?: 0.0,
            recommendations = recommendations(
                request.reportObject,
                selfSufficiency,
                totals,
                quality,
                events
            )
        )
    }

    private fun simulate(obj: ReportObject, start: Long, end: Long, seed: Long): List<HourPoint> {
        val random = Random(seed)
        var soc = 60.0
        var clouds = 0.8
        var wind = 6.0
        val result = ArrayList<HourPoint>()
        var t = start
        while (t < end) {
            val dt = Instant.ofEpochMilli(t).atZone(zone)
            val hour = dt.hour + 0.5
            val day = dt.dayOfYear
            clouds = (clouds + 0.25 * (0.75 - clouds) + (random.nextDouble() - 0.5) * 0.3).coerceIn(
                0.15,
                1.0
            )
            wind = (wind + 0.3 * (6.5 - wind) + (random.nextDouble() - 0.5) * 4).coerceIn(0.0, 22.0)

            val dayLength = 12 + 4 * sin(2 * PI * (day - 80) / 365.0)
            val sunrise = 12 - dayLength / 2
            val solar =
                if (hour in sunrise..(sunrise + dayLength)) sin(PI * (hour - sunrise) / dayLength) else 0.0
            val pv = obj.pvKw * solar * clouds * 0.85
            val windKw = when {
                wind < 3 || wind > 25 -> 0.0
                wind >= 12 -> obj.windKw
                else -> obj.windKw * (wind * wind * wind - 27) / (1728 - 27)
            }
            val load = obj.baseLoadKw * (0.55 + 0.3 * exp(-(hour - 8) * (hour - 8) / 3) +
                    0.5 * exp(-(hour - 19) * (hour - 19) / 5) + (if (hour in 9.0..17.0) 0.25 else 0.0)) *
                    (0.95 + random.nextDouble() * 0.1)

            // Self-consumption dispatch with a 1-hour step
            val net = pv + windKw - load
            val capacity = obj.batteryKwh
            val battery = if (capacity <= 0) 0.0 else if (net > 0) {
                min(net, min(capacity * 0.4, (95 - soc) / 100 * capacity))
            } else {
                -min(-net, min(capacity * 0.4, (soc - 10) / 100 * capacity))
            }
            soc = if (capacity > 0) (soc + battery / capacity * 100).coerceIn(0.0, 100.0) else 0.0
            val grid = load + battery - pv - windKw // > 0 import, < 0 export
            val voltage =
                230 - 0.12 * grid + (random.nextDouble() - 0.5) * 6 + if (random.nextDouble() < 0.01) -30.0 else 0.0
            val frequency =
                50 + (random.nextDouble() - 0.5) * 0.08 + if (random.nextDouble() < 0.008) 0.35 else 0.0

            result += HourPoint(t, pv, windKw, load, battery, grid, soc, voltage, frequency)
            t += HOUR
        }
        return result
    }

    private fun aggregate(dayStart: Long, list: List<HourPoint>) = DayRow(
        dayStart = dayStart,
        pvKwh = list.sumOf { it.pvKw },
        windKwh = list.sumOf { it.windKw },
        loadKwh = list.sumOf { it.loadKw },
        importKwh = list.sumOf { max(it.gridKw, 0.0) },
        exportKwh = list.sumOf { max(-it.gridKw, 0.0) },
        avgSoc = if (list.isEmpty()) 0.0 else list.map { it.socPercent }.average()
    )

    private fun quality(hours: List<HourPoint>): QualityStats {
        if (hours.isEmpty()) return QualityStats(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0, 0)
        return QualityStats(
            voltageMin = hours.minOf { it.voltageV },
            voltageMax = hours.maxOf { it.voltageV },
            voltageAvg = hours.map { it.voltageV }.average(),
            frequencyMin = hours.minOf { it.frequencyHz },
            frequencyMax = hours.maxOf { it.frequencyHz },
            frequencyAvg = hours.map { it.frequencyHz }.average(),
            voltageViolationsHours = hours.count { abs(it.voltageV - 230) > 23 },
            frequencyViolationsHours = hours.count { abs(it.frequencyHz - 50) > 0.2 }
        )
    }

    /** Consecutive hours with the same violation are merged into one event */
    fun detectEvents(hours: List<HourPoint>, gridLimitKw: Double = 50.0): List<ReportEvent> {
        val events = mutableListOf<ReportEvent>()
        EventType.entries.forEach { type ->
            var current: ReportEvent? = null
            hours.forEach { h ->
                val value: Double? = when (type) {
                    EventType.LOW_SOC -> h.socPercent.takeIf { it < 15 && it > 0 }
                    EventType.VOLTAGE -> h.voltageV.takeIf { abs(it - 230) > 23 }
                    EventType.FREQUENCY -> h.frequencyHz.takeIf { abs(it - 50) > 0.2 }
                    EventType.GRID_LIMIT -> h.gridKw.takeIf { it > gridLimitKw }
                }
                current = when {
                    value == null -> {
                        current?.let(events::add); null
                    }

                    current == null -> ReportEvent(h.time, h.time + HOUR, type, value)
                    else -> current!!.copy(
                        end = h.time + HOUR,
                        extremeValue = if (abs(value - nominal(type)) > abs(
                                current!!.extremeValue - nominal(
                                    type
                                )
                            )
                        ) value else current!!.extremeValue
                    )
                }
            }
            current?.let(events::add)
        }
        return events.sortedBy { it.start }
    }

    private fun nominal(type: EventType) = when (type) {
        EventType.VOLTAGE -> 230.0
        EventType.FREQUENCY -> 50.0
        else -> 0.0
    }

    private fun recommendations(
        obj: ReportObject,
        selfSufficiency: Double,
        totals: DayRow,
        quality: QualityStats,
        events: List<ReportEvent>
    ): List<String> = buildList {
        if (selfSufficiency < 50) add("Автономність ${"%.0f".format(selfSufficiency)} % — розгляньте збільшення потужності ВДЕ або ємності накопичувача.")
        else add("Автономність ${"%.0f".format(selfSufficiency)} % — мікрогрід переважно забезпечує себе сам.")
        if (totals.exportKwh > 0.2 * (totals.pvKwh + totals.windKwh)) {
            add("Понад 20 % генерації експортується — доцільно збільшити ємність BESS або перенести навантаження на денні години.")
        }
        if (obj.batteryKwh <= 0) add("На об'єкті немає накопичувача: надлишок генерації неможливо зберегти для вечірнього піку.")
        if (events.any { it.type == EventType.LOW_SOC }) add("Фіксувались розряди BESS нижче 15 % — перевірте уставки мінімального SoC і графік заряду.")
        if (quality.voltageViolationsHours > 0) add("Зафіксовано ${quality.voltageViolationsHours} год з відхиленням напруги > 10 % — рекомендовано перевірити РПН трансформатора та контакти.")
        if (quality.frequencyViolationsHours > 0) add("Відхилення частоти > 0,2 Гц: ${quality.frequencyViolationsHours} год — перевірте налаштування інвертора BESS.")
        if (events.isEmpty()) add("Аварійних подій за період не зафіксовано.")
    }

    companion object {
        const val HOUR = 60 * 60 * 1000L

        /** Grid emission factor for Ukraine, kg CO₂ per kWh */
        const val CO2_KG_PER_KWH = 0.38
    }
}