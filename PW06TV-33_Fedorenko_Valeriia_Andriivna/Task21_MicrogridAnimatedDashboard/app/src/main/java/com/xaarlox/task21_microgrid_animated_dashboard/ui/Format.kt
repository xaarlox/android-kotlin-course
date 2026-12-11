package com.xaarlox.task21_microgrid_animated_dashboard.ui

import com.xaarlox.task21_microgrid_animated_dashboard.domain.DashboardSettings
import com.xaarlox.task21_microgrid_animated_dashboard.domain.DashboardSnapshot
import com.xaarlox.task21_microgrid_animated_dashboard.domain.ScaleMode
import com.xaarlox.task21_microgrid_animated_dashboard.domain.autoScale
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val Uk: Locale = Locale.forLanguageTag("uk-UA")

fun fmt(value: Double, digits: Int = 1): String = String.format(Uk, "%.${digits}f", value)
fun fmt(value: Float, digits: Int = 1): String = fmt(value.toDouble(), digits)

fun kw(value: Double): String = "${fmt(value)} кВт"

/** 13.5 → "13:30" */
fun hourLabel(hour: Double): String {
    val totalMinutes = (hour * 60).roundToInt().mod(24 * 60)
    return String.format(Uk, "%02d:%02d", totalMinutes / 60, totalMinutes % 60)
}

/** Signed power with a verbal direction: "+12,0 кВт заряд" */
fun signed(value: Double, positive: String, negative: String): String = when {
    abs(value) < 0.05 -> "0 кВт"
    value > 0 -> "${kw(value)} · $positive"
    else -> "${kw(-value)} · $negative"
}

fun DashboardSnapshot.autoAccelScale(): Double =
    autoScale(accelHistory, DashboardSettings.MIN_ACCEL_SCALE)

fun DashboardSnapshot.autoGyroScale(): Double =
    autoScale(gyroHistory, DashboardSettings.MIN_GYRO_SCALE)

fun DashboardSnapshot.chartAccelScale(): Double =
    if (settings.scaleMode == ScaleMode.AUTO) autoAccelScale() else settings.accelScale

fun DashboardSnapshot.chartGyroScale(): Double =
    if (settings.scaleMode == ScaleMode.AUTO) autoGyroScale() else settings.gyroScale