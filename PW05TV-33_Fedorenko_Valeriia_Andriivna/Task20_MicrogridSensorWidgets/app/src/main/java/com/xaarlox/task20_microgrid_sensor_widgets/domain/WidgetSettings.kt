package com.xaarlox.task20_microgrid_sensor_widgets.domain

/** Sensors used by the components */
enum class MotionSensor(val title: String, val unit: String) {
    ACCELEROMETER("Акселерометр", "м/с²"),
    GYROSCOPE("Гіроскоп", "рад/с"),
    MAGNETOMETER("Магнітометр", "мкТл")
}

/** Drawing style of the components */
enum class WidgetStyle(val title: String) {
    OUTLINE("Контурний"),
    FILLED("Заповнений"),
    MINIMAL("Мінімалістичний")
}

/**
 * Colors that the user can pick (ARGB). They are stored as Long,
 * so the domain and the ViewModel do not depend on Compose
 */
val ColorOptions: List<Long> = listOf(
    0xFFE65100, // orange (sun)
    0xFFF9A825, // yellow
    0xFF2E7D32, // green
    0xFF0277BD, // blue (wind)
    0xFF6A1B9A, // purple
    0xFFC62828, // red
    0xFF00897B, // teal
    0xFF5D4037  // brown
)

/**
 * Display settings of the custom components (they are set on the settings panel and survive rotation in the ViewModel)
 *
 * @param scale how many times the vectors are lengthened (sensitivity)
 * @param sizeDp the size of the compass component
 * @param smoothing the low-pass filter coefficient (1 — no filtering)
 */
data class WidgetSettings(
    val accelColor: Long = ColorOptions[0],
    val gyroColor: Long = ColorOptions[3],
    val compassColor: Long = ColorOptions[5],
    val scale: Float = 1f,
    val sizeDp: Int = 280,
    val strokeWidthDp: Float = 3f,
    val style: WidgetStyle = WidgetStyle.OUTLINE,
    val showGrid: Boolean = true,
    val visibleSensors: Set<MotionSensor> = MotionSensor.entries.toSet(),
    val smoothing: Float = 0.25f
) {
    companion object {
        val SCALE_RANGE = 0.25f..4f
        val SIZE_RANGE = 200f..340f
        val STROKE_RANGE = 1f..8f
        val SMOOTHING_RANGE = 0.05f..1f
    }
}