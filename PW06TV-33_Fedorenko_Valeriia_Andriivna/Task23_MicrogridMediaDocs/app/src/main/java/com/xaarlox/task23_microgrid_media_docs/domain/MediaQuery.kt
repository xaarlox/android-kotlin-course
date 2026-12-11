package com.xaarlox.task23_microgrid_media_docs.domain

import java.util.Locale

enum class MediaSort(val title: String) {
    DATE("Дата додавання"),
    NAME("Назва"),
    TYPE("Тип"),
    SIZE("Розмір")
}

data class MediaQuery(
    val kinds: Set<MediaKind> = MediaKind.entries.toSet(),
    val search: String = "",
    val sort: MediaSort = MediaSort.DATE,
    val descending: Boolean = true
) {
    fun apply(items: List<MediaItem>): List<MediaItem> {
        val q = search.trim().lowercase(Locale.ROOT)
        val filtered =
            items.filter { it.kind in kinds && (q.isEmpty() || q in it.displayName.lowercase(Locale.ROOT)) }
        val comparator: Comparator<MediaItem> = when (sort) {
            MediaSort.DATE -> compareBy { it.addedAt }
            MediaSort.NAME -> compareBy<MediaItem> { it.displayName.lowercase(Locale.ROOT) }.thenBy { it.addedAt }
            MediaSort.TYPE -> compareBy<MediaItem> { it.kind.ordinal }.thenBy { it.addedAt }
            MediaSort.SIZE -> compareBy<MediaItem> { it.sizeBytes }.thenBy { it.addedAt }
        }
        return filtered.sortedWith(if (descending) comparator.reversed() else comparator)
    }

    /** Tapping the active sort chip flips the direction; names read naturally A→Z by default */
    fun toggleSort(field: MediaSort): MediaQuery =
        if (field == sort) copy(descending = !descending)
        else copy(sort = field, descending = field == MediaSort.DATE || field == MediaSort.SIZE)
}

/**
 * Rules for user-visible file names (rename dialog and import).
 * Characters forbidden on common file systems are rejected, the extension is managed by the app
 */
object NameRules {
    const val MAX_LENGTH = 80
    private val FORBIDDEN = setOf('/', '\\', ':', '*', '?', '"', '<', '>', '|')

    fun validate(name: String, otherNames: Collection<String>): String? {
        val n = name.trim()
        return when {
            n.isEmpty() -> "Назва не може бути порожньою"
            n.length > MAX_LENGTH -> "Не більше $MAX_LENGTH символів"
            n.any { it in FORBIDDEN || it.code < 32 } -> "Недопустимі символи: / \\ : * ? \" < > |"
            n.startsWith(".") -> "Назва не може починатися з крапки"
            otherNames.any { it.equals(n, ignoreCase = true) } -> "Файл з такою назвою вже є"
            else -> null
        }
    }

    /** Name without extension, cleaned from forbidden characters; used for imported files */
    fun fromFileName(fileName: String, fallback: String): String {
        val base = fileName.substringBeforeLast('.').trim()
        val cleaned = base.map { if (it in FORBIDDEN || it.code < 32) '_' else it }.joinToString("")
            .take(MAX_LENGTH)
        return cleaned.trim().trimStart('.').ifEmpty { fallback }
    }

    /** Adds " (2)", " (3)"… until the name is unique within the object */
    fun unique(name: String, otherNames: Collection<String>): String {
        if (otherNames.none { it.equals(name, ignoreCase = true) }) return name
        var i = 2
        while (true) {
            val candidate = "$name ($i)"
            if (otherNames.none { it.equals(candidate, ignoreCase = true) }) return candidate
            i++
        }
    }
}

/** Image downsampling math, shared by thumbnails and the full-screen viewer */
object ImageSizing {
    /**
     * Largest power of two that keeps the decoded image not smaller than the requested size
     * (same rule as in the Android "Loading large bitmaps efficiently" guide)
     */
    fun inSampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
        if (width <= 0 || height <= 0 || reqWidth <= 0 || reqHeight <= 0) return 1
        var sample = 1
        if (height > reqHeight || width > reqWidth) {
            val halfH = height / 2
            val halfW = width / 2
            while (halfH / sample >= reqHeight && halfW / sample >= reqWidth) sample *= 2
        }
        return sample
    }

    /** Target size keeping the aspect ratio with the long side not above [maxSide] */
    fun fitInside(width: Int, height: Int, maxSide: Int): Pair<Int, Int> {
        val longSide = maxOf(width, height)
        if (longSide <= maxSide) return width to height
        val k = maxSide.toDouble() / longSide
        return maxOf(1, (width * k).toInt()) to maxOf(1, (height * k).toInt())
    }
}