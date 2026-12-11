package com.xaarlox.task21_microgrid_animated_dashboard.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaarlox.task21_microgrid_animated_dashboard.domain.ClockState
import com.xaarlox.task21_microgrid_animated_dashboard.domain.ControlState
import com.xaarlox.task21_microgrid_animated_dashboard.domain.SimSpeed
import com.xaarlox.task21_microgrid_animated_dashboard.domain.Weather
import com.xaarlox.task21_microgrid_animated_dashboard.ui.fmt
import com.xaarlox.task21_microgrid_animated_dashboard.ui.hourLabel

/** Typical days for the season chips */
private val seasons = listOf("Зима" to 355, "Рівнодення" to 80, "Літо" to 172)

/** Simulated time: play/pause, speed, time-of-day slider and season */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimeControls(
    clock: ClockState,
    weather: Weather,
    onTogglePlay: () -> Unit,
    onSpeed: (SimSpeed) -> Unit,
    onHour: (Double) -> Unit,
    onDay: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Модельний час ${hourLabel(clock.hour)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Хмарність ${
                        fmt(
                            (1 - weather.cloudFactor) * 100,
                            0
                        )
                    }% · вітер ${fmt(weather.windSpeedMs)} м/с",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalIconButton(onClick = onTogglePlay) {
                Icon(
                    if (clock.autoplay) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (clock.autoplay) "Зупинити час" else "Запустити час"
                )
            }
        }
        // Dragging the slider marks the clock as "scrubbed" — see ClockState
        Slider(
            value = clock.hour.toFloat(),
            onValueChange = { onHour(it.toDouble()) },
            valueRange = 0f..23.99f
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SimSpeed.entries.forEach { speed ->
                FilterChip(
                    selected = clock.speed == speed,
                    onClick = { onSpeed(speed) },
                    label = { Text(speed.title) }
                )
            }
            seasons.forEach { (title, day) ->
                FilterChip(
                    selected = clock.dayOfYear == day,
                    onClick = { onDay(day) },
                    label = { Text(title) }
                )
            }
        }
    }
}

/** Sensors / manual switch and manual angle sliders (shown with AnimatedVisibility) */
@Composable
fun PanelControls(
    control: ControlState,
    canUseSensors: Boolean,
    onManualMode: (Boolean) -> Unit,
    onAngles: (Double, Double) -> Unit,
    onFreeze: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Ручне керування панеллю",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    if (canUseSensors) "Вимкніть, щоб панель повторювала нахил телефону"
                    else "Акселерометр недоступний — лише ручний режим",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = control.manualMode,
                onCheckedChange = onManualMode,
                enabled = canUseSensors
            )
        }
        AnimatedVisibility(
            visible = control.manualMode,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(Modifier.padding(top = 8.dp)) {
                Text(
                    "Нахил: ${fmt(control.manualTiltDeg, 0)}°",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = control.manualTiltDeg.toFloat(),
                    onValueChange = { onAngles(it.toDouble(), control.manualAzimuthDeg) },
                    valueRange = 0f..90f
                )
                Text(
                    "Азимут: ${fmt(control.manualAzimuthDeg, 0)}° (180° — південь)",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = control.manualAzimuthDeg.toFloat(),
                    onValueChange = { onAngles(control.manualTiltDeg, it.toDouble()) },
                    valueRange = 0f..359f
                )
                Text(
                    "Порада: квадратний маркер на небесній сфері можна перетягувати пальцем",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        AnimatedVisibility(visible = !control.manualMode && canUseSensors) {
            OutlinedButton(onClick = onFreeze, modifier = Modifier.padding(top = 8.dp)) {
                Icon(Icons.Filled.PushPin, contentDescription = null)
                Text("  Зафіксувати поточний нахил")
            }
        }
    }
}