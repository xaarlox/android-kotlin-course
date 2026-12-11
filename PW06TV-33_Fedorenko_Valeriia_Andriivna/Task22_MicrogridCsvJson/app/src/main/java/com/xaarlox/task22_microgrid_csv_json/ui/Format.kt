package com.xaarlox.task22_microgrid_csv_json.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.xaarlox.task22_microgrid_csv_json.domain.RecordStatus
import com.xaarlox.task22_microgrid_csv_json.domain.SourceType
import com.xaarlox.task22_microgrid_csv_json.ui.theme.AlarmRed
import com.xaarlox.task22_microgrid_csv_json.ui.theme.AlarmRedDark
import com.xaarlox.task22_microgrid_csv_json.ui.theme.GoldenYellow
import com.xaarlox.task22_microgrid_csv_json.ui.theme.GoldenYellowDark
import com.xaarlox.task22_microgrid_csv_json.ui.theme.StatusLoad
import com.xaarlox.task22_microgrid_csv_json.ui.theme.StatusLoadDark
import com.xaarlox.task22_microgrid_csv_json.ui.theme.StatusOk
import com.xaarlox.task22_microgrid_csv_json.ui.theme.StatusOkDark
import com.xaarlox.task22_microgrid_csv_json.ui.theme.SunOrange
import com.xaarlox.task22_microgrid_csv_json.ui.theme.SunOrangeDark
import com.xaarlox.task22_microgrid_csv_json.ui.theme.WindBlue
import com.xaarlox.task22_microgrid_csv_json.ui.theme.WindBlueDark
import java.util.Locale

private val Uk: Locale = Locale.forLanguageTag("uk-UA")

fun fmt(value: Double, digits: Int = 1): String = String.format(Uk, "%.${digits}f", value)

fun kwh(value: Double): String = if (kotlin.math.abs(value) >= 1000) "${
    fmt(
        value / 1000,
        2
    )
} МВт·год" else "${fmt(value)} кВт·год"

fun bytes(size: Long): String = when {
    size < 1024 -> "$size Б"
    size < 1024 * 1024 -> "${fmt(size / 1024.0)} КБ"
    else -> "${fmt(size / 1024.0 / 1024.0, 2)} МБ"
}

@Composable
fun SourceType.color(): Color {
    val dark = isSystemInDarkTheme()
    return when (this) {
        SourceType.SOLAR -> if (dark) SunOrangeDark else SunOrange
        SourceType.WIND -> if (dark) WindBlueDark else WindBlue
        SourceType.BATTERY -> if (dark) StatusOkDark else StatusOk
        SourceType.GRID -> if (dark) GoldenYellowDark else GoldenYellow
        SourceType.LOAD -> if (dark) StatusLoadDark else StatusLoad
    }
}

@Composable
fun RecordStatus.color(): Color {
    val dark = isSystemInDarkTheme()
    return when (this) {
        RecordStatus.NORMAL -> if (dark) StatusOkDark else StatusOk
        RecordStatus.WARNING -> if (dark) GoldenYellowDark else GoldenYellow
        RecordStatus.FAULT -> if (dark) AlarmRedDark else AlarmRed
        RecordStatus.MAINTENANCE -> if (dark) WindBlueDark else WindBlue
    }
}