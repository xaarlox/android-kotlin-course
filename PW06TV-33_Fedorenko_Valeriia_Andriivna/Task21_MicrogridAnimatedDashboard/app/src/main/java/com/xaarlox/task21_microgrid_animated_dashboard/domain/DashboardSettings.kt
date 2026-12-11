package com.xaarlox.task21_microgrid_animated_dashboard.domain

/** Axis colors as ARGB, so the domain layer stays independent of Compose */
enum class AxisPalette(val title: String, val x: Long, val y: Long, val z: Long) {
    SUNSET("Захід сонця", 0xFFE65100, 0xFFF9A825, 0xFF6D4C41),
    OCEAN("Океан", 0xFF0277BD, 0xFF00897B, 0xFF5E35B1),
    CONTRAST("Контраст", 0xFFD32F2F, 0xFF388E3C, 0xFF1976D2)
}

enum class ScaleMode(val title: String) { AUTO("Авто"), FIXED("Фіксований") }

/** Simulated time speed: simulated seconds per real second */
enum class SimSpeed(val title: String, val factor: Double) {
    REAL("×1", 1.0),
    FAST("×300", 300.0),
    FASTER("×1200", 1200.0),
    FASTEST("×3600", 3600.0)
}

/**
 * User settings of the dashboard components.
 * @property smoothing low-pass coefficient for sensor vectors (1 — raw values)
 * @property accelScale / [gyroScale] fixed chart limits, m/s² and rad/s
 */
data class DashboardSettings(
    val palette: AxisPalette = AxisPalette.SUNSET,
    val scaleMode: ScaleMode = ScaleMode.AUTO,
    val accelScale: Double = 12.0,
    val gyroScale: Double = 3.0,
    val smoothing: Double = 0.25,
    val showAccel: Boolean = true,
    val showGyro: Boolean = true,
    val flowAnimation: Boolean = true
) {
    companion object {
        const val MIN_ACCEL_SCALE = 2.0
        const val MAX_ACCEL_SCALE = 40.0
        const val MIN_GYRO_SCALE = 0.5
        const val MAX_GYRO_SCALE = 12.0
    }
}