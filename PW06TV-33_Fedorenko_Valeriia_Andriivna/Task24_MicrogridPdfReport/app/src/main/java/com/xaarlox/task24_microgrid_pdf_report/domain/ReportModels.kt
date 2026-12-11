package com.xaarlox.task24_microgrid_pdf_report.domain

/** Report sections the user can switch on and off */
enum class ReportSection(val title: String) {
    SUMMARY("Загальні показники"),
    CHARTS("Графіки генерації та споживання"),
    BALANCE("Енергетичний баланс"),
    DAILY("Добові показники"),
    QUALITY("Якість електроенергії"),
    ALARMS("Журнал подій"),
    READINGS("Ручні показники лічильників"),
    CONCLUSIONS("Висновки та рекомендації")
}

enum class ReportObject(
    val title: String,
    val pvKw: Double,
    val windKw: Double,
    val batteryKwh: Double,
    val baseLoadKw: Double
) {
    MICROGRID("Мікрогрід ТВ-33 (усі об'єкти)", 60.0, 20.0, 100.0, 40.0),
    CAMPUS_A("Корпус А: СЕС-1 + BESS", 60.0, 0.0, 100.0, 35.0),
    WIND_SITE("Майданчик Б: ВЕУ-1", 0.0, 20.0, 0.0, 10.0)
}

/** Meter reading typed in by the user; goes into the report as a table */
data class ManualReading(val name: String, val value: Double, val unit: String)

/** Everything the user enters on the "Report parameters" screen */
data class ReportRequest(
    val title: String = "Звіт про стан мікрогріду",
    val reportObject: ReportObject = ReportObject.MICROGRID,
    val author: String = "",
    val days: Int = 7,
    val endDayEpoch: Long = 0,
    val sections: Set<ReportSection> = ReportSection.entries.toSet(),
    val readings: List<ManualReading> = emptyList(),
    val notes: String = ""
) {
    companion object {
        const val MAX_DAYS = 31
        const val MAX_TITLE = 80
        const val MAX_NOTES = 2_000
    }
}

/** Validation of the request before the (relatively expensive) generation starts */
object ReportRequestValidator {
    fun validate(r: ReportRequest): List<String> = buildList {
        if (r.title.isBlank()) add("Вкажіть назву звіту")
        if (r.title.length > ReportRequest.MAX_TITLE) add("Назва довша за ${ReportRequest.MAX_TITLE} символів")
        if (r.author.isBlank()) add("Вкажіть виконавця")
        if (r.days !in 1..ReportRequest.MAX_DAYS) add("Період має бути від 1 до ${ReportRequest.MAX_DAYS} днів")
        if (r.sections.isEmpty()) add("Оберіть хоча б один розділ")
        if (r.notes.length > ReportRequest.MAX_NOTES) add("Примітки довші за ${ReportRequest.MAX_NOTES} символів")
        if (ReportSection.READINGS in r.sections && r.readings.isEmpty()) add("Додайте показники або вимкніть розділ «${ReportSection.READINGS.title}»")
    }

    /** Validation of one manual reading row typed in the form */
    fun parseReading(name: String, value: String, unit: String): Result<ManualReading> {
        val v = value.trim().replace(',', '.').toDoubleOrNull()
        return when {
            name.isBlank() -> Result.failure(IllegalArgumentException("Вкажіть назву показника"))
            name.length > 60 -> Result.failure(IllegalArgumentException("Назва довша за 60 символів"))
            v == null || !v.isFinite() -> Result.failure(IllegalArgumentException("Значення має бути числом"))
            unit.length > 12 -> Result.failure(IllegalArgumentException("Одиниця довша за 12 символів"))
            else -> Result.success(ManualReading(name.trim(), v, unit.trim()))
        }
    }
}

/** One hour of microgrid operation */
data class HourPoint(
    val time: Long,
    val pvKw: Double,
    val windKw: Double,
    val loadKw: Double,
    val batteryKw: Double,
    val gridKw: Double,
    val socPercent: Double,
    val voltageV: Double,
    val frequencyHz: Double
)

enum class EventType(val title: String) {
    LOW_SOC("Низький заряд BESS"),
    VOLTAGE("Відхилення напруги > 10 %"),
    FREQUENCY("Відхилення частоти > 0,2 Гц"),
    GRID_LIMIT("Перевищення ліміту імпорту")
}

data class ReportEvent(
    val start: Long,
    val end: Long,
    val type: EventType,
    val extremeValue: Double
)

data class DayRow(
    val dayStart: Long,
    val pvKwh: Double,
    val windKwh: Double,
    val loadKwh: Double,
    val importKwh: Double,
    val exportKwh: Double,
    val avgSoc: Double
)

data class QualityStats(
    val voltageMin: Double, val voltageMax: Double, val voltageAvg: Double,
    val frequencyMin: Double, val frequencyMax: Double, val frequencyAvg: Double,
    val voltageViolationsHours: Int, val frequencyViolationsHours: Int
)

/** Data prepared for the PDF; computed once, then laid out */
data class ReportContent(
    val request: ReportRequest,
    val generatedAt: Long,
    val periodStart: Long,
    val periodEnd: Long,
    val hours: List<HourPoint>,
    val days: List<DayRow>,
    val events: List<ReportEvent>,
    val quality: QualityStats,
    val totals: DayRow,
    val selfSufficiencyPercent: Double,
    val selfConsumptionPercent: Double,
    val co2AvoidedKg: Double,
    val peakLoadKw: Double,
    val peakGenerationKw: Double,
    val recommendations: List<String>
)