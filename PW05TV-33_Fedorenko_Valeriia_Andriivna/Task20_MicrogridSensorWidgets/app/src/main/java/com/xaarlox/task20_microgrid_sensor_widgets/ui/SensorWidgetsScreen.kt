package com.xaarlox.task20_microgrid_sensor_widgets.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xaarlox.task20_microgrid_sensor_widgets.domain.MotionSensor
import com.xaarlox.task20_microgrid_sensor_widgets.domain.Orientation
import com.xaarlox.task20_microgrid_sensor_widgets.domain.Vec3
import com.xaarlox.task20_microgrid_sensor_widgets.ui.components.AppCard
import com.xaarlox.task20_microgrid_sensor_widgets.ui.components.ArcGauge
import com.xaarlox.task20_microgrid_sensor_widgets.ui.components.BubbleLevel
import com.xaarlox.task20_microgrid_sensor_widgets.ui.components.VectorCompass
import com.xaarlox.task20_microgrid_sensor_widgets.ui.components.VectorTrendChart
import com.xaarlox.task20_microgrid_sensor_widgets.ui.components.WidgetSettingsActions
import com.xaarlox.task20_microgrid_sensor_widgets.ui.components.WidgetSettingsPanel
import com.xaarlox.task20_microgrid_sensor_widgets.ui.theme.StatusOk
import com.xaarlox.task20_microgrid_sensor_widgets.ui.theme.StatusOkDark
import com.xaarlox.task20_microgrid_sensor_widgets.ui.theme.advancedScreenBackground
import java.util.Locale

private val Uk: Locale = Locale.forLanguageTag("uk-UA")
private fun f(value: Float, digits: Int = 1) = String.format(Uk, "%.${digits}f", value)

/**
 * Custom Compose components for phone sensors (advanced level):
 * solar tracker / wind turbine orientation panel of the microgrid
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SensorWidgetsScreen(viewModel: SensorWidgetsViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val data = state.data
    val settings = state.settings
    val accelColor = Color(settings.accelColor)
    val gyroColor = Color(settings.gyroColor)
    val compassColor = Color(settings.compassColor)
    val okColor = if (isSystemInDarkTheme()) StatusOkDark else StatusOk

    // Sensors are registered only while the screen is visible
    LifecycleStartEffect(viewModel) {
        viewModel.setForeground(true)
        onStopOrDispose { viewModel.setForeground(false) }
    }

    val actions = WidgetSettingsActions(
        onAccelColor = viewModel::setAccelColor,
        onGyroColor = viewModel::setGyroColor,
        onCompassColor = viewModel::setCompassColor,
        onScale = viewModel::setScale,
        onSize = viewModel::setSize,
        onStrokeWidth = viewModel::setStrokeWidth,
        onSmoothing = viewModel::setSmoothing,
        onStyle = viewModel::setStyle,
        onToggleGrid = viewModel::toggleGrid,
        onToggleSensor = viewModel::toggleSensor,
        onReset = viewModel::resetSettings
    )

    Scaffold(containerColor = advancedScreenBackground()) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 16.dp,
                bottom = innerPadding.calculateBottomPadding() + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Орієнтація СЕС та ВЕУ",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (state.paused) "Пауза" else "Акселерометр + гіроскоп + магнітометр у реальному часі",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalIconButton(onClick = viewModel::togglePause) {
                        Icon(
                            if (state.paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                            contentDescription = if (state.paused) "Продовжити" else "Пауза"
                        )
                    }
                    FilledTonalIconButton(onClick = viewModel::calibrate) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = "Калібрувати гіроскоп")
                    }
                }
            }

            // Main component: the vector compass
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Векторний компас",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Box(contentAlignment = Alignment.Center) {
                            VectorCompass(
                                accel = data.accel,
                                gyro = data.gyro,
                                azimuthDeg = data.azimuthDeg,
                                settings = settings
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Legend("Нахил (акселерометр)", accelColor)
                            Legend("Кутова швидкість (гіроскоп)", gyroColor)
                            Legend("Північ (магнітометр)", compassColor)
                        }
                        Text(
                            buildString {
                                append("Азимут: ")
                                append(data.azimuthDeg?.let {
                                    "${
                                        f(
                                            it,
                                            0
                                        )
                                    }° (${Orientation.directionName(it)})"
                                } ?: "—")
                                append(" · |a| ")
                                append(data.accel?.let { f(it.magnitude, 2) } ?: "—")
                                append(" м/с² · |ω| ")
                                append(data.gyro?.let { f(it.magnitude, 2) } ?: "—")
                                append(" рад/с")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        MissingSensorsHint(state.available)
                    }
                }
            }

            // Solar panel orientation: tilt and index
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Орієнтація сонячної панелі",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Покладіть телефон на панель. Оптимум для Києва: нахил ${
                                f(
                                    Orientation.OPTIMAL_TILT_DEG,
                                    0
                                )
                            }°, азимут 180° (південь).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ArcGauge(
                                value = data.tiltDeg,
                                range = 0f..90f,
                                valueText = data.tiltDeg?.let { "${f(it, 0)}°" } ?: "—",
                                label = "нахил\n(ціль ${f(Orientation.OPTIMAL_TILT_DEG, 0)}°)",
                                color = accelColor,
                                target = Orientation.OPTIMAL_TILT_DEG,
                                strokeWidth = (settings.strokeWidthDp * 3).dp,
                                style = settings.style
                            )
                            ArcGauge(
                                value = data.orientationIndex,
                                range = 0f..100f,
                                valueText = data.orientationIndex?.let { "${f(it, 0)} %" } ?: "—",
                                label = "індекс\nорієнтації",
                                color = compassColor,
                                strokeWidth = (settings.strokeWidthDp * 3).dp,
                                style = settings.style
                            )
                        }
                    }
                }
            }

            // Wind turbine: foundation level and nacelle oscillations
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Вітрова установка",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                BubbleLevel(
                                    ax = data.accel?.x,
                                    ay = data.accel?.y,
                                    color = accelColor,
                                    levelColor = okColor,
                                    sensitivity = settings.scale
                                )
                                Text(
                                    "рівень фундаменту",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            ArcGauge(
                                value = data.gyro?.magnitude,
                                range = 0f..(3f / settings.scale),
                                valueText = data.gyro?.let { f(it.magnitude, 2) } ?: "—",
                                label = "коливання\nгондоли, рад/с",
                                color = gyroColor,
                                strokeWidth = (settings.strokeWidthDp * 3).dp,
                                style = settings.style
                            )
                        }
                    }
                }
            }

            // Trends of the vector components
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Динаміка векторів",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text("Акселерометр", style = MaterialTheme.typography.labelLarge)
                        VectorTrendChart(
                            history = data.accelHistory,
                            color = accelColor,
                            unit = MotionSensor.ACCELEROMETER.unit,
                            strokeWidthDp = settings.strokeWidthDp / 1.5f,
                            style = settings.style,
                            showGrid = settings.showGrid
                        )
                        Text("Гіроскоп", style = MaterialTheme.typography.labelLarge)
                        VectorTrendChart(
                            history = data.gyroHistory,
                            color = gyroColor,
                            unit = MotionSensor.GYROSCOPE.unit,
                            strokeWidthDp = settings.strokeWidthDp / 1.5f,
                            style = settings.style,
                            showGrid = settings.showGrid
                        )
                        VectorReadout("a", data.accel, MotionSensor.ACCELEROMETER.unit)
                        VectorReadout("ω", data.gyro, MotionSensor.GYROSCOPE.unit)
                        VectorReadout("B", data.mag, MotionSensor.MAGNETOMETER.unit)
                    }
                }
            }

            item {
                WidgetSettingsPanel(
                    settings = settings,
                    available = state.available,
                    actions = actions
                )
            }
        }
    }
}

@Composable
private fun Legend(text: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("●", color = color, style = MaterialTheme.typography.labelLarge)
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun VectorReadout(symbol: String, vector: Vec3?, unit: String) {
    Text(
        if (vector == null) "$symbol: немає даних"
        else "$symbol = (${f(vector.x, 2)}; ${f(vector.y, 2)}; ${f(vector.z, 2)}) $unit",
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Medium
    )
}

@Composable
private fun MissingSensorsHint(available: Set<MotionSensor>) {
    val missing = MotionSensor.entries.filter { it !in available }
    if (missing.isEmpty()) return
    Text(
        "Немає на пристрої: ${missing.joinToString { it.title }}. В емуляторі: Extended Controls → Virtual sensors.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error
    )
}