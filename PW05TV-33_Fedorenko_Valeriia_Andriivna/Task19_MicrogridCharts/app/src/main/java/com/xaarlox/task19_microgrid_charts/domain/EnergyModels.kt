package com.xaarlox.task19_microgrid_charts.domain

import java.time.LocalDateTime

/** Consumer zones of the microgrid (variant 19 — microgrid with renewable sources) */
enum class EnergyZone(val title: String) {
    RESIDENTIAL("Житловий блок"),
    OFFICE("Лабораторія та офіс"),
    LIGHTING("Вуличне освітлення"),
    EV_CHARGING("Зарядка електромобілів")
}

/** Metering of one hour: consumption by zones and generation of renewable sources, kWh */
data class HourlyRecord(
    val start: LocalDateTime,
    val consumption: Map<EnergyZone, Double>,
    val solarKwh: Double,
    val windKwh: Double
) {
    val totalConsumption: Double get() = consumption.values.sum()
    val totalGeneration: Double get() = solarKwh + windKwh
}

/** What exactly the charts show */
enum class EnergyMetric(val title: String, val shortTitle: String) {
    CONSUMPTION("Споживання мікромережі", "Споживання"),
    GENERATION("Генерація ВДЕ (СЕС + ВЕУ)", "Генерація ВДЕ"),
    SOLAR("Генерація сонячної станції", "СЕС"),
    WIND("Генерація вітрової установки", "ВЕУ"),
    BALANCE("Баланс: генерація − споживання", "Баланс");

    fun valueOf(record: HourlyRecord): Double = when (this) {
        CONSUMPTION -> record.totalConsumption
        GENERATION -> record.totalGeneration
        SOLAR -> record.solarKwh
        WIND -> record.windKwh
        BALANCE -> record.totalGeneration - record.totalConsumption
    }
}

/** Time interval of the charts; the bucket size keeps the number of points readable (24–42) */
enum class TimeInterval(val title: String, val hours: Int, val bucketHours: Int) {
    DAY("24 години", hours = 24, bucketHours = 1),
    WEEK("7 днів", hours = 7 * 24, bucketHours = 4),
    MONTH("30 днів", hours = 30 * 24, bucketHours = 24)
}

/** One point of the chart (the same object is used by the line and by the bar chart) */
data class ChartPoint(
    val start: LocalDateTime,
    /** Short label for the X axis */
    val label: String,
    /** Full label for the tooltip */
    val longLabel: String,
    val value: Double
)

/** Additional indicators of the shown period */
data class SeriesStats(
    val total: Double,
    val average: Double,
    val peakIndex: Int,
    val minIndex: Int,
    /** Change of the total compared to the previous period of the same length, % (null — no data) */
    val changePercent: Double?,
    /** Share of consumption covered by renewable sources in the period, % */
    val selfSufficiencyPercent: Double?
)

data class ZoneShare(val zone: EnergyZone, val kwh: Double, val share: Double)

data class EnergySeries(
    val metric: EnergyMetric,
    val interval: TimeInterval,
    val points: List<ChartPoint>,
    val stats: SeriesStats?,
    val zones: List<ZoneShare>
)