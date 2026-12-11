package com.xaarlox.task23_microgrid_media_docs.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.os.ParcelFileDescriptor
import com.xaarlox.task23_microgrid_media_docs.domain.ImageSizing
import java.io.File
import java.io.IOException

/**
 * Photo optimization on import ("basic optimization of image sizes"):
 *  1) only the bounds are decoded first (inJustDecodeBounds) — no memory for pixels yet;
 *  2) the image is decoded with inSampleSize (power of two) close to the target size;
 *  3) EXIF orientation is applied to the pixels, so every viewer shows the photo upright;
 *  4) the long side is limited to [maxSide] px and the result is saved as JPEG with [quality].
 * A 12 MP phone photo (~4–6 MB) usually becomes 0.6–1 MB
 */
class AndroidImageOptimizer(
    private val maxSide: Int = 2560,
    private val quality: Int = 85
) : ImageOptimizer {

    override fun optimize(source: File, target: File): Pair<Int, Int> {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Зображення пошкоджене")

        val (w, h) = ImageSizing.fitInside(bounds.outWidth, bounds.outHeight, maxSide)
        val options = BitmapFactory.Options().apply {
            inSampleSize = ImageSizing.inSampleSize(bounds.outWidth, bounds.outHeight, w, h)
        }
        val decoded = BitmapFactory.decodeFile(source.path, options)
            ?: throw IOException("Не вдалося декодувати фото")
        val scaled = if (decoded.width > w || decoded.height > h) {
            val (fw, fh) = ImageSizing.fitInside(decoded.width, decoded.height, maxSide)
            Bitmap.createScaledBitmap(decoded, fw, fh, true)
                .also { if (it !== decoded) decoded.recycle() }
        } else decoded
        val upright = applyExifRotation(source, scaled)
        try {
            target.outputStream().use { out ->
                if (!upright.compress(
                        Bitmap.CompressFormat.JPEG,
                        quality,
                        out
                    )
                ) throw IOException("Помилка стиснення")
            }
            return upright.width to upright.height
        } finally {
            upright.recycle()
        }
    }

    private fun applyExifRotation(file: File, bitmap: Bitmap): Bitmap {
        val orientation = try {
            ExifInterface(file.path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (e: IOException) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }
}

/** Page count via the platform PdfRenderer; null for damaged or password-protected files */
class AndroidPdfInspector : PdfInspector {
    override fun pageCount(file: File): Int? = try {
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
    } catch (e: SecurityException) {
        null // password-protected PDF
    }
}

/**
 * Renders pages of one PDF document. PdfRenderer allows only one open page at a time
 * and is not thread-safe, so rendering is synchronized
 */
class PdfDocumentRenderer(file: File) : AutoCloseable {
    private val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(descriptor)

    val pageCount: Int get() = renderer.pageCount

    /** Renders page [index] with the given width in pixels, keeping the page aspect ratio */
    @Synchronized
    fun render(index: Int, widthPx: Int): Bitmap {
        val page = renderer.openPage(index)
        try {
            val height = (widthPx.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(widthPx, height, Bitmap.Config.ARGB_8888)
            // PDF pages are transparent by default — paint white paper first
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
        descriptor.close()
    }
}

/** Decodes a photo for full-screen viewing: never more pixels than the screen can show */
fun decodeSampled(file: File, reqWidth: Int, reqHeight: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    val options = BitmapFactory.Options().apply {
        inSampleSize =
            ImageSizing.inSampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
    }
    return BitmapFactory.decodeFile(file.path, options)
}