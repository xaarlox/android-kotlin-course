package com.xaarlox.task22_microgrid_csv_json.domain

/** Microgrid element that produced or consumed the energy */
enum class SourceType(val title: String, val shortTitle: String) {
    SOLAR("Сонячна електростанція", "СЕС"),
    WIND("Вітрова установка", "ВЕУ"),
    BATTERY("Накопичувач", "BESS"),
    GRID("Зовнішня мережа", "Мережа"),
    LOAD("Навантаження", "Спож.");

    companion object {
        /** Accepts both the enum name ("SOLAR") and the short Ukrainian title ("СЕС") */
        fun parse(value: String): SourceType? {
            val v = value.trim()
            return entries.firstOrNull {
                it.name.equals(
                    v,
                    ignoreCase = true
                ) || it.shortTitle.equals(v, ignoreCase = true)
            }
        }
    }
}

enum class RecordStatus(val title: String) {
    NORMAL("Норма"),
    WARNING("Попередження"),
    FAULT("Аварія"),
    MAINTENANCE("Обслуговування");

    companion object {
        fun parse(value: String): RecordStatus? {
            val v = value.trim()
            return entries.firstOrNull {
                it.name.equals(v, ignoreCase = true) || it.title.equals(
                    v,
                    ignoreCase = true
                )
            }
        }
    }
}

/**
 * One reading of the energy log.
 *
 * @property timestamp epoch milliseconds
 * @property powerKw average power over the interval, kW (negative for BESS discharge / grid export)
 * @property energyKwh energy over the interval, kWh
 * @property voltageV / [frequencyHz] optional power quality measurements
 */
data class EnergyRecord(
    val id: String,
    val timestamp: Long,
    val sourceType: SourceType,
    val sourceName: String,
    val powerKw: Double,
    val energyKwh: Double,
    val status: RecordStatus = RecordStatus.NORMAL,
    val voltageV: Double? = null,
    val frequencyHz: Double? = null,
    val note: String = ""
)

/** File format of the local storage */
enum class StorageFormat(val title: String, val extension: String, val mimeType: String) {
    CSV("CSV", "csv", "text/csv"),
    JSON("JSON", "json", "application/json")
}

/** Problem found while reading one line (CSV) or one element (JSON) */
data class ParseIssue(val position: Int, val message: String)

/** Result of reading a file: valid records are kept even if some lines are broken */
data class ParseReport(
    val records: List<EnergyRecord>,
    val issues: List<ParseIssue> = emptyList(),
    val format: StorageFormat
) {
    val isClean: Boolean get() = issues.isEmpty()
}

/** Thrown when the whole file is unusable (wrong header, not JSON at all, unsupported version) */
class FileFormatException(message: String) : Exception(message)