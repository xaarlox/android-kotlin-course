package com.xaarlox.task23_microgrid_media_docs.domain

import java.io.File
import java.util.Locale
import java.util.zip.ZipFile

/**
 * Determines the real file type by its signature ("magic bytes"), not only by the name or the MIME type
 * reported by another app: a file called "report.pdf" that is really a ZIP must not be shown as PDF.
 */
object MediaTypeDetector {

    sealed interface Detection {
        data class Supported(val kind: MediaKind) : Detection
        data class Rejected(val reason: String) : Detection
    }

    fun detect(header: ByteArray, declaredMime: String?, fileName: String): Detection {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when {
            isJpeg(header) || isPng(header) || isWebp(header) -> Detection.Supported(MediaKind.PHOTO)
            isPdf(header) -> Detection.Supported(MediaKind.PDF)
            isZip(header) && (ext == "docx" || declaredMime == MediaKind.DOCX.mimeType) ->
                Detection.Supported(MediaKind.DOCX)

            isOleDoc(header) -> Detection.Rejected("Старий формат .doc не підтримується — збережіть файл як .docx")
            isZip(header) -> Detection.Rejected("ZIP-архів не є документом DOCX")
            header.isEmpty() -> Detection.Rejected("Порожній файл")
            else -> Detection.Rejected("Непідтримуваний тип файлу (${declaredMime ?: ext.ifEmpty { "невідомо" }})")
        }
    }

    /** A DOCX must contain word/document.xml; checked after copying, when the whole file is available */
    fun isValidDocx(file: File): Boolean = try {
        ZipFile(file).use { it.getEntry("word/document.xml") != null }
    } catch (e: java.io.IOException) {
        false
    }

    private fun startsWith(header: ByteArray, vararg bytes: Int): Boolean =
        header.size >= bytes.size && bytes.indices.all { header[it] == bytes[it].toByte() }

    fun isJpeg(h: ByteArray) = startsWith(h, 0xFF, 0xD8, 0xFF)
    fun isPng(h: ByteArray) = startsWith(h, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    fun isWebp(h: ByteArray) = h.size >= 12 && startsWith(h, 0x52, 0x49, 0x46, 0x46) &&
            h[8] == 'W'.code.toByte() && h[9] == 'E'.code.toByte() && h[10] == 'B'.code.toByte() && h[11] == 'P'.code.toByte()

    fun isPdf(h: ByteArray) = startsWith(h, 0x25, 0x50, 0x44, 0x46) // %PDF
    fun isZip(h: ByteArray) = startsWith(h, 0x50, 0x4B, 0x03, 0x04)
    fun isOleDoc(h: ByteArray) = startsWith(h, 0xD0, 0xCF, 0x11, 0xE0)

    const val HEADER_SIZE = 16
}