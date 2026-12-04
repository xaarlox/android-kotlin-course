package com.xaarlox.task20_microgrid_sensor_widgets.domain

import kotlin.math.sqrt

/** A 3D vector of a sensor (x, y, z in the device coordinate system) */
data class Vec3(val x: Float, val y: Float, val z: Float) {

    val magnitude: Float get() = sqrt(x * x + y * y + z * z)

    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Float) = Vec3(x * k, y * k, z * k)

    infix fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)

    fun isFinite(): Boolean = x.isFinite() && y.isFinite() && z.isFinite()

    companion object {
        val ZERO = Vec3(0f, 0f, 0f)

        fun of(values: FloatArray): Vec3 = Vec3(values[0], values[1], values[2])
    }
}

/**
 * Low-pass filter: removes the sensor "jitter", so the components move smoothly.
 * alpha = 1 — no filtering, alpha → 0 — strong smoothing (but a larger delay)
 */
fun lowPass(previous: Vec3?, current: Vec3, alpha: Float): Vec3 =
    if (previous == null) current else previous + (current - previous) * alpha