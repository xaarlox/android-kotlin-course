package com.xaarlox.task21_microgrid_animated_dashboard.domain

import kotlin.math.sqrt

/**
 * Immutable 3D vector. Used both for raw sensor values (device frame)
 * and for directions in the world frame ENU: x — East, y — North, z — Up
 */
data class Vec3(val x: Double, val y: Double, val z: Double) {

    operator fun plus(other: Vec3) = Vec3(x + other.x, y + other.y, z + other.z)
    operator fun minus(other: Vec3) = Vec3(x - other.x, y - other.y, z - other.z)
    operator fun times(k: Double) = Vec3(x * k, y * k, z * k)

    infix fun dot(other: Vec3): Double = x * other.x + y * other.y + z * other.z

    infix fun cross(other: Vec3) = Vec3(
        y * other.z - z * other.y,
        z * other.x - x * other.z,
        x * other.y - y * other.x
    )

    val length: Double get() = sqrt(x * x + y * y + z * z)

    /** Unit vector; a (near) zero vector stays zero instead of producing NaN */
    fun normalized(): Vec3 {
        val l = length
        return if (l < 1e-9) ZERO else Vec3(x / l, y / l, z / l)
    }

    fun isFinite(): Boolean = x.isFinite() && y.isFinite() && z.isFinite()

    /** Exponential low-pass filter step: alpha = 1 — no smoothing, alpha → 0 — strong smoothing */
    fun lowPass(previous: Vec3?, alpha: Double): Vec3 =
        if (previous == null) this else previous + (this - previous) * alpha.coerceIn(0.0, 1.0)

    companion object {
        val ZERO = Vec3(0.0, 0.0, 0.0)
        val UP = Vec3(0.0, 0.0, 1.0)

        fun of(values: FloatArray) =
            Vec3(values[0].toDouble(), values[1].toDouble(), values[2].toDouble())
    }
}