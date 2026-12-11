package com.xaarlox.task26_microgrid_resource_monitor.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xaarlox.task26_microgrid_resource_monitor.data.PreferencesRepository
import com.xaarlox.task26_microgrid_resource_monitor.data.ResourceMonitor
import com.xaarlox.task26_microgrid_resource_monitor.domain.History
import com.xaarlox.task26_microgrid_resource_monitor.domain.Level
import com.xaarlox.task26_microgrid_resource_monitor.domain.ResourceSnapshot
import com.xaarlox.task26_microgrid_resource_monitor.domain.Thresholds
import com.xaarlox.task26_microgrid_resource_monitor.domain.UiPreferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** Rolling histories for the charts */
data class Histories(
    val cpu: List<Float> = emptyList(),
    val memory: List<Float> = emptyList(),
    val heap: List<Float> = emptyList(),
    val battery: List<Float> = emptyList(),
    val temperature: List<Float> = emptyList(),
    val rx: List<Float> = emptyList(),
    val tx: List<Float> = emptyList()
)

data class MonitorUiState(
    val snapshot: ResourceSnapshot? = null,
    val histories: Histories = Histories(),
    val overall: Level = Level.UNKNOWN,
    val samples: Int = 0
)

/**
 * Subscribes to ResourceMonitor only while the screen is visible (WhileSubscribed) and only while
 * not paused; the sampling interval comes from the saved preferences and can be changed on the fly
 * (flatMapLatest restarts the polling loop with the new interval)
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MonitorViewModel(application: Application) : AndroidViewModel(application) {

    private val monitor = ResourceMonitor(application)
    private val prefsRepository = PreferencesRepository(application)
    val preferences: StateFlow<UiPreferences> = prefsRepository.preferences

    private val _paused = MutableStateFlow(false)
    val paused: StateFlow<Boolean> = _paused.asStateFlow()

    private val state = MutableStateFlow(MonitorUiState())

    private val cpu = History(HISTORY)
    private val memory = History(HISTORY)
    private val heap = History(HISTORY)
    private val battery = History(HISTORY)
    private val temperature = History(HISTORY)
    private val rx = History(HISTORY)
    private val tx = History(HISTORY)

    val uiState: StateFlow<MonitorUiState> =
        combine(
            preferences.map { it.interval }.distinctUntilChanged(),
            _paused
        ) { interval, isPaused -> interval to isPaused }
            .flatMapLatest { (interval, isPaused) ->
                if (isPaused) emptyFlow() else monitor.snapshots(interval.millis)
            }
            .map { snapshot -> append(snapshot) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonitorUiState())

    /** Paused state keeps the last values on screen (the flow simply stops emitting) */
    fun togglePause() = _paused.update { !it }

    fun updatePreferences(transform: (UiPreferences) -> UiPreferences) =
        prefsRepository.update(transform)

    fun clearHistory() {
        listOf(cpu, memory, heap, battery, temperature, rx, tx).forEach { it.clear() }
        state.update { it.copy(histories = Histories(), samples = 0) }
    }

    private fun append(s: ResourceSnapshot): MonitorUiState {
        s.cpu.appUsagePercent?.let { cpu.add(it.toFloat()) }
        memory.add(s.memory.usedPercent.toFloat())
        heap.add(s.memory.heapPercent.toFloat())
        s.battery.levelPercent?.let { battery.add(it.toFloat()) }
        s.battery.temperatureC?.let { temperature.add(it.toFloat()) }
        s.network.rxBytesPerSec?.let { rx.add(it.toFloat()) }
        s.network.txBytesPerSec?.let { tx.add(it.toFloat()) }
        val next = MonitorUiState(
            snapshot = s,
            histories = Histories(
                cpu.snapshot(), memory.snapshot(), heap.snapshot(), battery.snapshot(),
                temperature.snapshot(), rx.snapshot(), tx.snapshot()
            ),
            overall = Thresholds.overall(s),
            samples = state.value.samples + 1
        )
        state.value = next
        return next
    }

    companion object {
        const val HISTORY = 90
    }
}