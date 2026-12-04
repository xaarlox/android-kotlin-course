package com.xaarlox.task17_microgrid_sensors.ui.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.xaarlox.task17_microgrid_sensors.domain.SensorChannel
import com.xaarlox.task17_microgrid_sensors.domain.ValueZone
import com.xaarlox.task17_microgrid_sensors.ui.theme.AlarmRed
import com.xaarlox.task17_microgrid_sensors.ui.theme.AlarmRedDark
import com.xaarlox.task17_microgrid_sensors.ui.theme.StatusOk
import com.xaarlox.task17_microgrid_sensors.ui.theme.StatusOkDark
import com.xaarlox.task17_microgrid_sensors.ui.theme.StatusWarn
import com.xaarlox.task17_microgrid_sensors.ui.theme.StatusWarnDark
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val UkLocale: Locale = Locale.forLanguageTag("uk-UA")

/** The number of decimals depends on the magnitude: 1013 гПа, 24,6 °C, 0,37 рад/с */
fun formatNumber(value: Float?): String {
    if (value == null) return "—"
    val digits = when {
        abs(value) >= 100f -> 0
        abs(value) >= 10f -> 1
        else -> 2
    }
    return String.format(UkLocale, "%.${digits}f", value)
}

fun formatValue(value: Float?, channel: SensorChannel): String =
    if (value == null) "—" else "${formatNumber(value)} ${channel.unit}"

fun formatThreshold(threshold: Float, channel: SensorChannel): String =
    "${channel.direction.sign} ${formatValue(threshold, channel)}"

fun formatPercent(ratio: Float?): String =
    if (ratio == null) "—" else String.format(
        UkLocale,
        "%.0f %%",
        (ratio * 100f).coerceAtMost(999f)
    )

fun formatTime(timeMs: Long): String =
    SimpleDateFormat("HH:mm:ss", UkLocale).format(Date(timeMs))

/** One color per zone, consistent in the cards, table and log */
@Composable
fun zoneColor(zone: ValueZone): Color {
    val dark = isSystemInDarkTheme()
    return when (zone) {
        ValueZone.NORMAL -> if (dark) StatusOkDark else StatusOk
        ValueZone.NEAR -> if (dark) StatusWarnDark else StatusWarn
        ValueZone.ALERT -> if (dark) AlarmRedDark else AlarmRed
        ValueZone.NO_DATA -> MaterialTheme.colorScheme.outline
    }
}