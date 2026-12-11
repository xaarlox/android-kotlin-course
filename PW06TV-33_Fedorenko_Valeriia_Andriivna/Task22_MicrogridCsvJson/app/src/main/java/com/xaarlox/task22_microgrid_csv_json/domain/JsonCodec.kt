package com.xaarlox.task22_microgrid_csv_json.domain

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.util.UUID

/*
 * JSON document structure (nested objects instead of a flat table):
 * {
 *   "format": "microgrid-energy-log",
 *   "version": 1,
 *   "exportedAt": "2026-12-11T10:30",
 *   "microgrid": { "name": "...", "location": "..." },
 *   "records": [
 *     { "id": "...", "timestamp": "2026-12-11T10:00",
 *       "source": { "type": "SOLAR", "name": "СЕС-1" },
 *       "measurements": { "powerKw": 41.2, "energyKwh": 123.6, "voltageV": 231.0, "frequencyHz": 50.01 },
 *       "status": "NORMAL", "note": "" }
 *   ]
 * }
 * All DTO fields are nullable: Gson fills absent keys with null, and validation happens
 * explicitly in toDomain() with a readable error message
 */
data class EnergyLogDto(
    val format: String? = null,
    val version: Int? = null,
    val exportedAt: String? = null,
    val microgrid: MicrogridInfoDto? = null,
    val records: List<RecordDto>? = null
)

data class MicrogridInfoDto(val name: String? = null, val location: String? = null)

data class RecordDto(
    val id: String? = null,
    val timestamp: String? = null,
    val source: SourceDto? = null,
    val measurements: MeasurementsDto? = null,
    val status: String? = null,
    val note: String? = null
)

data class SourceDto(val type: String? = null, val name: String? = null)

data class MeasurementsDto(
    val powerKw: Double? = null,
    val energyKwh: Double? = null,
    val voltageV: Double? = null,
    val frequencyHz: Double? = null
)

class JsonCodec(
    private val dateTimes: DateTimes = DateTimes(),
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val microgrid: MicrogridInfoDto = MicrogridInfoDto("Мікрогрід ТВ-33", "Київ"),
    private val now: () -> Long = System::currentTimeMillis
) {
    private val gson: Gson = GsonBuilder()
        .setPrettyPrinting()
        .disableHtmlEscaping() // keep Cyrillic and symbols readable in the file
        .create()

    fun encode(records: List<EnergyRecord>): String = gson.toJson(
        EnergyLogDto(
            format = FORMAT_ID,
            version = VERSION,
            exportedAt = dateTimes.format(now()),
            microgrid = microgrid,
            records = records.map { it.toDto() }
        )
    )

    /**
     * Reads the document element by element: one broken record does not make the whole file unreadable.
     * @throws FileFormatException if the text is not JSON or has an unsupported structure/version
     */
    fun decode(text: String): ParseReport {
        if (text.isBlank()) return ParseReport(emptyList(), emptyList(), StorageFormat.JSON)
        val root = try {
            JsonParser.parseString(text)
        } catch (e: JsonParseException) {
            throw FileFormatException("Файл не є коректним JSON: ${e.message?.substringBefore('\n')}")
        }
        // A bare array of records is accepted too (handy for hand-written files)
        val array: JsonArray = when {
            root.isJsonArray -> root.asJsonArray
            root.isJsonObject -> readEnvelope(root.asJsonObject)
            else -> throw FileFormatException("Очікувався об'єкт або масив записів")
        }

        val records = mutableListOf<EnergyRecord>()
        val issues = mutableListOf<ParseIssue>()
        val seenIds = HashSet<String>()
        array.forEachIndexed { index, element ->
            val position = index + 1
            val dto = try {
                if (!element.isJsonObject) throw JsonParseException("елемент не є об'єктом")
                gson.fromJson(element, RecordDto::class.java)
            } catch (e: RuntimeException) {
                // JsonParseException or NumberFormatException for "powerKw": "abc"
                issues += ParseIssue(
                    position,
                    "неправильна структура: ${e.message?.substringBefore('\n')}"
                )
                return@forEachIndexed
            }
            val result = dto.toDomain()
            result.fold(
                onSuccess = { record ->
                    val ruleErrors = RecordRules.check(record)
                    when {
                        ruleErrors.isNotEmpty() -> issues += ParseIssue(
                            position,
                            ruleErrors.joinToString("; ")
                        )

                        !seenIds.add(record.id) -> issues += ParseIssue(
                            position,
                            "дублікат ідентифікатора ${record.id}"
                        )

                        else -> records += record
                    }
                },
                onFailure = { issues += ParseIssue(position, it.message.orEmpty()) }
            )
        }
        return ParseReport(records, issues, StorageFormat.JSON)
    }

    private fun readEnvelope(obj: JsonObject): JsonArray {
        val format = obj.get("format")?.takeIf { it.isJsonPrimitive }?.asString
        if (format != null && format != FORMAT_ID) throw FileFormatException("Невідомий формат «$format»")
        val version = try {
            obj.get("version")?.takeIf { it.isJsonPrimitive }?.asInt ?: VERSION
        } catch (_: NumberFormatException) {
            throw FileFormatException("Поле «version» має бути числом")
        }
        if (version > VERSION) throw FileFormatException("Версія файлу $version новіша за підтримувану ($VERSION)")
        val records = obj.get("records") ?: return JsonArray()
        if (!records.isJsonArray) throw FileFormatException("Поле «records» має бути масивом")
        return records.asJsonArray
    }

    private fun EnergyRecord.toDto() = RecordDto(
        id = id,
        timestamp = dateTimes.format(timestamp),
        source = SourceDto(sourceType.name, sourceName),
        measurements = MeasurementsDto(powerKw, energyKwh, voltageV, frequencyHz),
        status = status.name,
        note = note.ifEmpty { null }
    )

    private fun RecordDto.toDomain(): Result<EnergyRecord> {
        val problems = mutableListOf<String>()
        val time = timestamp?.let(dateTimes::parse)
        if (time == null) problems += "некоректна або відсутня дата «${timestamp.orEmpty()}»"
        val type = source?.type?.let(SourceType::parse)
        if (type == null) problems += "невідомий тип джерела «${source?.type.orEmpty()}»"
        val power = measurements?.powerKw
        if (power == null) problems += "відсутня потужність"
        val energy = measurements?.energyKwh
        if (energy == null) problems += "відсутня енергія"
        val parsedStatus =
            status?.let(RecordStatus::parse) ?: if (status == null) RecordStatus.NORMAL else null
        if (parsedStatus == null) problems += "невідомий статус «$status»"
        if (problems.isNotEmpty() || time == null || type == null || power == null || energy == null || parsedStatus == null) {
            return Result.failure(IllegalArgumentException(problems.joinToString("; ")))
        }
        return Result.success(
            EnergyRecord(
                id = id?.takeIf { it.isNotBlank() } ?: newId(),
                timestamp = time,
                sourceType = type,
                sourceName = source?.name?.takeIf { it.isNotBlank() } ?: type.shortTitle,
                powerKw = power,
                energyKwh = energy,
                status = parsedStatus,
                voltageV = measurements?.voltageV,
                frequencyHz = measurements?.frequencyHz,
                note = note.orEmpty()
            )
        )
    }

    companion object {
        const val FORMAT_ID = "microgrid-energy-log"
        const val VERSION = 1
    }
}