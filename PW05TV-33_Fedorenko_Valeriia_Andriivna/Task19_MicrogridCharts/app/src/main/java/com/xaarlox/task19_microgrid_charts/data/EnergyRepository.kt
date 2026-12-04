package com.xaarlox.task19_microgrid_charts.data

import com.xaarlox.task19_microgrid_charts.domain.EnergySimulator
import com.xaarlox.task19_microgrid_charts.domain.HourlyRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDateTime

/**
 * Source of energy data of the microgrid. Keeps 60 days of hourly records
 * (30 days are shown + 30 more to compare with the previous period).
 *
 * [records] is a StateFlow: when a new measurement arrives, all subscribed charts are rebuilt automatically
 */
class EnergyRepository(now: LocalDateTime = LocalDateTime.now()) {

    private val simulator = EnergySimulator()

    private val _records = MutableStateFlow(
        simulator.history(now.withMinute(0).withSecond(0).withNano(0).plusHours(1), HISTORY_DAYS)
    )
    val records: StateFlow<List<HourlyRecord>> = _records.asStateFlow()

    /**
     * "Real-time" mode with accelerated time: every call adds the next hour of metering.
     * The window keeps its length, so the oldest hour is removed
     */
    fun appendNextHour() {
        _records.update { list ->
            val next = simulator.next(list.last().start.plusHours(1))
            (list.drop(1) + next)
        }
    }

    private companion object {
        const val HISTORY_DAYS = 60
    }
}