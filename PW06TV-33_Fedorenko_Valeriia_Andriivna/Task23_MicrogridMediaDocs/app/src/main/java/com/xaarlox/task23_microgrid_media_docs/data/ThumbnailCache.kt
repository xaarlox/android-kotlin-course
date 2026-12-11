package com.xaarlox.task23_microgrid_media_docs.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.xaarlox.task23_microgrid_media_docs.domain.MediaItem
import com.xaarlox.task23_microgrid_media_docs.domain.MediaKind
import java.io.File
import java.io.IOException

/**
 * Two-level thumbnail cache:
 *  1) memory — LruCache limited to 1/8 of the app heap (counted in KB of bitmap memory);
 *  2) disk — JPEG files in cacheDir/thumbs (the system may clear them when storage is low).
 * Lookup order: memory → disk → generate from the original (downsampled decode / first PDF page).
 * Scrolling the gallery back and forth therefore never decodes the same multi-megabyte photo twice
 */
class ThumbnailCache(
    cacheDir: File,
    private val fileOf: (MediaItem) -> File
) {
    private val diskDir = File(cacheDir, "thumbs").apply { mkdirs() }

    private val memory = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    var memoryHits = 0
        private set
    var diskHits = 0
        private set
    var generated = 0
        private set

    /** Must be called off the main thread (decoding and file I/O) */
    fun get(item: MediaItem, sizePx: Int): Bitmap? {
        if (item.kind == MediaKind.DOCX) return null // DOCX has no visual preview — an icon is shown
        val key = "${item.id}_$sizePx"
        memory.get(key)?.let { memoryHits++; return it }

        val diskFile = File(diskDir, "$key.jpg")
        if (diskFile.exists()) {
            BitmapFactory.decodeFile(diskFile.path)?.let {
                diskHits++
                memory.put(key, it)
                return it
            }
        }
        val bitmap = generate(item, sizePx) ?: return null
        generated++
        try {
            diskFile.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 80, it) }
        } catch (e: IOException) {
            // A disk cache write failure is not fatal: the memory cache still works
        }
        memory.put(key, bitmap)
        return bitmap
    }

    private fun generate(item: MediaItem, sizePx: Int): Bitmap? = try {
        when (item.kind) {
            MediaKind.PHOTO -> decodeSampled(fileOf(item), sizePx, sizePx)
            MediaKind.PDF -> PdfDocumentRenderer(fileOf(item)).use {
                if (it.pageCount > 0) it.render(
                    0,
                    sizePx
                ) else null
            }

            MediaKind.DOCX -> null
        }
    } catch (e: IOException) {
        null
    } catch (e: SecurityException) {
        null
    }

    /** Called when a file is deleted */
    fun invalidate(itemId: String) {
        memory.snapshot().keys.filter { it.startsWith("${itemId}_") }.forEach { memory.remove(it) }
        diskDir.listFiles { f -> f.name.startsWith("${itemId}_") }?.forEach { it.delete() }
    }

    fun clear() {
        memory.evictAll()
        diskDir.listFiles()?.forEach { it.delete() }
        memoryHits = 0; diskHits = 0; generated = 0
    }

    fun stats(): CacheStats = CacheStats(
        memoryEntries = memory.snapshot().size,
        memoryKb = memory.size(),
        memoryLimitKb = memory.maxSize(),
        diskFiles = diskDir.listFiles()?.size ?: 0,
        diskBytes = diskDir.listFiles()?.sumOf { it.length() } ?: 0,
        memoryHits = memoryHits,
        diskHits = diskHits,
        generated = generated
    )
}

data class CacheStats(
    val memoryEntries: Int,
    val memoryKb: Int,
    val memoryLimitKb: Int,
    val diskFiles: Int,
    val diskBytes: Long,
    val memoryHits: Int,
    val diskHits: Int,
    val generated: Int
)