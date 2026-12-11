package com.xaarlox.task24_microgrid_pdf_report.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ReportFile(val file: File, val sizeBytes: Long, val modifiedAt: Long, val pages: Int?) {
    val name: String get() = file.name
}

/** Generated reports in internal storage: filesDir/reports/ (PDF files) */
class ReportFiles(filesDir: File) {
    private val dir = File(filesDir, "reports").apply { mkdirs() }

    fun newTarget(now: Long): Pair<File, File> {
        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date(now))
        val target = File(dir, "microgrid_report_$stamp.pdf")
        return target to File(dir, "${target.name}.part") // written first, renamed when complete
    }

    fun list(): List<ReportFile> = dir.listFiles { f -> f.extension == "pdf" }
        .orEmpty()
        .sortedByDescending { it.lastModified() }
        .map { ReportFile(it, it.length(), it.lastModified(), pageCount(it)) }

    fun delete(file: File) = file.delete()

    /** Leftovers of a generation interrupted by the system */
    fun cleanup() {
        dir.listFiles { f -> f.name.endsWith(".part") }?.forEach { it.delete() }
    }

    private fun pageCount(file: File): Int? = try {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            val renderer = PdfRenderer(fd)
            try {
                renderer.pageCount
            } finally {
                renderer.close()
            }
        }
    } catch (e: IOException) {
        null
    }
}

/** Preview of a generated PDF with the platform PdfRenderer (one open page at a time) */
class PdfPreview(file: File) : AutoCloseable {
    private val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(fd)
    val pageCount: Int get() = renderer.pageCount

    @Synchronized
    fun render(index: Int, widthPx: Int): Bitmap {
        val page = renderer.openPage(index)
        try {
            val bitmap = Bitmap.createBitmap(
                widthPx,
                (widthPx.toFloat() * page.height / page.width).toInt(),
                Bitmap.Config.ARGB_8888
            )
            Canvas(bitmap).drawColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bitmap
        } finally {
            page.close()
        }
    }

    @Synchronized
    override fun close() {
        renderer.close()
        fd.close()
    }
}