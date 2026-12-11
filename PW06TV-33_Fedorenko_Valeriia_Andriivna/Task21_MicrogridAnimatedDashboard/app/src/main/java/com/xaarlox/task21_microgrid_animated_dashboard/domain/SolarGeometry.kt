package com.xaarlox.task21_microgrid_animated_dashboard.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

internal fun Double.toRad() = this * PI / 180.0
internal fun Double.toDeg() = this * 180.0 / PI

/** Normalizes an angle to the range [0; 360) */
internal fun Double.wrap360(): Double {
    val r = this % 360.0
    return if (r < 0) r + 360.0 else r
}

/**
 * Sun position in the sky.
 * @property azimuthDeg measured clockwise from North: 90° — East, 180° — South, 270° — West
 */
data class SunPosition(val elevationDeg: Double, val azimuthDeg: Double) {
    val isUp: Boolean get() = elevationDeg > 0.0

    /** Unit vector pointing at the sun in the ENU frame */
    val vector: Vec3
        get() {
            val alt = elevationDeg.toRad()
            val az = azimuthDeg.toRad()
            return Vec3(cos(alt) * sin(az), cos(alt) * cos(az), sin(alt))
        }
}

/**
 * Classic engineering solar geometry (Cooper declination + hour angle).
 * Accuracy of ~1° is more than enough for a visual dashboard
 */
object SolarGeometry {

    /** Solar declination, degrees (Cooper's formula) */
    fun declinationDeg(dayOfYear: Int): Double =
        23.45 * sin((360.0 / 365.0 * (284 + dayOfYear)).toRad())

    /**
     * @param solarHour local solar time, hours 0..24 (12 — solar noon)
     */
    fun position(latitudeDeg: Double, dayOfYear: Int, solarHour: Double): SunPosition {
        val phi = latitudeDeg.toRad()
        val delta = declinationDeg(dayOfYear).toRad()
        val omega = (15.0 * (solarHour - 12.0)).toRad()

        val sinAlt = sin(phi) * sin(delta) + cos(phi) * cos(delta) * cos(omega)
        val alt = asin(sinAlt.coerceIn(-1.0, 1.0))

        val denominator = cos(alt) * cos(phi)
        val azimuth = if (abs(denominator) < 1e-9) {
            180.0
        } else {
            val cosAz = ((sin(delta) - sinAlt * sin(phi)) / denominator).coerceIn(-1.0, 1.0)
            val az = acos(cosAz).toDeg()
            // Morning (omega < 0) — eastern half of the sky, afternoon — western half
            if (omega > 0) 360.0 - az else az
        }
        return SunPosition(alt.toDeg(), azimuth)
    }
}