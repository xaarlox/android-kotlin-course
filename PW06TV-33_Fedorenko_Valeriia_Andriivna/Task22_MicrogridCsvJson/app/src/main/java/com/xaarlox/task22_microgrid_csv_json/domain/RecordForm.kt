package com.xaarlox.task22_microgrid_csv_json.domain

/** Raw form input: everything is text, exactly as typed by the user */
data class RecordForm(
    val dateTime: String = "",
    val sourceType: SourceType = SourceType.SOLAR,
    val sourceName: String = "",
    val power: String = "",
    val energy: String = "",
    val status: RecordStatus = RecordStatus.NORMAL,
    val voltage: String = "",
    val frequency: String = "",
    val note: String = ""
)

enum class FormField { DATE, NAME, POWER, ENERGY, VOLTAGE, FREQUENCY, NOTE, GENERAL }

sealed interface FormResult {
    data class Valid(val record: EnergyRecord) : FormResult
    data class Invalid(val errors: Map<FormField, String>) : FormResult
}

/**
 * Converts the form into a record. Field errors are reported next to the field;
 * cross-field business rules (sign of energy, allowed negatives) go to GENERAL
 */
class RecordFormValidator(
    private val dateTimes: DateTimes,
    private val now: () -> Long,
    private val newId: () -> String
) {
    fun validate(form: RecordForm, existingId: String? = null): FormResult {
        val errors = mutableMapOf<FormField, String>()

        val timestamp = dateTimes.parse(form.dateTime)
        when {
            form.dateTime.isBlank() -> errors[FormField.DATE] = "Вкажіть дату і час"
            timestamp == null -> errors[FormField.DATE] =
                "Формат: 2026-12-11T10:30 або 11.12.2026 10:30"

            timestamp > now() + FUTURE_TOLERANCE_MS -> errors[FormField.DATE] =
                "Дата не може бути в майбутньому"
        }
        if (form.sourceName.isBlank()) errors[FormField.NAME] = "Вкажіть назву джерела"
        else if (form.sourceName.length > RecordRules.MAX_NAME) errors[FormField.NAME] =
            "Не більше ${RecordRules.MAX_NAME} символів"

        val power = parseDecimal(form.power)
        if (power == null) errors[FormField.POWER] = "Введіть число, наприклад 12,5"
        val energy = parseDecimal(form.energy)
        if (energy == null) errors[FormField.ENERGY] = "Введіть число, наприклад 37,5"

        val voltage = optional(form.voltage, FormField.VOLTAGE, errors)
        val frequency = optional(form.frequency, FormField.FREQUENCY, errors)
        if (form.note.length > RecordRules.MAX_NOTE) errors[FormField.NOTE] =
            "Не більше ${RecordRules.MAX_NOTE} символів"

        if (errors.isNotEmpty() || timestamp == null || power == null || energy == null) {
            return FormResult.Invalid(errors)
        }
        val record = EnergyRecord(
            id = existingId ?: newId(),
            timestamp = timestamp,
            sourceType = form.sourceType,
            sourceName = form.sourceName.trim(),
            powerKw = power,
            energyKwh = energy,
            status = form.status,
            voltageV = voltage,
            frequencyHz = frequency,
            note = form.note.trim()
        )
        val rules = RecordRules.check(record)
        return if (rules.isEmpty()) FormResult.Valid(record)
        else FormResult.Invalid(mapOf(FormField.GENERAL to rules.joinToString("\n")))
    }

    private fun optional(
        text: String,
        field: FormField,
        errors: MutableMap<FormField, String>
    ): Double? {
        if (text.isBlank()) return null
        return parseDecimal(text) ?: null.also { errors[field] = "Некоректне число" }
    }

    companion object {
        const val FUTURE_TOLERANCE_MS = 5 * 60 * 1000L
    }
}

fun EnergyRecord.toForm(dateTimes: DateTimes) = RecordForm(
    dateTime = dateTimes.format(timestamp),
    sourceType = sourceType,
    sourceName = sourceName,
    power = CsvCodec.number(powerKw),
    energy = CsvCodec.number(energyKwh),
    status = status,
    voltage = voltageV?.let(CsvCodec::number).orEmpty(),
    frequency = frequencyHz?.let(CsvCodec::number).orEmpty(),
    note = note
)