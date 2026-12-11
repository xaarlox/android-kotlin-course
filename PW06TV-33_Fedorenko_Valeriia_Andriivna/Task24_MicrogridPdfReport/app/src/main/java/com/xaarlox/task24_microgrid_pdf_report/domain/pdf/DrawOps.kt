package com.xaarlox.task24_microgrid_pdf_report.domain.pdf

/*
 * Device-independent drawing commands. The layout engine produces them in plain Kotlin
 * (unit-testable: page breaks, table splitting, TOC page numbers), and the Android renderer
 * only replays them on PdfDocument.Page.canvas. Coordinates are PDF points (1/72 inch), y grows down.
 */
sealed interface DrawOp

enum class Align { LEFT, CENTER, RIGHT }

/** [y] is the text baseline */
data class TextOp(
    val x: Float,
    val y: Float,
    val text: String,
    val size: Float,
    val bold: Boolean = false,
    val color: Int = Palette.TEXT,
    val align: Align = Align.LEFT
) : DrawOp

data class LineOp(
    val x1: Float, val y1: Float, val x2: Float, val y2: Float,
    val width: Float = 0.75f,
    val color: Int = Palette.GRID,
    val dashed: Boolean = false
) : DrawOp

data class RectOp(
    val x: Float, val y: Float, val w: Float, val h: Float,
    val fill: Int? = null,
    val stroke: Int? = null,
    val strokeWidth: Float = 0.75f,
    val radius: Float = 0f
) : DrawOp

data class PolylineOp(val points: List<Pair<Float, Float>>, val width: Float, val color: Int) :
    DrawOp

/** Pie/donut slice; angles in degrees, 0° = 3 o'clock, clockwise */
data class ArcOp(
    val cx: Float, val cy: Float, val radius: Float,
    val startDeg: Float, val sweepDeg: Float,
    val color: Int, val thickness: Float
) : DrawOp

/** Font metrics are platform-specific: Paint.measureText on Android, an approximation in tests */
fun interface TextMetrics {
    fun width(text: String, size: Float, bold: Boolean): Float
}

/** Report colors (ARGB), consistent with the app theme */
object Palette {
    const val TEXT = 0xFF3E2723.toInt()
    const val MUTED = 0xFF6D5D55.toInt()
    const val PRIMARY = 0xFFE65100.toInt()
    const val SOLAR = 0xFFF9A825.toInt()
    const val WIND = 0xFF0277BD.toInt()
    const val LOAD = 0xFF6D4C41.toInt()
    const val OK = 0xFF2E7D32.toInt()
    const val ALARM = 0xFFC62828.toInt()
    const val GRID = 0xFFD7CCC8.toInt()
    const val HEADER_FILL = 0xFFFFE0B2.toInt()
    const val ZEBRA = 0xFFFFF8F0.toInt()
    const val CARD = 0xFFFFF3E0.toInt()
    const val WHITE = 0xFFFFFFFF.toInt()
}