package com.xaarlox.task21_microgrid_animated_dashboard.domain

import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Where the panel orientation comes from */
enum class OrientationSource(val title: String) {
    SENSORS("Акселерометр + магнітометр"),
    GRAVITY_ONLY("Лише акселерометр (азимут — південь)"),
    MANUAL("Ручне керування")
}

/**
 * Orientation of the "virtual PV panel". The phone screen plays the role of the panel surface,
 * so the panel normal is the device +Z axis expressed in the world frame (ENU).
 *
 * @property tiltDeg angle between the panel and the horizon: 0° — lying flat, 90° — vertical
 * @property azimuthDeg direction the panel faces, clockwise from North (180° — South)
 */
data class PanelOrientation(
    val tiltDeg: Double,
    val azimuthDeg: Double,
    val normal: Vec3,
    val source: OrientationSource
) {
    companion object {
        /** Typical optimal fixed installation for Kyiv: 35° to the South */
        val DEFAULT = fromAngles(35.0, 180.0, OrientationSource.MANUAL)

        fun fromAngles(
            tiltDeg: Double,
            azimuthDeg: Double,
            source: OrientationSource
        ): PanelOrientation {
            val tilt = tiltDeg.coerceIn(0.0, 90.0)
            val az = azimuthDeg.wrap360()
            val normal = Vec3(
                sin(tilt.toRad()) * sin(az.toRad()),
                sin(tilt.toRad()) * cos(az.toRad()),
                cos(tilt.toRad())
            )
            return PanelOrientation(tilt, az, normal, source)
        }
    }
}

object OrientationMath {

    /** Minimum gravity magnitude, m/s²: smaller values mean free fall or a broken reading */
    private const val MIN_GRAVITY = 3.0

    /**
     * Builds the panel orientation from sensor vectors measured in the device frame.
     *
     * Same idea as SensorManager.getRotationMatrix(), written in plain Kotlin so it can be unit-tested:
     *  A = gravity (points Up when the device is at rest),
     *  H = E × A — East, M = A × H — North.
     * The rotation matrix rows are [H; M; A], therefore the device Z axis in world coordinates is
     * (H.z, M.z, A.z).
     *
     * @param gravity accelerometer vector, m/s²
     * @param geomagnetic magnetometer vector, µT, or null if the device has no compass
     * @return null if the readings cannot describe an orientation
     */
    fun fromSensors(
        gravity: Vec3,
        geomagnetic: Vec3?,
        fallbackAzimuthDeg: Double = 180.0
    ): PanelOrientation? {
        if (!gravity.isFinite() || gravity.length < MIN_GRAVITY) return null
        val up = gravity.normalized()
        val tilt = acos(up.z.coerceIn(-1.0, 1.0)).toDeg()

        val east = geomagnetic?.takeIf { it.isFinite() }?.cross(up)
        // Without a compass (or with the magnetic field parallel to gravity) the azimuth is unknown
        if (east == null || east.length < 1e-3) {
            return PanelOrientation.fromAngles(
                tilt.coerceAtMost(90.0), fallbackAzimuthDeg, OrientationSource.GRAVITY_ONLY
            )
        }
        val h = east.normalized()
        val m = up cross h
        val normal = Vec3(h.z, m.z, up.z).normalized()
        val azimuth = atan2(normal.x, normal.y).toDeg().wrap360()

        // A panel facing the ground produces nothing; limit the tilt to 90° like a real mount
        return if (tilt > 90.0) {
            PanelOrientation.fromAngles(90.0, azimuth, OrientationSource.SENSORS)
        } else {
            PanelOrientation(tilt, azimuth, normal, OrientationSource.SENSORS)
        }
    }

    /** Angle between the panel normal and the direction to the sun, degrees */
    fun incidenceDeg(panel: PanelOrientation, sun: SunPosition): Double =
        acos((panel.normal dot sun.vector).coerceIn(-1.0, 1.0)).toDeg()
}