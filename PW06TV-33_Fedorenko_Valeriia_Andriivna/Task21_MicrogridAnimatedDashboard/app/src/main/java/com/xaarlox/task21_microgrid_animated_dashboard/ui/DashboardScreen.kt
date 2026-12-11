package com.xaarlox.task21_microgrid_animated_dashboard.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xaarlox.task21_microgrid_animated_dashboard.domain.MicrogridConfig
import com.xaarlox.task21_microgrid_animated_dashboard.domain.MotionSensor
import com.xaarlox.task21_microgrid_animated_dashboard.domain.ScaleMode
import com.xaarlox.task21_microgrid_animated_dashboard.ui.components.AppCard
import com.xaarlox.task21_microgrid_animated_dashboard.ui.components.BatteryTank
import com.xaarlox.task21_microgrid_animated_dashboard.ui.components.EnergyFlowDiagram
import com.xaarlox.task21_microgrid_animated_dashboard.ui.components.FlowNode
import com.xaarlox.task21_microgrid_animated_dashboard.ui.components.PanelControls
import com.xaarlox.task21_microgrid_animated_dashboard.ui.components.PvHeroCard
import com.xaarlox.task21_microgrid_animated_dashboard.ui.components.SettingsSheet
import com.xaarlox.task21_microgrid_animated_dashboard.ui.components.SkyDome
import com.xaarlox.task21_microgrid_animated_dashboard.ui.components.TimeControls
import com.xaarlox.task21_microgrid_animated_dashboard.ui.components.VectorTrendChart
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.advancedScreenBackground

/**
 * Animated microgrid dashboard driven by phone sensors (advanced level, task 21).
 *
 * One StateFlow (DashboardViewModel.uiState) feeds all components, and each component animates
 * its own part of the state; therefore every animation stays in sync with the others:
 * tilting the phone moves the sky marker, changes PV power, the line widths and particle speeds
 * in the flow diagram, the battery waves and the operating mode color at the same time
 */
@Composable
fun DashboardScreen(viewModel: DashboardViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedNodeName by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedNode =
        selectedNodeName?.let { name -> FlowNode.entries.firstOrNull { it.name == name } }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val config = MicrogridConfig()

    val palette = state.settings.palette
    val axisColors = Triple(Color(palette.x), Color(palette.y), Color(palette.z))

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
                            "Мікрогрід: динамічний дашборд",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            sensorsLine(viewModel.availableSensors),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalIconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Filled.Tune, contentDescription = "Налаштування компонентів")
                    }
                }
            }

            item { PvHeroCard(state) }

            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "Небесна сфера: сонце і нормаль панелі",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(8.dp))
                        SkyDome(
                            sun = state.sun,
                            panel = state.panel,
                            latitudeDeg = config.latitudeDeg,
                            dayOfYear = state.clock.dayOfYear,
                            interactive = state.control.manualMode,
                            onAim = { tilt, az -> viewModel.setManualAngles(tilt, az) }
                        )
                        PanelControls(
                            control = state.control,
                            canUseSensors = viewModel.canUseSensors,
                            onManualMode = viewModel::setManualMode,
                            onAngles = viewModel::setManualAngles,
                            onFreeze = viewModel::freezeCurrentOrientation
                        )
                    }
                }
            }

            item {
                AppCard(Modifier.fillMaxWidth()) {
                    TimeControls(
                        clock = state.clock,
                        weather = state.weather,
                        onTogglePlay = viewModel::togglePlay,
                        onSpeed = viewModel::setSpeed,
                        onHour = viewModel::setHour,
                        onDay = viewModel::setDayOfYear,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier
                        .padding(16.dp)
                        .animateContentSize()) {
                        Text(
                            "Енергопотоки (натисніть на вузол)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(8.dp))
                        EnergyFlowDiagram(
                            snapshot = state,
                            selected = selectedNode,
                            onSelect = { selectedNodeName = it?.name },
                            animate = state.settings.flowAnimation,
                            config = config
                        )
                    }
                }
            }

            item {
                AppCard(Modifier.fillMaxWidth()) {
                    BatteryTank(state.flows, Modifier.padding(16.dp), config)
                }
            }

            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier
                        .padding(16.dp)
                        .animateContentSize()) {
                        Text(
                            "Вектори сенсорів",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Зведення пальців — масштаб, подвійний дотик — авто",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AnimatedVisibility(state.settings.showAccel) {
                            VectorTrendChart(
                                title = "Акселерометр",
                                unit = "м/с²",
                                history = state.accelHistory,
                                current = state.accel,
                                scale = state.chartAccelScale(),
                                colors = axisColors,
                                onZoom = viewModel::zoomCharts,
                                onResetScale = { viewModel.updateSettings { it.copy(scaleMode = ScaleMode.AUTO) } },
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }
                        AnimatedVisibility(state.settings.showGyro) {
                            VectorTrendChart(
                                title = "Гіроскоп",
                                unit = "рад/с",
                                history = state.gyroHistory,
                                current = state.gyro,
                                scale = state.chartGyroScale(),
                                colors = axisColors,
                                onZoom = viewModel::zoomCharts,
                                onResetScale = { viewModel.updateSettings { it.copy(scaleMode = ScaleMode.AUTO) } },
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsSheet(
            settings = state.settings,
            onChange = viewModel::updateSettings,
            onReset = viewModel::resetSettings,
            onDismiss = { showSettings = false }
        )
    }
}

private fun sensorsLine(available: Set<MotionSensor>): String =
    if (available.isEmpty()) "Сенсори недоступні — ручний режим"
    else "Сенсори: " + available.joinToString { it.title.lowercase() }