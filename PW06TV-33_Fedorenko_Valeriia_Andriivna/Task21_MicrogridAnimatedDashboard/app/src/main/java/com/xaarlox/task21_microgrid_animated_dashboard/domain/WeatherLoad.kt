package com.xaarlox.task21_microgrid_animated_dashboard.domain

import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

/** Weather state: sky transparency and wind speed */
data class Weather(val cloudFactor: Double = 0.85, val windSpeedMs: Double = 6.0)

/**
 * Random weather processes (Ornstein–Uhlenbeck-like mean reversion). The noise is scaled
 * by √dt, so the result does not depend on how often the dashboard recomputes
 */
class WeatherModel(private val random: Random = Random.Default) {

    fun advance(weather: Weather, dtHours: Double): Weather {
        if (dtHours <= 0.0) return weather
        val k = sqrt(dtHours)
        val cloud = weather.cloudFactor +
                0.6 * (0.8 - weather.cloudFactor) * dtHours + gaussian() * 0.12 * k
        val wind = weather.windSpeedMs +
                0.8 * (6.5 - weather.windSpeedMs) * dtHours + gaussian() * 1.6 * k
        return Weather(cloud.coerceIn(0.2, 1.0), wind.coerceIn(0.0, 25.0))
    }

    private fun gaussian(): Double {
        val u1 = random.nextDouble().coerceAtLeast(1e-12)
        val u2 = random.nextDouble()
        return sqrt(-2.0 * kotlin.math.ln(u1)) * kotlin.math.cos(2.0 * Math.PI * u2)
    }
}

object WindTurbine {
    const val CUT_IN = 3.0
    const val RATED = 12.0
    const val CUT_OUT = 25.0

    /** Power curve: cubic between cut-in and rated speed, rated power up to cut-out */
    fun powerKw(ratedKw: Double, windMs: Double): Double = when {
        windMs < CUT_IN || windMs >= CUT_OUT -> 0.0
        windMs >= RATED -> ratedKw
        else -> ratedKw * (windMs.pow(3) - CUT_IN.pow(3)) / (RATED.pow(3) - CUT_IN.pow(3))
    }
}

object LoadProfile {
    /** Load factor during the day: night minimum, morning and evening peaks */
    fun factor(hour: Double): Double {
        val morning = 0.30 * exp(-(hour - 8.0) * (hour - 8.0) / 3.0)
        val evening = 0.55 * exp(-(hour - 19.0) * (hour - 19.0) / 5.0)
        val business = if (hour in 9.0..17.0) 0.25 else 0.0
        return 0.55 + morning + evening + business
    }
}