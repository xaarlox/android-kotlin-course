package com.xaarlox.task19_microgrid_charts.domain

import java.time.DayOfWeek
import java.time.LocalDateTime
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generator of realistic hourly data of the microgrid.
 *
 * Consumption follows daily profiles (morning / evening peaks of the residential block, working hours of the office,
 * lighting at night, EV charging at the beginning and the end of the working day), generation — the sun curve
 * with per-day cloudiness and a random walk of the wind speed.
 * A fixed seed makes the data reproducible: the charts look the same at every launch
 */
class EnergySimulator(private val seed: Long = 19L) {

    private val random = Random(seed)
    private var windLevel = 6.0

    fun next(start: LocalDateTime): HourlyRecord {
        val hour = start.hour
        val weekend = start.dayOfWeek == DayOfWeek.SATURDAY || start.dayOfWeek == DayOfWeek.SUNDAY

        var residential = 4.0
        if (hour in 7..9) residential += 5.0
        if (hour in 18..22) residential += 9.0
        if (weekend) residential *= 1.15

        val office = if (!weekend && hour in 9..18) 9.0 else 1.2
        val lighting = if (hour >= 19 || hour < 6) 3.2 else 0.3
        val ev =
            if (hour in 8..10 || hour in 18..21) 2.0 + random.nextDouble() * 10.0 else random.nextDouble() * 1.5

        // Sun: 06:00–21:00, half-sine profile; cloudiness is the same for the whole day
        val solar = if (hour in 6..20) {
            28.0 * sin(PI * (hour - 6 + 0.5) / 15.0) * cloudiness(start)
        } else 0.0

        // Wind: random walk 0..15 kWh per hour
        windLevel = (windLevel + (random.nextDouble() - 0.5) * 4.0).coerceIn(0.0, 15.0)

        return HourlyRecord(
            start = start,
            consumption = mapOf(
                EnergyZone.RESIDENTIAL to noisy(residential),
                EnergyZone.OFFICE to noisy(office),
                EnergyZone.LIGHTING to noisy(lighting),
                EnergyZone.EV_CHARGING to noisy(ev)
            ),
            solarKwh = noisy(max(solar, 0.0)),
            windKwh = noisy(windLevel)
        )
    }

    /** History: [days] days of hourly records that end right before [endExclusive] */
    fun history(endExclusive: LocalDateTime, days: Int): List<HourlyRecord> {
        val start = endExclusive.minusHours(days * 24L)
        return (0 until days * 24).map { next(start.plusHours(it.toLong())) }
    }

    /** 0.35 (cloudy) … 1.0 (clear); deterministic for a date */
    private fun cloudiness(time: LocalDateTime): Double =
        0.35 + Random(seed xor time.toLocalDate().toEpochDay()).nextDouble() * 0.65

    /** ±10 % measurement noise */
    private fun noisy(value: Double): Double = value * (0.9 + random.nextDouble() * 0.2)
}