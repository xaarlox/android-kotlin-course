package com.xaarlox.task17_microgrid_sensors.ui

import com.xaarlox.task17_microgrid_sensors.domain.ChannelRow
import com.xaarlox.task17_microgrid_sensors.domain.PanelCriteria
import com.xaarlox.task17_microgrid_sensors.domain.SensorChannel
import com.xaarlox.task17_microgrid_sensors.domain.ThresholdEvent
import com.xaarlox.task17_microgrid_sensors.domain.ValueZone

enum class ViewMode(val title: String) {
    CARDS("Картки з графіками"),
    TABLE("Таблиця")
}

/** The whole state of the monitoring panel — the screen only draws it */
data class SensorPanelUiState(
    /** All channels (for the sensor selector), in a fixed order */
    val rows: List<ChannelRow> = emptyList(),
    /** Monitored channels after filtering and sorting */
    val visible: List<ChannelRow> = emptyList(),
    val criteria: PanelCriteria = PanelCriteria(),
    val viewMode: ViewMode = ViewMode.CARDS,
    val events: List<ThresholdEvent> = emptyList(),
    val hardwareNames: Map<SensorChannel, String> = emptyMap(),
    val paused: Boolean = false
) {
    val monitored: List<ChannelRow> get() = rows.filter { it.enabled && it.available }
    val activeAlerts: List<ChannelRow> get() = monitored.filter { it.zone == ValueZone.ALERT }
    val unavailableCount: Int get() = rows.count { !it.available }
}