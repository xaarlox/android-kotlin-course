package com.xaarlox.task17_microgrid_sensors.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xaarlox.task17_microgrid_sensors.ui.components.AlertBanner
import com.xaarlox.task17_microgrid_sensors.ui.components.AppCard
import com.xaarlox.task17_microgrid_sensors.ui.components.ChannelCard
import com.xaarlox.task17_microgrid_sensors.ui.components.EventLog
import com.xaarlox.task17_microgrid_sensors.ui.components.FilterSortPanel
import com.xaarlox.task17_microgrid_sensors.ui.components.ReadingsTable
import com.xaarlox.task17_microgrid_sensors.ui.components.SensorSelector
import com.xaarlox.task17_microgrid_sensors.ui.components.formatThreshold
import com.xaarlox.task17_microgrid_sensors.ui.components.formatValue
import com.xaarlox.task17_microgrid_sensors.ui.theme.advancedScreenBackground
import kotlinx.coroutines.flow.collectLatest

/** Interactive panel for monitoring phone sensors as microgrid channels (advanced level) */
@Composable
fun SensorPanelScreen(viewModel: SensorPanelViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // Sensors work only while the screen is visible: ON_START registers them, ON_STOP unregisters them
    LifecycleStartEffect(viewModel) {
        viewModel.setForeground(true)
        onStopOrDispose { viewModel.setForeground(false) }
    }

    // In-app notification about crossing a threshold. collectLatest: a new alarm replaces the old Snackbar
    LaunchedEffect(viewModel) {
        viewModel.alerts.collectLatest { event ->
            snackbarHostState.showSnackbar(
                message = "Тривога: ${event.channel.microgridRole} — ${
                    formatValue(
                        event.value,
                        event.channel
                    )
                } " +
                        "(поріг ${formatThreshold(event.threshold, event.channel)})",
                withDismissAction = true
            )
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = advancedScreenBackground()
    ) { innerPadding ->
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
                PanelHeader(
                    paused = state.paused,
                    monitored = state.monitored.size,
                    onTogglePause = viewModel::togglePause,
                    onReset = viewModel::resetStatistics
                )
            }
            if (state.activeAlerts.isNotEmpty()) {
                item { AlertBanner(state.activeAlerts) }
            }
            item { SensorSelector(state.rows, onToggle = viewModel::toggleChannel) }
            item {
                FilterSortPanel(
                    criteria = state.criteria,
                    viewMode = state.viewMode,
                    shown = state.visible.size,
                    total = state.monitored.size,
                    onToggleCategory = viewModel::toggleCategory,
                    onToggleZone = viewModel::toggleZone,
                    onSort = viewModel::setSort,
                    onViewMode = viewModel::setViewMode,
                    onClear = viewModel::clearFilters
                )
            }
            when {
                state.monitored.isEmpty() -> item { EmptyState("Оберіть хоча б один доступний сенсор.") }
                state.visible.isEmpty() -> item { EmptyState("Жоден канал не відповідає обраним фільтрам.") }
                state.viewMode == ViewMode.TABLE -> item { ReadingsTable(state.visible) }
                else -> items(state.visible, key = { it.channel.name }) { row ->
                    ChannelCard(
                        row = row,
                        hardwareName = state.hardwareNames[row.channel],
                        onThresholdChange = { viewModel.setThreshold(row.channel, it) },
                        onThresholdReset = { viewModel.resetThreshold(row.channel) },
                        // Smooth movement of cards when the sorting changes the order
                        modifier = Modifier.animateItem()
                    )
                }
            }
            item { EventLog(state.events) }
        }
    }
}

@Composable
private fun PanelHeader(
    paused: Boolean,
    monitored: Int,
    onTogglePause: () -> Unit,
    onReset: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                "Моніторинг сенсорів мікромережі",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (paused) "Пауза — сенсори відключені" else "Активних каналів: $monitored · оновлення в реальному часі",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FilledTonalIconButton(onClick = onTogglePause) {
            Icon(
                if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                contentDescription = if (paused) "Продовжити" else "Пауза"
            )
        }
        FilledTonalIconButton(onClick = onReset) {
            Icon(Icons.Filled.RestartAlt, contentDescription = "Скинути статистику")
        }
    }
}

@Composable
private fun EmptyState(text: String) {
    AppCard(Modifier.fillMaxWidth()) {
        Text(
            text,
            modifier = Modifier.padding(24.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}