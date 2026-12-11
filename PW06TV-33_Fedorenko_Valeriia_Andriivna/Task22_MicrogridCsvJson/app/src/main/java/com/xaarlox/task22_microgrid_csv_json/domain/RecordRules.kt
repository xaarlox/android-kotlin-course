package com.xaarlox.task22_microgrid_csv_json.domain

import kotlin.math.abs
import kotlin.math.sign

/**
 * Business rules for a record. Shared by the input form and by both file readers,
 * so a broken line in a file is rejected for exactly the same reasons as wrong form input
 */
object RecordRules {
    const val MAX_POWER_KW = 10_000.0
    const val MAX_ENERGY_KWH = 100_000.0
    const val MAX_NAME = 60
    const val MAX_NOTE = 200
    val VOLTAGE_RANGE = 180.0..260.0
    val FREQUENCY_RANGE = 45.0..55.0

    /** Types whose power can be negative: BESS discharge and grid export */
    fun allowsNegative(type: SourceType) = type == SourceType.BATTERY || type == SourceType.GRID

    fun check(record: EnergyRecord): List<String> = buildList {
        if (record.sourceName.isBlank()) add("Назва джерела порожня")
        if (record.sourceName.length > MAX_NAME) add("Назва джерела довша за $MAX_NAME символів")
        if (abs(record.powerKw) > MAX_POWER_KW) add("Потужність поза межами ±$MAX_POWER_KW кВт")
        if (abs(record.energyKwh) > MAX_ENERGY_KWH) add("Енергія поза межами ±$MAX_ENERGY_KWH кВт·год")
        if (!allowsNegative(record.sourceType) && (record.powerKw < 0 || record.energyKwh < 0)) {
            add("Для «${record.sourceType.shortTitle}» значення не можуть бути від'ємними")
        }
        if (record.powerKw != 0.0 && record.energyKwh != 0.0 && sign(record.powerKw) != sign(record.energyKwh)) {
            add("Знак енергії має збігатися зі знаком потужності")
        }
        record.voltageV?.let { if (it !in VOLTAGE_RANGE) add("Напруга поза діапазоном 180–260 В") }
        record.frequencyHz?.let { if (it !in FREQUENCY_RANGE) add("Частота поза діапазоном 45–55 Гц") }
        if (record.note.length > MAX_NOTE) add("Примітка довша за $MAX_NOTE символів")
    }
}