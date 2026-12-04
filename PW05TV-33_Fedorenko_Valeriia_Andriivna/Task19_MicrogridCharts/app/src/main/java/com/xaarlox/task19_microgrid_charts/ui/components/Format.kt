package com.xaarlox.task19_microgrid_charts.ui.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.xaarlox.task19_microgrid_charts.domain.EnergyMetric
import com.xaarlox.task19_microgrid_charts.domain.EnergyZone
import com.xaarlox.task19_microgrid_charts.ui.theme.AlarmRed
import com.xaarlox.task19_microgrid_charts.ui.theme.AlarmRedDark
import com.xaarlox.task19_microgrid_charts.ui.theme.GoldenYellow
import com.xaarlox.task19_microgrid_charts.ui.theme.GoldenYellowDark
import com.xaarlox.task19_microgrid_charts.ui.theme.StatusLoad
import com.xaarlox.task19_microgrid_charts.ui.theme.StatusLoadDark
import com.xaarlox.task19_microgrid_charts.ui.theme.StatusOk
import com.xaarlox.task19_microgrid_charts.ui.theme.StatusOkDark
import com.xaarlox.task19_microgrid_charts.ui.theme.SunOrange
import com.xaarlox.task19_microgrid_charts.ui.theme.SunOrangeDark
import com.xaarlox.task19_microgrid_charts.ui.theme.WindBlue
import com.xaarlox.task19_microgrid_charts.ui.theme.WindBlueDark
import java.util.Locale
import kotlin.math.abs

private val Uk: Locale = Locale.forLanguageTag("uk-UA")

const val KWH = "кВт·год"

fun formatKwh(value: Double): String = String.format(Uk, "%.1f %s", value, KWH)

fun formatPercent(value: Double): String = String.format(Uk, "%.1f %%", value)

fun formatSignedPercent(value: Double): String = String.format(Uk, "%+.1f %%", value)

/** Compact labels for the Y axis: 0, 25, 1,2 тис */
fun formatAxis(value: Double): String = when {
    abs(value) >= 1000 -> String.format(Uk, "%.1f тис", value / 1000)
    abs(value) >= 10 || value == 0.0 -> String.format(Uk, "%.0f", value)
    else -> String.format(Uk, "%.1f", value)
}

/** Each metric has its own color — the line and the bars of one data set share it */
@Composable
fun metricColor(metric: EnergyMetric): Color {
    val dark = isSystemInDarkTheme()
    return when (metric) {
        EnergyMetric.CONSUMPTION -> if (dark) SunOrangeDark else SunOrange
        EnergyMetric.GENERATION -> if (dark) StatusOkDark else StatusOk
        EnergyMetric.SOLAR -> if (dark) GoldenYellowDark else GoldenYellow
        EnergyMetric.WIND -> if (dark) WindBlueDark else WindBlue
        EnergyMetric.BALANCE -> if (dark) StatusLoadDark else StatusLoad
    }
}

@Composable
fun peakColor(): Color = if (isSystemInDarkTheme()) AlarmRedDark else AlarmRed

@Composable
fun zoneColor(zone: EnergyZone): Color {
    val dark = isSystemInDarkTheme()
    return when (zone) {
        EnergyZone.RESIDENTIAL -> if (dark) SunOrangeDark else SunOrange
        EnergyZone.OFFICE -> if (dark) WindBlueDark else WindBlue
        EnergyZone.LIGHTING -> if (dark) GoldenYellowDark else GoldenYellow
        EnergyZone.EV_CHARGING -> if (dark) StatusOkDark else StatusOk
    }
}