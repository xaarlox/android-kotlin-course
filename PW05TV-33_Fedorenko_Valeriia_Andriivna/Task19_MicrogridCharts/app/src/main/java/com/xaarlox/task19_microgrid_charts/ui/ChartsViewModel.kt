package com.xaarlox.task19_microgrid_charts.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xaarlox.task19_microgrid_charts.data.EnergyRepository
import com.xaarlox.task19_microgrid_charts.domain.ChartViewport
import com.xaarlox.task19_microgrid_charts.domain.EnergyMetric
import com.xaarlox.task19_microgrid_charts.domain.EnergySeries
import com.xaarlox.task19_microgrid_charts.domain.EnergyZone
import com.xaarlox.task19_microgrid_charts.domain.TimeInterval
import com.xaarlox.task19_microgrid_charts.domain.buildSeries
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ChartLayout(val title: String) {
    SPLIT("Лінійний + стовпчиковий"),
    COMBINED("Суміщений графік")
}

/** Display settings chosen by the user */
data class ChartSettings(
    val metric: EnergyMetric = EnergyMetric.CONSUMPTION,
    val interval: TimeInterval = TimeInterval.DAY,
    val layout: ChartLayout = ChartLayout.SPLIT,
    val showAverage: Boolean = true,
    val showPeak: Boolean = true,
    /** Real-time mode with accelerated time (1 hour every 2 s) */
    val live: Boolean = false
)

data class ChartsUiState(
    val settings: ChartSettings = ChartSettings(),
    val series: EnergySeries? = null,
    val viewport: ChartViewport = ChartViewport(),
    val selectedIndex: Int? = null,
    val selectedZone: EnergyZone? = null
)

/**
 * Chart state. Data path: EnergyRepository.records (StateFlow) → buildSeries (aggregation, on Dispatchers.Default)
 * → combine with the viewport and selection → uiState → Canvas redraws.
 * The viewport is common for both charts, so zooming one chart zooms the other
 */
class ChartsViewModel : ViewModel() {

    private val repository = EnergyRepository()

    private val settings = MutableStateFlow(ChartSettings())
    private val viewport = MutableStateFlow(ChartViewport())
    private val selectedIndex = MutableStateFlow<Int?>(null)
    private val selectedZone = MutableStateFlow<EnergyZone?>(null)

    /**
     * Aggregation is recalculated only when the data or the metric/interval change —
     * not on every frame of a pinch gesture
     */
    private val series: StateFlow<EnergySeries?> = combine(
        repository.records,
        settings.map { it.metric to it.interval }.distinctUntilChanged()
    ) { records, (metric, interval) -> buildSeries(records, metric, interval) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        // Real-time mode: while it is on, a new hour of metering arrives every 2 seconds.
        // collectLatest cancels the loop as soon as the user turns the mode off
        viewModelScope.launch {
            settings.map { it.live }.distinctUntilChanged().collectLatest { live ->
                while (live) {
                    delay(LIVE_PERIOD_MS)
                    repository.appendNextHour()
                }
            }
        }
    }

    val uiState: StateFlow<ChartsUiState> = combine(
        settings, series, viewport, selectedIndex, selectedZone
    ) { s, data, vp, index, zone ->
        ChartsUiState(
            settings = s,
            series = data,
            viewport = vp,
            selectedIndex = index?.takeIf { data != null && it in data.points.indices },
            selectedZone = zone
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChartsUiState())

    fun setMetric(metric: EnergyMetric) {
        settings.update { it.copy(metric = metric) }
        resetView()
    }

    fun setInterval(interval: TimeInterval) {
        settings.update { it.copy(interval = interval) }
        resetView()
    }

    fun setLayout(layout: ChartLayout) = settings.update { it.copy(layout = layout) }

    fun toggleAverage() = settings.update { it.copy(showAverage = !it.showAverage) }

    fun togglePeak() = settings.update { it.copy(showPeak = !it.showPeak) }

    fun setLive(live: Boolean) = settings.update { it.copy(live = live) }

    /** Pinch / pan gesture: [anchor] and [pan] are shares of the plot width */
    fun onTransform(anchor: Float, pan: Float, zoom: Float) {
        val count = series.value?.points?.size ?: return
        viewport.update {
            it.zoomedBy(zoom, anchor, ChartViewport.maxZoomFor(count)).pannedBy(pan)
        }
    }

    fun zoomIn() = zoomBy(ZOOM_STEP)

    fun zoomOut() = zoomBy(1f / ZOOM_STEP)

    fun resetZoom() {
        viewport.value = ChartViewport()
    }

    private fun zoomBy(factor: Float) {
        val count = series.value?.points?.size ?: return
        viewport.update {
            it.zoomedBy(
                factor,
                anchor = 0.5f,
                maxZoom = ChartViewport.maxZoomFor(count)
            )
        }
    }

    /** Tap on the chart: shows the tooltip of the nearest point (a second tap on it hides the tooltip) */
    fun selectAt(xFraction: Float) {
        val count = series.value?.points?.size ?: return
        val index = viewport.value.indexAt(xFraction, count)
        selectedIndex.update { if (it == index) null else index }
    }

    fun clearSelection() {
        selectedIndex.value = null
    }

    fun selectZone(zone: EnergyZone) = selectedZone.update { if (it == zone) null else zone }

    private fun resetView() {
        viewport.value = ChartViewport()
        selectedIndex.value = null
    }

    private companion object {
        const val LIVE_PERIOD_MS = 2_000L
        const val ZOOM_STEP = 1.5f
    }
}