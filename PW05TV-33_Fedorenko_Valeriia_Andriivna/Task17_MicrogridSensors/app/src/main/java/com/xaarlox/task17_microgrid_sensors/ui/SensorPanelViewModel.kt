package com.xaarlox.task17_microgrid_sensors.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xaarlox.task17_microgrid_sensors.data.RawReading
import com.xaarlox.task17_microgrid_sensors.data.SensorDataSource
import com.xaarlox.task17_microgrid_sensors.domain.ChannelRow
import com.xaarlox.task17_microgrid_sensors.domain.ChannelStats
import com.xaarlox.task17_microgrid_sensors.domain.PanelCriteria
import com.xaarlox.task17_microgrid_sensors.domain.ReadingCheck
import com.xaarlox.task17_microgrid_sensors.domain.SensorCategory
import com.xaarlox.task17_microgrid_sensors.domain.SensorChannel
import com.xaarlox.task17_microgrid_sensors.domain.SortMode
import com.xaarlox.task17_microgrid_sensors.domain.ThresholdEvent
import com.xaarlox.task17_microgrid_sensors.domain.ValueZone
import com.xaarlox.task17_microgrid_sensors.domain.applyCriteria
import com.xaarlox.task17_microgrid_sensors.domain.isAlarm
import com.xaarlox.task17_microgrid_sensors.domain.smooth
import com.xaarlox.task17_microgrid_sensors.domain.validate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The ViewModel of the monitoring panel.
 *
 * Data path: SensorManager → callbackFlow (data layer) → validation + smoothing → [stats] (MutableStateFlow)
 * → combine with the user's settings → [uiState] (StateFlow) → Compose redraws only what changed.
 * This is the "reactive" UI: the screen never asks for data, it only subscribes to the state
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SensorPanelViewModel(application: Application) : AndroidViewModel(application) {

    private val source = SensorDataSource(application)

    /** The set of sensors does not change while the app runs, so it is read once */
    private val available: Map<SensorChannel, Boolean> =
        SensorChannel.entries.associateWith { source.isAvailable(it) }
    private val hardwareNames: Map<SensorChannel, String> =
        SensorChannel.entries.mapNotNull { ch -> source.hardwareName(ch)?.let { ch to it } }.toMap()

    private val enabled = MutableStateFlow(available.filterValues { it }.keys)
    private val thresholds =
        MutableStateFlow(SensorChannel.entries.associateWith { it.defaultThreshold })
    private val criteria = MutableStateFlow(PanelCriteria())
    private val viewMode = MutableStateFlow(ViewMode.CARDS)
    private val paused = MutableStateFlow(false)

    /** true while the screen is visible (set from the UI via LifecycleStartEffect) */
    private val foreground = MutableStateFlow(false)

    private val stats = MutableStateFlow<Map<SensorChannel, ChannelStats>>(emptyMap())
    private val events = MutableStateFlow<List<ThresholdEvent>>(emptyList())
    private val alarmState = mutableMapOf<SensorChannel, Boolean>()
    private var nextEventId = 0L

    /** One-off in-app notifications about crossing a threshold (shown as a Snackbar) */
    private val _alerts = MutableSharedFlow<ThresholdEvent>(extraBufferCapacity = 8)
    val alerts: SharedFlow<ThresholdEvent> = _alerts.asSharedFlow()

    init {
        viewModelScope.launch {
            // The set of channels that should be listened to right now.
            // Sensors are registered only for enabled channels, only when the screen is visible and not paused
            combine(enabled, paused, foreground) { set, isPaused, isVisible ->
                if (isPaused || !isVisible) emptySet() else set
            }
                .distinctUntilChanged()
                // flatMapLatest cancels the previous merge → awaitClose unregisters the old listeners
                .flatMapLatest { set -> set.map { source.readings(it) }.merge() }
                .collect { onReading(it) }
        }
    }

    val uiState: StateFlow<SensorPanelUiState> = combine(
        // Sensors can send dozens of events per second — the UI does not need more than ~5 frames of numbers
        stats.sample(UI_REFRESH_MS).onStart { emit(stats.value) },
        enabled,
        thresholds,
        combine(criteria, viewMode, paused) { c, m, p -> Triple(c, m, p) },
        events
    ) { statsMap, enabledSet, thresholdMap, (crit, mode, isPaused), log ->
        val rows = SensorChannel.entries.map { channel ->
            ChannelRow(
                channel = channel,
                available = available.getValue(channel),
                enabled = channel in enabledSet,
                stats = statsMap[channel] ?: ChannelStats(),
                threshold = thresholdMap.getValue(channel)
            )
        }
        SensorPanelUiState(
            rows = rows,
            visible = rows.applyCriteria(crit),
            criteria = crit,
            viewMode = mode,
            events = log,
            hardwareNames = hardwareNames,
            paused = isPaused
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SensorPanelUiState()
    )

    /** One sensor event: validation → smoothing → statistics → threshold check */
    private fun onReading(reading: RawReading) {
        val channel = reading.channel
        val previous = stats.value[channel] ?: ChannelStats()
        val updated = when (val check = channel.validate(reading.values)) {
            is ReadingCheck.Valid -> previous.accept(
                value = smooth(previous.current, check.value, channel.smoothing),
                timestampMs = reading.timestampMs
            )

            is ReadingCheck.Rejected -> previous.reject()
        }
        stats.update { it + (channel to updated) }
        updated.current?.let { checkThreshold(channel, it, reading.timestampMs) }
    }

    /** Logs only transitions "normal → alarm" and "alarm → normal", not every reading */
    private fun checkThreshold(channel: SensorChannel, value: Float, timestampMs: Long) {
        val threshold = thresholds.value.getValue(channel)
        val alarm = isAlarm(value, threshold, channel.direction)
        if (alarm == (alarmState[channel] ?: false)) return
        alarmState[channel] = alarm

        val event = ThresholdEvent(
            id = nextEventId++,
            channel = channel,
            value = value,
            threshold = threshold,
            raised = alarm,
            timestampMs = timestampMs
        )
        events.update { (listOf(event) + it).take(MAX_EVENTS) }
        if (alarm) _alerts.tryEmit(event)
    }

    fun setForeground(visible: Boolean) {
        foreground.value = visible
    }

    fun toggleChannel(channel: SensorChannel) {
        if (available[channel] != true) return
        enabled.update { if (channel in it) it - channel else it + channel }
        // A disabled channel must not stay "in alarm" in the log logic
        if (channel !in enabled.value) alarmState.remove(channel)
    }

    fun setThreshold(channel: SensorChannel, value: Float) {
        val range = channel.thresholdRange
        thresholds.update { it + (channel to value.coerceIn(range.start, range.endInclusive)) }
    }

    fun resetThreshold(channel: SensorChannel) = setThreshold(channel, channel.defaultThreshold)

    fun toggleCategory(category: SensorCategory) = criteria.update {
        it.copy(categories = it.categories.toggle(category))
    }

    fun toggleZone(zone: ValueZone) = criteria.update { it.copy(zones = it.zones.toggle(zone)) }

    fun setSort(sort: SortMode) = criteria.update { it.copy(sort = sort) }

    fun clearFilters() = criteria.update { it.copy(categories = emptySet(), zones = emptySet()) }

    fun setViewMode(mode: ViewMode) {
        viewMode.value = mode
    }

    fun togglePause() = paused.update { !it }

    fun resetStatistics() {
        stats.value = emptyMap()
        events.value = emptyList()
        alarmState.clear()
    }

    private fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item

    private companion object {
        const val UI_REFRESH_MS = 200L
        const val MAX_EVENTS = 30
    }
}