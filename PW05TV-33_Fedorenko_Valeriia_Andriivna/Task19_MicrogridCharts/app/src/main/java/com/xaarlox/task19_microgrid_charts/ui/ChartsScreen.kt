package com.xaarlox.task19_microgrid_charts.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xaarlox.task19_microgrid_charts.domain.EnergyMetric
import com.xaarlox.task19_microgrid_charts.domain.TimeInterval
import com.xaarlox.task19_microgrid_charts.ui.components.AppCard
import com.xaarlox.task19_microgrid_charts.ui.components.ChartCard
import com.xaarlox.task19_microgrid_charts.ui.components.ChartStyle
import com.xaarlox.task19_microgrid_charts.ui.components.EnergyChart
import com.xaarlox.task19_microgrid_charts.ui.components.SectionTitle
import com.xaarlox.task19_microgrid_charts.ui.components.StatsCard
import com.xaarlox.task19_microgrid_charts.ui.components.ZoneComparisonCard
import com.xaarlox.task19_microgrid_charts.ui.components.metricColor
import com.xaarlox.task19_microgrid_charts.ui.components.peakColor
import com.xaarlox.task19_microgrid_charts.ui.theme.advancedScreenBackground

/** Visualization of microgrid energy data (advanced level) */
@Composable
fun ChartsScreen(viewModel: ChartsViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = state.settings
    val series = state.series
    val color = metricColor(settings.metric)
    val peak = peakColor()

    // One function draws both charts — they differ only in the visible layers
    @Composable
    fun chart(showLine: Boolean, showBars: Boolean, height: Int) {
        EnergyChart(
            points = series?.points.orEmpty(),
            stats = series?.stats,
            viewport = state.viewport,
            selectedIndex = state.selectedIndex,
            style = ChartStyle(
                showLine = showLine,
                showBars = showBars,
                showAverage = settings.showAverage,
                showPeak = settings.showPeak,
                seriesColor = color,
                peakColor = peak
            ),
            animationKey = settings.metric to settings.interval,
            onTransform = viewModel::onTransform,
            onTap = viewModel::selectAt,
            modifier = Modifier
                .fillMaxWidth()
                .height(height.dp)
        )
    }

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
                Column {
                    Text(
                        "Енергобаланс мікромережі",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Варіант 19 · мікрогрід з відновлюваними джерелами",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                ChartControls(
                    settings = settings,
                    onInterval = viewModel::setInterval,
                    onMetric = viewModel::setMetric,
                    onLayout = viewModel::setLayout,
                    onToggleAverage = viewModel::toggleAverage,
                    onTogglePeak = viewModel::togglePeak,
                    onLive = viewModel::setLive
                )
            }
            if (series != null) {
                item { StatsCard(series) }
                when (settings.layout) {
                    ChartLayout.SPLIT -> {
                        item {
                            ChartCard(
                                title = "Лінійний графік",
                                zoom = state.viewport.zoom,
                                onZoomIn = viewModel::zoomIn,
                                onZoomOut = viewModel::zoomOut,
                                onReset = viewModel::resetZoom
                            ) { chart(showLine = true, showBars = false, height = 220) }
                        }
                        item {
                            ChartCard(
                                title = "Стовпчиковий графік",
                                zoom = state.viewport.zoom,
                                onZoomIn = viewModel::zoomIn,
                                onZoomOut = viewModel::zoomOut,
                                onReset = viewModel::resetZoom
                            ) { chart(showLine = false, showBars = true, height = 220) }
                        }
                    }

                    ChartLayout.COMBINED -> item {
                        ChartCard(
                            title = "Лінія + стовпці",
                            zoom = state.viewport.zoom,
                            onZoomIn = viewModel::zoomIn,
                            onZoomOut = viewModel::zoomOut,
                            onReset = viewModel::resetZoom
                        ) { chart(showLine = true, showBars = true, height = 300) }
                    }
                }
                item {
                    ZoneComparisonCard(
                        zones = series.zones,
                        selected = state.selectedZone,
                        onSelect = viewModel::selectZone
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChartControls(
    settings: ChartSettings,
    onInterval: (TimeInterval) -> Unit,
    onMetric: (EnergyMetric) -> Unit,
    onLayout: (ChartLayout) -> Unit,
    onToggleAverage: () -> Unit,
    onTogglePeak: () -> Unit,
    onLive: (Boolean) -> Unit
) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Параметри відображення")
            Label("Часовий інтервал")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeInterval.entries.forEach { interval ->
                    FilterChip(
                        selected = settings.interval == interval,
                        onClick = { onInterval(interval) },
                        label = { Text(interval.title) }
                    )
                }
            }
            Label("Показник")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EnergyMetric.entries.forEach { metric ->
                    FilterChip(
                        selected = settings.metric == metric,
                        onClick = { onMetric(metric) },
                        label = { Text(metric.shortTitle) }
                    )
                }
            }
            Label("Вигляд")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChartLayout.entries.forEach { layout ->
                    FilterChip(
                        selected = settings.layout == layout,
                        onClick = { onLayout(layout) },
                        label = { Text(layout.title) }
                    )
                }
                FilterChip(
                    selected = settings.showAverage,
                    onClick = onToggleAverage,
                    label = { Text("Середнє") })
                FilterChip(
                    selected = settings.showPeak,
                    onClick = onTogglePeak,
                    label = { Text("Пік") })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Режим реального часу", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Нові дані лічильників надходять кожні 2 с (прискорено: 1 с = 30 хв)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = settings.live, onCheckedChange = onLive)
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}