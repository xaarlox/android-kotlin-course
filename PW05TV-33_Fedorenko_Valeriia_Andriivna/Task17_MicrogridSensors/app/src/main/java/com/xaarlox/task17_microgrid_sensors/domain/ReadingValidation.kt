package com.xaarlox.task17_microgrid_sensors.domain

/** Result of the basic correctness check of one sensor event */
sealed interface ReadingCheck {
    data class Valid(val value: Float) : ReadingCheck

    data class Rejected(val reason: String) : ReadingCheck
}

/**
 * Basic validation of a sensor event before it gets into the UI:
 *  1) the sensor sent as many components as expected;
 *  2) there are no NaN / Infinity (happens on some devices right after registration);
 *  3) the derived value is inside the physically possible range of the channel.
 * Rejected readings are not shown, but they are counted — a high counter means a faulty sensor
 */
fun SensorChannel.validate(values: FloatArray): ReadingCheck {
    if (values.size < components) {
        return ReadingCheck.Rejected("очікувалось $components компонент(и), отримано ${values.size}")
    }
    for (i in 0 until components) {
        if (!values[i].isFinite()) return ReadingCheck.Rejected("нечислове значення (NaN/∞)")
    }
    val value = derive(values)
    if (value !in validRange) {
        return ReadingCheck.Rejected("значення $value поза фізичним діапазоном")
    }
    return ReadingCheck.Valid(value)
}

/**
 * Exponential moving average — a simple low-pass filter that removes sensor "jitter".
 * The first value is taken as is
 */
fun smooth(previous: Float?, raw: Float, alpha: Float): Float =
    if (previous == null) raw else previous + alpha * (raw - previous)