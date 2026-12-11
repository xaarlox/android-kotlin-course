package com.xaarlox.task23_microgrid_media_docs.domain

import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile
import javax.xml.parsers.SAXParserFactory

/** Paragraph of a DOCX document prepared for display */
data class DocParagraph(val text: String, val style: ParagraphStyle)

enum class ParagraphStyle { TITLE, HEADING, BODY, LIST_ITEM, TABLE_ROW }

/**
 * Minimal DOCX preview without third-party libraries.
 * A .docx file is a ZIP archive; the text lives in word/document.xml (WordprocessingML):
 *   <w:p> — paragraph, <w:r><w:t> — text runs, <w:tab/>, <w:br/>,
 *   <w:pStyle w:val="Heading1"/> — style, <w:numPr> — list item, <w:tbl>/<w:tr>/<w:tc> — tables.
 * A streaming SAX parser is used: it does not build the whole XML tree in memory.
 * SAX is available both on Android and on the JVM, so the extractor is covered by unit tests
 */
object DocxTextExtractor {

    const val MAX_PARAGRAPHS = 2_000

    fun extract(file: File): List<DocParagraph> = ZipFile(file).use { zip ->
        val entry = zip.getEntry("word/document.xml")
            ?: throw IllegalArgumentException("У файлі немає word/document.xml")
        zip.getInputStream(entry).use { parse(it) }
    }

    fun parse(xml: InputStream): List<DocParagraph> {
        val factory = SAXParserFactory.newInstance().apply { isNamespaceAware = true }
        // Protection against XXE: a document must not be able to read local files through entities
        runCatching {
            factory.setFeature(
                "http://xml.org/sax/features/external-general-entities",
                false
            )
        }
        runCatching {
            factory.setFeature(
                "http://xml.org/sax/features/external-parameter-entities",
                false
            )
        }
        val handler = Handler()
        factory.newSAXParser().parse(xml, handler)
        return handler.result
    }

    private class Handler : DefaultHandler() {
        val result = mutableListOf<DocParagraph>()
        private val text = StringBuilder()
        private val row = mutableListOf<String>()
        private var inText = false
        private var style = ParagraphStyle.BODY
        private var tableDepth = 0

        override fun startElement(
            uri: String?,
            localName: String,
            qName: String?,
            attributes: Attributes
        ) {
            when (localName) {
                "p" -> {
                    text.setLength(0); style = ParagraphStyle.BODY
                }

                "t" -> inText = true
                "tab" -> text.append('\t')
                "br", "cr" -> text.append('\n')
                "pStyle" -> {
                    val value = (0 until attributes.length)
                        .firstOrNull { attributes.getLocalName(it) == "val" }
                        ?.let { attributes.getValue(it) }
                        .orEmpty()
                    style = when {
                        value.equals("Title", true) -> ParagraphStyle.TITLE
                        value.startsWith("Heading", true) || value.startsWith(
                            "Заголовок",
                            true
                        ) -> ParagraphStyle.HEADING

                        else -> style
                    }
                }

                "numPr" -> if (style == ParagraphStyle.BODY) style = ParagraphStyle.LIST_ITEM
                "tbl" -> tableDepth++
                "tr" -> row.clear()
            }
        }

        override fun characters(ch: CharArray, start: Int, length: Int) {
            if (inText) text.append(ch, start, length)
        }

        override fun endElement(uri: String?, localName: String, qName: String?) {
            when (localName) {
                "t" -> inText = false
                "p" -> {
                    val value = text.toString().trimEnd()
                    if (tableDepth > 0) {
                        // Paragraphs inside a cell are joined into the cell text
                        if (value.isNotEmpty()) row += value
                    } else if (value.isNotBlank() && result.size < MAX_PARAGRAPHS) {
                        result += DocParagraph(value, style)
                    }
                }

                "tc" -> if (row.isEmpty() || row.last() != CELL_END) row += CELL_END
                "tr" -> {
                    val cells = row.joinToString(" ").split(CELL_END).map { it.trim() }
                        .filter { it.isNotEmpty() }
                    if (cells.isNotEmpty() && result.size < MAX_PARAGRAPHS) {
                        result += DocParagraph(
                            cells.joinToString("  |  "),
                            ParagraphStyle.TABLE_ROW
                        )
                    }
                    row.clear()
                }

                "tbl" -> tableDepth--
            }
        }
    }

    private const val CELL_END = "\u0000"
}