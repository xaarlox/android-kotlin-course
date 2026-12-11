package com.xaarlox.task22_microgrid_csv_json.domain

import java.time.Instant
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates a realistic log for the last [days] days with a 3-hour step:
 * PV follows the sun, wind is random, load has evening peaks,
 * BESS charges at noon / discharges in the evening and the grid covers the rest
 */
object DemoData {

    fun generate(
        days: Int,
        now: Long,
        dateTimes: DateTimes,
        random: Random = Random(19)
    ): List<EnergyRecord> {
        val stepHours = 3
        val start = dateTimes.startOfDay(now) - (days - 1) * RecordQuery.DAY_MS
        val result = mutableListOf<EnergyRecord>()
        var t = start
        var n = 0
        while (t <= now) {
            val hour =
                Instant.ofEpochMilli(t).atZone(dateTimes.zone).hour + 1.5 // middle of the interval
            val clouds = 0.5 + 0.5 * random.nextDouble()
            val pv = max(0.0, 60.0 * sin(PI * (hour - 6) / 12.0)) * clouds
            val wind =
                (6.0 + random.nextDouble() * 14.0) * if (random.nextDouble() < 0.2) 0.2 else 1.0
            val load = 30.0 + 25.0 * exp(-(hour - 19) * (hour - 19) / 6.0) + random.nextDouble() * 6
            val battery = ((pv + wind - load) * 0.6).coerceIn(-30.0, 30.0)
            val grid = load + battery - pv - wind

            fun add(type: SourceType, name: String, p: Double) {
                val status = when (random.nextDouble()) {
                    in 0.0..0.02 -> RecordStatus.FAULT
                    in 0.02..0.07 -> RecordStatus.WARNING
                    in 0.07..0.09 -> RecordStatus.MAINTENANCE
                    else -> RecordStatus.NORMAL
                }
                val power = if (RecordRules.allowsNegative(type)) p else max(0.0, p)
                result += EnergyRecord(
                    id = "demo-${n++}",
                    timestamp = t,
                    sourceType = type,
                    sourceName = name,
                    powerKw = round(power),
                    energyKwh = round(power * stepHours),
                    status = status,
                    voltageV = round(230 + random.nextDouble() * 6 - 3),
                    frequencyHz = round(50 + random.nextDouble() * 0.1 - 0.05, 2),
                    note = if (status == RecordStatus.FAULT) "Спрацював захист, \"автоматичне\" відновлення" else ""
                )
            }
            add(SourceType.SOLAR, "СЕС-1", pv)
            add(SourceType.WIND, "ВЕУ-1", wind)
            add(SourceType.LOAD, "Корпус А", load)
            add(SourceType.BATTERY, "BESS-100", battery)
            add(SourceType.GRID, "ТП-12", grid)
            t += stepHours * 60 * 60 * 1000L
        }
        return result
    }

    private fun round(v: Double, digits: Int = 1): Double {
        val k = if (digits == 2) 100.0 else 10.0
        return kotlin.math.round(v * k) / k
    }
}