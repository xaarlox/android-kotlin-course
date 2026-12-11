package com.xaarlox.task24_microgrid_pdf_report.data

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.xaarlox.task24_microgrid_pdf_report.domain.pdf.Align
import com.xaarlox.task24_microgrid_pdf_report.domain.pdf.ArcOp
import com.xaarlox.task24_microgrid_pdf_report.domain.pdf.ComposedReport
import com.xaarlox.task24_microgrid_pdf_report.domain.pdf.DrawOp
import com.xaarlox.task24_microgrid_pdf_report.domain.pdf.LineOp
import com.xaarlox.task24_microgrid_pdf_report.domain.pdf.PageLayout
import com.xaarlox.task24_microgrid_pdf_report.domain.pdf.PolylineOp
import com.xaarlox.task24_microgrid_pdf_report.domain.pdf.RectOp
import com.xaarlox.task24_microgrid_pdf_report.domain.pdf.TextMetrics
import com.xaarlox.task24_microgrid_pdf_report.domain.pdf.TextOp
import java.io.File

/**
 * Replays the drawing commands on android.graphics.pdf.PdfDocument (part of the Android SDK,
 * no third-party PDF library needed). Paint objects are created once and reused for all pages.
 * Not thread-safe: one instance per generation
 */
class AndroidPdfWriter {

    private val regular = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    private val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val dash = DashPathEffect(floatArrayOf(3f, 3f), 0f)
    private val path = Path()
    private val rect = RectF()

    /** The same font metrics are used for layout and drawing, so wrapped text fits exactly */
    val metrics = TextMetrics { text, size, isBold ->
        textPaint.typeface = if (isBold) bold else regular
        textPaint.textSize = size
        textPaint.measureText(text)
    }

    /**
     * @param onPage progress callback (page written, total pages)
     * @param checkCancelled throws CancellationException if the user cancelled
     */
    fun write(
        report: ComposedReport,
        target: File,
        onPage: (Int, Int) -> Unit,
        checkCancelled: () -> Unit
    ) {
        val document = PdfDocument()
        try {
            report.pages.forEachIndexed { index, ops ->
                checkCancelled()
                val info = PdfDocument.PageInfo.Builder(
                    PageLayout.A4_WIDTH.toInt(),
                    PageLayout.A4_HEIGHT.toInt(),
                    index + 1
                ).create()
                val page = document.startPage(info)
                ops.forEach { draw(page.canvas, it) }
                document.finishPage(page)
                onPage(index + 1, report.pageCount)
            }
            target.outputStream().buffered().use { document.writeTo(it) }
        } finally {
            document.close() // releases native memory of all pages
        }
    }

    private fun draw(canvas: Canvas, op: DrawOp) {
        when (op) {
            is TextOp -> {
                textPaint.typeface = if (op.bold) bold else regular
                textPaint.textSize = op.size
                textPaint.color = op.color
                textPaint.textAlign = when (op.align) {
                    Align.LEFT -> Paint.Align.LEFT
                    Align.CENTER -> Paint.Align.CENTER
                    Align.RIGHT -> Paint.Align.RIGHT
                }
                canvas.drawText(op.text, op.x, op.y, textPaint)
            }

            is LineOp -> {
                strokePaint.color = op.color
                strokePaint.strokeWidth = op.width
                strokePaint.pathEffect = if (op.dashed) dash else null
                strokePaint.strokeCap = Paint.Cap.BUTT
                canvas.drawLine(op.x1, op.y1, op.x2, op.y2, strokePaint)
                strokePaint.pathEffect = null
            }

            is RectOp -> {
                rect.set(op.x, op.y, op.x + op.w, op.y + op.h)
                op.fill?.let {
                    fillPaint.color = it
                    if (op.radius > 0) canvas.drawRoundRect(
                        rect,
                        op.radius,
                        op.radius,
                        fillPaint
                    ) else canvas.drawRect(rect, fillPaint)
                }
                op.stroke?.let {
                    strokePaint.color = it
                    strokePaint.strokeWidth = op.strokeWidth
                    if (op.radius > 0) canvas.drawRoundRect(
                        rect,
                        op.radius,
                        op.radius,
                        strokePaint
                    ) else canvas.drawRect(rect, strokePaint)
                }
            }

            is PolylineOp -> {
                if (op.points.size < 2) return
                path.reset()
                path.moveTo(op.points[0].first, op.points[0].second)
                for (i in 1 until op.points.size) path.lineTo(
                    op.points[i].first,
                    op.points[i].second
                )
                strokePaint.color = op.color
                strokePaint.strokeWidth = op.width
                strokePaint.strokeJoin = Paint.Join.ROUND
                canvas.drawPath(path, strokePaint)
            }

            is ArcOp -> {
                rect.set(op.cx - op.radius, op.cy - op.radius, op.cx + op.radius, op.cy + op.radius)
                strokePaint.color = op.color
                strokePaint.strokeWidth = op.thickness
                canvas.drawArc(rect, op.startDeg, op.sweepDeg, false, strokePaint)
            }
        }
    }
}