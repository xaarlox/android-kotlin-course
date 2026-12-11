package com.xaarlox.task22_microgrid_csv_json.domain

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * Date/time conversion used by both codecs. Files keep local time in ISO-8601
 * ("2026-12-11T10:30"), which is readable in Excel and unambiguous to parse
 */
class DateTimes(val zone: ZoneId = ZoneId.systemDefault()) {

    private val iso = DateTimeFormatter.ISO_LOCAL_DATE_TIME
    private val display = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
    private val shortDay = DateTimeFormatter.ofPattern("dd.MM")
    private val alternative = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
        DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
    )

    fun format(millis: Long): String =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zone).withSecond(0).withNano(0)
            .format(iso)

    fun display(millis: Long): String =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zone).format(display)

    fun dayLabel(millis: Long): String =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zone).format(shortDay)

    fun hourLabel(millis: Long): String =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zone)
            .let { "%02d:00".format(it.hour) }

    /** Accepts ISO and the two most common "human" formats; null if nothing fits */
    fun parse(text: String): Long? {
        val value = text.trim()
        val parsed = try {
            LocalDateTime.parse(value, iso)
        } catch (_: DateTimeParseException) {
            alternative.firstNotNullOfOrNull { f ->
                try {
                    LocalDateTime.parse(value, f)
                } catch (_: DateTimeParseException) {
                    null
                }
            }
        } ?: return null
        return parsed.atZone(zone).toInstant().toEpochMilli()
    }

    fun startOfDay(millis: Long): Long =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant()
            .toEpochMilli()

    fun startOfHour(millis: Long): Long =
        Instant.ofEpochMilli(millis).atZone(zone).withMinute(0).withSecond(0).withNano(0)
            .toInstant().toEpochMilli()
}

/** Parses a decimal number written with a dot or a comma ("12,5") */
fun parseDecimal(text: String): Double? =
    text.trim().replace(',', '.').takeIf { it.isNotEmpty() }?.toDoubleOrNull()
        ?.takeIf { it.isFinite() }