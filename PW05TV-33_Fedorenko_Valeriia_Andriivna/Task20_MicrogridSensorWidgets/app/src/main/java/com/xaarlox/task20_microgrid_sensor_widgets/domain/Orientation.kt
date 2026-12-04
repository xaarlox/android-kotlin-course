package com.xaarlox.task20_microgrid_sensor_widgets.domain

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos

/**
 * Orientation math for a solar tracker (variant 19 — microgrid with renewable sources).
 * The phone lying on a PV panel works as an inclinometer (accelerometer) and a compass
 * (accelerometer + magnetometer); the gyroscope shows oscillations of the structure / WT nacelle
 */
object Orientation {

    /** Optimal fixed tilt of PV panels for Kyiv (≈ latitude − 15°), degrees */
    const val OPTIMAL_TILT_DEG = 35f

    /** Optimal azimuth of PV panels in the northern hemisphere — south */
    const val OPTIMAL_AZIMUTH_DEG = 180f

    /** Tilt of the device plane from the horizontal: 0° — lies flat, 90° — stands vertically */
    fun tiltDegrees(gravity: Vec3): Float? {
        val g = gravity.magnitude
        if (g < 1e-3f) return null
        return Math.toDegrees(acos((abs(gravity.z) / g).coerceIn(0f, 1f).toDouble())).toFloat()
    }

    /**
     * Compass azimuth 0..360° (0 — north, 90 — east), tilt-compensated.
     * The same math as SensorManager.getRotationMatrix + getOrientation, but without Android,
     * so it can be checked by unit tests. Returns null in free fall or near a strong magnet
     */
    fun azimuthDegrees(gravity: Vec3, geomagnetic: Vec3): Float? {
        val h = geomagnetic cross gravity // points east
        val hNorm = h.magnitude
        if (hNorm < 0.1f || gravity.magnitude < 1e-3f) return null
        val east = h * (1f / hNorm)
        val up = gravity * (1f / gravity.magnitude)
        val north = up cross east
        val azimuth = Math.toDegrees(atan2(east.y, north.y).toDouble()).toFloat()
        return normalize(azimuth)
    }

    /**
     * Indicative orientation index of a panel 0..100 %: cos of the tilt error
     * multiplied by a soft penalty for the azimuth error. It is not an exact insolation model —
     * it only shows the installer how close the panel is to the optimum
     */
    fun orientationIndex(tiltDeg: Float, azimuthDeg: Float?): Float {
        val tiltFactor =
            cos(Math.toRadians((tiltDeg - OPTIMAL_TILT_DEG).toDouble())).toFloat().coerceAtLeast(0f)
        val azimuthFactor = azimuthDeg?.let {
            (1f + cos(
                Math.toRadians(
                    shortestDelta(
                        OPTIMAL_AZIMUTH_DEG,
                        it
                    ).toDouble()
                )
            ).toFloat()) / 2f
        } ?: 1f
        return tiltFactor * azimuthFactor * 100f
    }

    /** Shortest signed difference of angles to − from, −180..180 (for 350° → 10° it is +20°, not −340°) */
    fun shortestDelta(from: Float, to: Float): Float {
        var d = (to - from) % 360f
        if (d > 180f) d -= 360f
        if (d < -180f) d += 360f
        return d
    }

    fun normalize(angle: Float): Float = ((angle % 360f) + 360f) % 360f

    /** 16-point compass direction in Ukrainian */
    fun directionName(azimuth: Float): String {
        val names = listOf(
            "Пн", "Пн-Пн-Сх", "Пн-Сх", "Сх-Пн-Сх", "Сх", "Сх-Пд-Сх", "Пд-Сх", "Пд-Пд-Сх",
            "Пд", "Пд-Пд-Зх", "Пд-Зх", "Зх-Пд-Зх", "Зх", "Зх-Пн-Зх", "Пн-Зх", "Пн-Пн-Зх"
        )
        return names[((normalize(azimuth) + 11.25f) / 22.5f).toInt() % 16]
    }
}