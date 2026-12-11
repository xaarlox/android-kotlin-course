package com.xaarlox.task22_microgrid_csv_json.domain

import java.util.Locale
import java.util.UUID

/**
 * CSV reader/writer following RFC 4180:
 *  - fields with a separator, quote or line break are wrapped in quotes, quotes are doubled;
 *  - a quoted field may span several lines (e.g. a multi-line note);
 *  - the separator is detected from the header: ',' (standard) or ';' (Excel with a Ukrainian locale);
 *  - columns are matched by header name, so their order in a file may differ.
 */
class CsvCodec(
    private val dateTimes: DateTimes = DateTimes(),
    private val newId: () -> String = { UUID.randomUUID().toString() }
) {

    fun encode(records: List<EnergyRecord>): String = buildString {
        append(HEADER.joinToString(","))
        append("\r\n")
        records.forEach { r ->
            val fields = listOf(
                r.id,
                dateTimes.format(r.timestamp),
                r.sourceType.name,
                r.sourceName,
                number(r.powerKw),
                number(r.energyKwh),
                r.status.name,
                r.voltageV?.let(::number).orEmpty(),
                r.frequencyHz?.let(::number).orEmpty(),
                r.note
            )
            append(fields.joinToString(",") { escape(it, ',') })
            append("\r\n")
        }
    }

    /**
     * @throws FileFormatException if the header is missing or lacks required columns
     */
    fun decode(text: String): ParseReport {
        val content = text.removePrefix("\\uFEFF") // BOM written by Excel
        if (content.isBlank()) return ParseReport(emptyList(), emptyList(), StorageFormat.CSV)

        val firstLine = content.lineSequence().first()
        val separator =
            if (firstLine.count { it == ';' } > firstLine.count { it == ',' }) ';' else ','
        val rows = tokenize(content, separator)
        if (rows.isEmpty()) return ParseReport(emptyList(), emptyList(), StorageFormat.CSV)

        val header = rows.first().fields.map { it.trim().lowercase(Locale.ROOT) }
        val index = HEADER.associateWith { header.indexOf(it) }
        val missing = REQUIRED.filter { index.getValue(it) < 0 }
        if (missing.isNotEmpty()) {
            throw FileFormatException("У заголовку CSV немає колонок: ${missing.joinToString()}")
        }

        val records = mutableListOf<EnergyRecord>()
        val issues = mutableListOf<ParseIssue>()
        val seenIds = HashSet<String>()

        rows.drop(1).forEach { row ->
            if (row.fields.all { it.isBlank() }) return@forEach // empty line
            fun field(name: String): String = index.getValue(name).let { i ->
                if (i >= 0 && i < row.fields.size) row.fields[i].trim() else ""
            }

            val problems = mutableListOf<String>()
            if (row.fields.size != header.size) {
                problems += "очікувалось ${header.size} полів, знайдено ${row.fields.size}"
            }
            val timestamp = dateTimes.parse(field(COL_TIME))
            if (timestamp == null) problems += "некоректна дата «${field(COL_TIME)}»"
            val type = SourceType.parse(field(COL_TYPE))
            if (type == null) problems += "невідомий тип джерела «${field(COL_TYPE)}»"
            val power = parseDecimal(field(COL_POWER))
            if (power == null) problems += "некоректна потужність «${field(COL_POWER)}»"
            val energy = parseDecimal(field(COL_ENERGY))
            if (energy == null) problems += "некоректна енергія «${field(COL_ENERGY)}»"
            val statusText = field(COL_STATUS)
            val status =
                if (statusText.isEmpty()) RecordStatus.NORMAL else RecordStatus.parse(statusText)
            if (status == null) problems += "невідомий статус «$statusText»"
            val voltage = optionalNumber(field(COL_VOLTAGE), "напруга", problems)
            val frequency = optionalNumber(field(COL_FREQUENCY), "частота", problems)

            if (problems.isNotEmpty() || timestamp == null || type == null || power == null || energy == null || status == null) {
                issues += ParseIssue(row.line, problems.joinToString("; "))
                return@forEach
            }
            val id = field(COL_ID).ifEmpty { newId() }
            val record = EnergyRecord(
                id = id,
                timestamp = timestamp,
                sourceType = type,
                sourceName = field(COL_NAME).ifEmpty { type.shortTitle },
                powerKw = power,
                energyKwh = energy,
                status = status,
                voltageV = voltage,
                frequencyHz = frequency,
                note = field(COL_NOTE)
            )
            val ruleErrors = RecordRules.check(record)
            when {
                ruleErrors.isNotEmpty() -> issues += ParseIssue(
                    row.line,
                    ruleErrors.joinToString("; ")
                )

                !seenIds.add(id) -> issues += ParseIssue(row.line, "дублікат ідентифікатора $id")
                else -> records += record
            }
        }
        return ParseReport(records, issues, StorageFormat.CSV)
    }

    private fun optionalNumber(text: String, name: String, problems: MutableList<String>): Double? {
        if (text.isEmpty()) return null
        return parseDecimal(text) ?: run {
            problems += "некоректна $name «$text»"
            null
        }
    }

    /** CSV row with the number of the line it starts on (1-based, header = line 1) */
    internal data class Row(val line: Int, val fields: List<String>)

    /** Character-level state machine: handles quotes, doubled quotes and line breaks inside quotes */
    internal fun tokenize(text: String, separator: Char): List<Row> {
        val rows = mutableListOf<Row>()
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var line = 1
        var rowStart = 1
        var i = 0

        fun endField() {
            fields += current.toString()
            current.setLength(0)
        }

        fun endRow() {
            endField()
            rows += Row(rowStart, fields.toList())
            fields.clear()
        }

        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                    current.append('"'); i++
                }

                c == '"' && (inQuotes || current.isEmpty()) -> inQuotes = !inQuotes
                !inQuotes && c == separator -> endField()
                !inQuotes && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    endRow()
                    line++
                    rowStart = line
                }

                else -> {
                    if (c == '\n') line++
                    current.append(c)
                }
            }
            i++
        }
        if (current.isNotEmpty() || fields.isNotEmpty()) endRow()
        return rows
    }

    companion object {
        const val COL_ID = "id"
        const val COL_TIME = "timestamp"
        const val COL_TYPE = "source_type"
        const val COL_NAME = "source_name"
        const val COL_POWER = "power_kw"
        const val COL_ENERGY = "energy_kwh"
        const val COL_STATUS = "status"
        const val COL_VOLTAGE = "voltage_v"
        const val COL_FREQUENCY = "frequency_hz"
        const val COL_NOTE = "note"

        val HEADER = listOf(
            COL_ID, COL_TIME, COL_TYPE, COL_NAME, COL_POWER,
            COL_ENERGY, COL_STATUS, COL_VOLTAGE, COL_FREQUENCY, COL_NOTE
        )
        val REQUIRED = listOf(COL_TIME, COL_TYPE, COL_POWER, COL_ENERGY)

        fun number(value: Double): String =
            String.format(Locale.ROOT, "%.3f", value).trimEnd('0').trimEnd('.')

        fun escape(value: String, separator: Char): String =
            if (value.any { it == separator || it == '"' || it == '\n' || it == '\r' }) {
                "\"" + value.replace("\"", "\"\"") + "\""
            } else value
    }
}