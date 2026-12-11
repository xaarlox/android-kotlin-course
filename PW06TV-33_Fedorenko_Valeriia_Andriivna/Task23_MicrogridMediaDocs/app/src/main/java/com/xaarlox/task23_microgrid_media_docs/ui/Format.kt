package com.xaarlox.task23_microgrid_media_docs.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Uk: Locale = Locale.forLanguageTag("uk-UA")

fun formatBytes(size: Long): String = when {
    size < 1024 -> "$size Б"
    size < 1024 * 1024 -> String.format(Uk, "%.1f КБ", size / 1024.0)
    else -> String.format(Uk, "%.2f МБ", size / 1024.0 / 1024.0)
}

fun formatDate(millis: Long): String = SimpleDateFormat("dd.MM.yyyy HH:mm", Uk).format(Date(millis))