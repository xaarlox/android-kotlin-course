package com.xaarlox.task24_microgrid_pdf_report.domain.pdf

import kotlin.math.max

/** Table column: relative width and alignment of its cells */
data class Column(val title: String, val weight: Float, val align: Align = Align.LEFT)

/**
 * Table that splits across pages: rows are never cut, and the header row is repeated
 * at the top of every continuation page. Long cell texts wrap inside the cell
 */
fun PageLayout.table(
    columns: List<Column>,
    rows: List<List<String>>,
    fontSize: Float = 8.5f,
    zebra: Boolean = true
) {
    val totalWeight = columns.sumOf { it.weight.toDouble() }.toFloat()
    val widths = columns.map { contentWidth * it.weight / totalWeight }
    val padding = 4f
    val lineHeight = fontSize * 1.35f

    fun cellLines(texts: List<String>, bold: Boolean) =
        texts.mapIndexed { i, t -> wrap(t, widths[i] - 2 * padding, fontSize, bold) }

    fun drawRow(texts: List<String>, header: Boolean, index: Int) {
        val lines = cellLines(texts, header)
        val height = (lines.maxOf { it.size }) * lineHeight + 2 * padding
        if (header) {
            add(RectOp(contentLeft, y, contentWidth, height, fill = Palette.HEADER_FILL))
        } else if (zebra && index % 2 == 1) {
            add(RectOp(contentLeft, y, contentWidth, height, fill = Palette.ZEBRA))
        }
        var x = contentLeft
        lines.forEachIndexed { col, cell ->
            cell.forEachIndexed { lineIndex, text ->
                val baseline = y + padding + fontSize + lineIndex * lineHeight
                val (tx, align) = when (columns[col].align) {
                    Align.LEFT -> x + padding to Align.LEFT
                    Align.CENTER -> x + widths[col] / 2 to Align.CENTER
                    Align.RIGHT -> x + widths[col] - padding to Align.RIGHT
                }
                add(TextOp(tx, baseline, text, fontSize, bold = header, align = align))
            }
            x += widths[col]
        }
        add(
            LineOp(
                contentLeft,
                y + height,
                contentLeft + contentWidth,
                y + height,
                0.5f,
                Palette.GRID
            )
        )
        advance(height)
    }

    fun rowHeight(texts: List<String>, header: Boolean) =
        cellLines(texts, header).maxOf { it.size } * lineHeight + 2 * padding

    val headerTexts = columns.map { it.title }
    val headerHeight = rowHeight(headerTexts, true)
    val bodyHeight = rows.sumOf { rowHeight(it, false).toDouble() }.toFloat()
    // A short table is kept on one page; a long one at least keeps the header with its first row
    if (headerHeight + bodyHeight <= pageHeight * 0.35f) ensureSpace(headerHeight + bodyHeight)
    else ensureSpace(headerHeight + (rows.firstOrNull()?.let { rowHeight(it, false) } ?: 0f))
    drawRow(headerTexts, true, 0)
    rows.forEachIndexed { i, row ->
        val h = rowHeight(row, false)
        if (h > remaining) {
            newPage()
            drawRow(headerTexts, true, 0) // repeated header on the continuation page
        }
        drawRow(row, false, i)
    }
    advance(10f)
}

fun PageLayout.heading(text: String, size: Float = 15f, keepWithNext: Float = 110f) {
    // A heading is never left alone at the bottom of a page: it needs room for some content too
    ensureSpace(size * 2.5f + keepWithNext)
    advance(6f)
    add(TextOp(contentLeft, y + size, text, size, bold = true, color = Palette.PRIMARY))
    advance(size * 1.5f)
    add(LineOp(contentLeft, y, contentLeft + contentWidth, y, 1f, Palette.PRIMARY))
    advance(8f)
}

/** Grid of KPI cards (label + big value) */
fun PageLayout.kpiGrid(items: List<Pair<String, String>>, columns: Int = 3) {
    val gap = 8f
    val w = (contentWidth - gap * (columns - 1)) / columns
    val h = 46f
    items.chunked(columns).forEach { rowItems ->
        ensureSpace(h + gap)
        rowItems.forEachIndexed { i, (label, value) ->
            val x = contentLeft + i * (w + gap)
            add(RectOp(x, y, w, h, fill = Palette.CARD, stroke = Palette.GRID, radius = 6f))
            add(TextOp(x + 8f, y + 15f, label, 8f, color = Palette.MUTED))
            add(TextOp(x + 8f, y + 34f, value, 13f, bold = true))
        }
        advance(h + gap)
    }
    advance(4f)
}

/** Legend row for charts */
fun PageLayout.legend(items: List<Pair<String, Int>>) {
    ensureSpace(14f)
    var x = contentLeft
    items.forEach { (label, color) ->
        add(RectOp(x, y + 3f, 8f, 8f, fill = color))
        add(TextOp(x + 12f, y + 10f, label, 8f))
        x += 12f + metrics.width(label, 8f, false) + 16f
    }
    advance(16f)
}

/**
 * Line chart with axes and grid; series are drawn in the order given.
 * The block is kept together on one page
 */
fun PageLayout.lineChart(
    series: List<Pair<String, List<Double>>>,
    colors: List<Int>,
    xLabels: List<String>,
    unit: String,
    height: Float = 170f
) {
    ensureSpace(height + 30f)
    val left = contentLeft + 34f
    val right = contentLeft + contentWidth
    val top = y + 16f
    val bottom = y + height
    val maxValue = max(series.flatMap { it.second }.maxOrNull() ?: 0.0, 1.0) * 1.1
    // Horizontal grid lines with value labels
    for (k in 0..4) {
        val v = maxValue * k / 4
        val gy = bottom - (bottom - top) * k / 4
        add(LineOp(left, gy, right, gy, 0.5f, Palette.GRID, dashed = k != 0))
        add(
            TextOp(
                left - 4f,
                gy + 3f,
                formatAxis(v),
                7f,
                color = Palette.MUTED,
                align = Align.RIGHT
            )
        )
    }
    add(TextOp(contentLeft, y + 7f, unit, 7f, color = Palette.MUTED))
    val count = series.maxOf { it.second.size }
    val stepX = if (count > 1) (right - left) / (count - 1) else 0f
    series.forEachIndexed { s, (_, values) ->
        val points =
            values.mapIndexed { i, v -> (left + i * stepX) to (bottom - ((v / maxValue) * (bottom - top)).toFloat()) }
        if (points.size >= 2) add(PolylineOp(points, 1.4f, colors[s % colors.size]))
    }
    // At most ~8 x-axis labels
    val every = max(1, xLabels.size / 8)
    xLabels.forEachIndexed { i, label ->
        if (i % every == 0) add(
            TextOp(
                left + i * stepX,
                bottom + 10f,
                label,
                7f,
                color = Palette.MUTED,
                align = Align.CENTER
            )
        )
    }
    advance(height + 16f)
}

/** Stacked bars, one bar per category (e.g. per day) */
fun PageLayout.stackedBars(
    categories: List<String>,
    stacks: List<Pair<String, List<Double>>>,
    colors: List<Int>,
    unit: String,
    height: Float = 150f
) {
    ensureSpace(height + 30f)
    val left = contentLeft + 34f
    val right = contentLeft + contentWidth
    val top = y + 16f
    val bottom = y + height
    val totals = categories.indices.map { i -> stacks.sumOf { it.second.getOrElse(i) { 0.0 } } }
    val maxValue = max(totals.maxOrNull() ?: 0.0, 1.0) * 1.1
    for (k in 0..4) {
        val gy = bottom - (bottom - top) * k / 4
        add(LineOp(left, gy, right, gy, 0.5f, Palette.GRID, dashed = k != 0))
        add(
            TextOp(
                left - 4f,
                gy + 3f,
                formatAxis(maxValue * k / 4),
                7f,
                color = Palette.MUTED,
                align = Align.RIGHT
            )
        )
    }
    add(TextOp(contentLeft, y + 7f, unit, 7f, color = Palette.MUTED))
    val slot = (right - left) / max(categories.size, 1)
    val barWidth = slot * 0.65f
    categories.forEachIndexed { i, label ->
        var stackTop = bottom
        stacks.forEachIndexed { s, (_, values) ->
            val h = ((values.getOrElse(i) { 0.0 } / maxValue) * (bottom - top)).toFloat()
            add(
                RectOp(
                    left + i * slot + (slot - barWidth) / 2,
                    stackTop - h,
                    barWidth,
                    h,
                    fill = colors[s % colors.size]
                )
            )
            stackTop -= h
        }
        val every = max(1, categories.size / 10)
        if (i % every == 0) add(
            TextOp(
                left + i * slot + slot / 2,
                bottom + 10f,
                label,
                7f,
                color = Palette.MUTED,
                align = Align.CENTER
            )
        )
    }
    advance(height + 16f)
}

/** Donut chart with percentages on the right */
fun PageLayout.donut(
    slices: List<Pair<String, Double>>,
    colors: List<Int>,
    centerText: String,
    size: Float = 120f
) {
    ensureSpace(size + 12f)
    val cx = contentLeft + size / 2
    val cy = y + size / 2
    val total = slices.sumOf { it.second }
    var start = -90f
    if (total > 0) {
        slices.forEachIndexed { i, (_, v) ->
            val sweep = (v / total * 360).toFloat()
            add(ArcOp(cx, cy, size / 2 - 10f, start, sweep, colors[i % colors.size], 20f))
            start += sweep
        }
    }
    add(TextOp(cx, cy + 4f, centerText, 9f, bold = true, align = Align.CENTER))
    var ly = y + 20f
    slices.forEachIndexed { i, (label, v) ->
        val pct = if (total > 0) v / total * 100 else 0.0
        add(RectOp(contentLeft + size + 20f, ly - 8f, 10f, 10f, fill = colors[i % colors.size]))
        add(TextOp(contentLeft + size + 36f, ly, "$label — ${"%.1f".format(pct)} %", 10f))
        ly += 18f
    }
    advance(size + 12f)
}

private fun formatAxis(v: Double): String =
    if (v >= 1000) "%.1fk".format(v / 1000) else "%.0f".format(v)