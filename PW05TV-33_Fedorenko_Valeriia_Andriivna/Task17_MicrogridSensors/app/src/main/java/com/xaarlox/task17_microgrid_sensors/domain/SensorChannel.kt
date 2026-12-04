package com.xaarlox.task17_microgrid_sensors.domain

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Sensor categories as Android groups them (motion / environment / position).
 * The panel filters the list by this "sensor type"
 */
enum class SensorCategory(val title: String) {
    MOTION("Рух"),
    ENVIRONMENT("Середовище"),
    POSITION("Положення")
}

/** On which side of the threshold the dangerous zone is */
enum class ThresholdDirection(val sign: String) {
    /** Alarm when the value rises above the threshold (vibration, temperature) */
    ABOVE(">"),

    /** Alarm when the value falls below the threshold (insolation, pressure) */
    BELOW("<")
}

/**
 * A "measuring channel" of the microgrid: one phone sensor models one physical parameter
 * of a microgrid with renewable sources (variant 19).
 *
 * The domain layer knows nothing about android.hardware — the mapping to Sensor.TYPE_* lives in the data layer,
 * so this class (and its validation) can be covered by plain JVM unit tests
 *
 * @param components how many numbers the sensor sends in SensorEvent.values (1 — scalar, 3 — vector)
 * @param validRange physically possible range of the derived value; everything outside is a sensor glitch
 * @param thresholdRange the range of the threshold slider in the UI
 * @param smoothing coefficient of the exponential filter (1 — no smoothing, closer to 0 — smoother)
 */
enum class SensorChannel(
    val sensorName: String,
    val microgridRole: String,
    val unit: String,
    val category: SensorCategory,
    val components: Int,
    val validRange: ClosedFloatingPointRange<Float>,
    val thresholdRange: ClosedFloatingPointRange<Float>,
    val defaultThreshold: Float,
    val direction: ThresholdDirection,
    val smoothing: Float
) {
    LIGHT(
        sensorName = "Датчик світла",
        microgridRole = "Інсоляція сонячних панелей",
        unit = "лк",
        category = SensorCategory.ENVIRONMENT,
        components = 1,
        validRange = 0f..120_000f,
        thresholdRange = 0f..20_000f,
        defaultThreshold = 100f,
        direction = ThresholdDirection.BELOW,
        smoothing = 0.4f
    ),
    ACCELEROMETER(
        sensorName = "Акселерометр",
        microgridRole = "Вібрація вітрової турбіни",
        unit = "м/с²",
        category = SensorCategory.MOTION,
        components = 3,
        validRange = 0f..160f,
        thresholdRange = 0f..20f,
        defaultThreshold = 2f,
        direction = ThresholdDirection.ABOVE,
        smoothing = 0.5f
    ),
    GYROSCOPE(
        sensorName = "Гіроскоп",
        microgridRole = "Коливання гондоли ВЕУ",
        unit = "рад/с",
        category = SensorCategory.MOTION,
        components = 3,
        validRange = 0f..40f,
        thresholdRange = 0f..10f,
        defaultThreshold = 1.5f,
        direction = ThresholdDirection.ABOVE,
        smoothing = 0.5f
    ),
    MAGNETOMETER(
        sensorName = "Магнітометр",
        microgridRole = "Магнітне поле біля силового кабелю",
        unit = "мкТл",
        category = SensorCategory.POSITION,
        components = 3,
        validRange = 0f..5_000f,
        thresholdRange = 0f..300f,
        defaultThreshold = 80f,
        direction = ThresholdDirection.ABOVE,
        smoothing = 0.3f
    ),
    PRESSURE(
        sensorName = "Барометр",
        microgridRole = "Атмосферний тиск (прогноз погоди для ВДЕ)",
        unit = "гПа",
        category = SensorCategory.ENVIRONMENT,
        components = 1,
        validRange = 300f..1_100f,
        thresholdRange = 950f..1_050f,
        defaultThreshold = 1_000f,
        direction = ThresholdDirection.BELOW,
        smoothing = 0.2f
    ),
    TEMPERATURE(
        sensorName = "Термометр",
        microgridRole = "Температура акумуляторної СНЕ",
        unit = "°C",
        category = SensorCategory.ENVIRONMENT,
        components = 1,
        validRange = -40f..85f,
        thresholdRange = -10f..60f,
        defaultThreshold = 35f,
        direction = ThresholdDirection.ABOVE,
        smoothing = 0.3f
    ),
    HUMIDITY(
        sensorName = "Гігрометр",
        microgridRole = "Вологість у шафі інвертора",
        unit = "%",
        category = SensorCategory.ENVIRONMENT,
        components = 1,
        validRange = 0f..100f,
        thresholdRange = 0f..100f,
        defaultThreshold = 70f,
        direction = ThresholdDirection.ABOVE,
        smoothing = 0.3f
    );

    /**
     * Turns raw SensorEvent.values into one number that the panel monitors:
     *  - scalar sensors — the value as is;
     *  - accelerometer — deviation of |a| from gravity (pure vibration, without the constant 9.81 m/s²);
     *  - gyroscope, magnetometer — vector magnitude
     */
    fun derive(values: FloatArray): Float = when (this) {
        ACCELEROMETER -> abs(magnitude(values) - STANDARD_GRAVITY)
        GYROSCOPE, MAGNETOMETER -> magnitude(values)
        else -> values[0]
    }

    private companion object {
        const val STANDARD_GRAVITY = 9.80665f

        fun magnitude(v: FloatArray): Float = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
    }
}