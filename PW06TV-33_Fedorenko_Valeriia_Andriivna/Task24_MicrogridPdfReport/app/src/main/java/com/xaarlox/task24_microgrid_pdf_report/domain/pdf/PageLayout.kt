package com.xaarlox.task24_microgrid_pdf_report.domain.pdf

/**
 * Flow layout with automatic page breaks: content is added top to bottom,
 * and whenever the next block does not fit, a new page is started.
 * Header and footer space is reserved on every page; footers are added at the end,
 * when the total page count ("Page X of N") is known
 */
class PageLayout(
    val metrics: TextMetrics,
    val pageWidth: Float = A4_WIDTH,
    val pageHeight: Float = A4_HEIGHT,
    val margin: Float = 48f,
    private val headerHeight: Float = 28f,
    private val footerHeight: Float = 28f
) {
    val pages = mutableListOf<MutableList<DrawOp>>()
    var y: Float = 0f
        private set

    val contentLeft: Float get() = margin
    val contentWidth: Float get() = pageWidth - 2 * margin
    private val contentTop: Float get() = margin + headerHeight
    private val contentBottom: Float get() = pageHeight - margin - footerHeight

    val currentPage: Int get() = pages.size // 1-based number of the current page
    val remaining: Float get() = contentBottom - y

    init {
        newPage()
    }

    fun newPage() {
        pages.add(mutableListOf())
        y = contentTop
    }

    /** Starts a new page if fewer than [height] points are left */
    fun ensureSpace(height: Float) {
        if (y + height > contentBottom && y > contentTop) newPage()
    }

    fun add(op: DrawOp) {
        pages.last() += op
    }

    fun advance(dy: Float) {
        y += dy
    }

    /** Word wrapping by measured width; a single word longer than the line is cut by characters */
    fun wrap(text: String, maxWidth: Float, size: Float, bold: Boolean = false): List<String> {
        val result = mutableListOf<String>()
        text.split('\n').forEach { paragraph ->
            var line = ""
            paragraph.split(' ').filter { it.isNotEmpty() }.forEach { word ->
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (metrics.width(candidate, size, bold) <= maxWidth) {
                    line = candidate
                } else {
                    if (line.isNotEmpty()) result += line
                    line = word
                    while (metrics.width(line, size, bold) > maxWidth && line.length > 1) {
                        var cut = line.length - 1
                        while (cut > 1 && metrics.width(
                                line.substring(0, cut),
                                size,
                                bold
                            ) > maxWidth
                        ) cut--
                        result += line.substring(0, cut)
                        line = line.substring(cut)
                    }
                }
            }
            result += line
        }
        return result
    }

    /** Paragraph that may continue on the next page line by line */
    fun paragraph(
        text: String,
        size: Float = 10f,
        bold: Boolean = false,
        color: Int = Palette.TEXT,
        indent: Float = 0f
    ) {
        val lineHeight = size * 1.45f
        wrap(text, contentWidth - indent, size, bold).forEach { line ->
            ensureSpace(lineHeight)
            add(TextOp(contentLeft + indent, y + size, line, size, bold, color))
            advance(lineHeight)
        }
    }

    /** Adds page header and "Page X of N" footer to every page */
    fun finish(title: String, footerLeft: String) {
        val total = pages.size
        pages.forEachIndexed { index, ops ->
            ops += TextOp(contentLeft, margin + 10f, title, 8f, color = Palette.MUTED)
            ops += LineOp(
                contentLeft,
                margin + 16f,
                pageWidth - margin,
                margin + 16f,
                0.5f,
                Palette.PRIMARY
            )
            val footerY = pageHeight - margin + 6f
            ops += LineOp(
                contentLeft,
                footerY - 12f,
                pageWidth - margin,
                footerY - 12f,
                0.5f,
                Palette.GRID
            )
            ops += TextOp(contentLeft, footerY, footerLeft, 8f, color = Palette.MUTED)
            ops += TextOp(
                pageWidth - margin,
                footerY,
                "Сторінка ${index + 1} з $total",
                8f,
                color = Palette.MUTED,
                align = Align.RIGHT
            )
        }
    }

    companion object {
        /** A4 in PDF points */
        const val A4_WIDTH = 595f
        const val A4_HEIGHT = 842f
    }
}