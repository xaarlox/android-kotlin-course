package com.xaarlox.task24_microgrid_pdf_report.domain.pdf

import com.xaarlox.task24_microgrid_pdf_report.domain.ReportContent
import com.xaarlox.task24_microgrid_pdf_report.domain.ReportSection
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Result of the layout: drawing commands per page + the page where each section starts */
data class ComposedReport(
    val pages: List<List<DrawOp>>,
    val sectionPages: Map<ReportSection, Int>
) {
    val pageCount: Int get() = pages.size
}

/**
 * Lays out the whole multi-page report:
 *  page 1 — title block, report parameters and the table of contents (with real page numbers);
 *  then the sections selected by the user, each starting with a heading;
 *  header and "Page X of N" footer on every page.
 *
 * [onSection] reports progress, [checkCancelled] lets the caller abort a long generation
 */
class ReportComposer(
    private val metrics: TextMetrics,
    private val zone: ZoneId = ZoneId.systemDefault()
) {
    private val dateFormat =
        DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.forLanguageTag("uk-UA")).withZone(zone)
    private val dateTimeFormat =
        DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.forLanguageTag("uk-UA"))
            .withZone(zone)
    private val dayFormat =
        DateTimeFormatter.ofPattern("dd.MM", Locale.forLanguageTag("uk-UA")).withZone(zone)
    private val hourFormat =
        DateTimeFormatter.ofPattern("dd.MM HH:mm", Locale.forLanguageTag("uk-UA")).withZone(zone)

    private fun date(t: Long) = dateFormat.format(Instant.ofEpochMilli(t))
    private fun f(v: Double, d: Int = 1) =
        String.format(Locale.forLanguageTag("uk-UA"), "%.${d}f", v)

    fun compose(
        content: ReportContent,
        onSection: (done: Int, total: Int) -> Unit = { _, _ -> },
        checkCancelled: () -> Unit = {}
    ): ComposedReport {
        val request = content.request
        val layout = PageLayout(metrics)
        val sections = ReportSection.entries.filter { it in request.sections }
        val sectionPages = mutableMapOf<ReportSection, Int>()

        // Title block
        layout.advance(30f)
        layout.paragraph(request.title, size = 22f, bold = true, color = Palette.PRIMARY)
        layout.advance(6f)
        layout.paragraph(request.reportObject.title, size = 13f, bold = true)
        layout.advance(10f)
        layout.table(
            listOf(Column("Параметр", 1f), Column("Значення", 2f)),
            listOf(
                listOf(
                    "Період",
                    "${date(content.periodStart)} – ${date(content.periodEnd - 1)} (${request.days} дн.)"
                ),
                listOf(
                    "Встановлена потужність",
                    "СЕС ${
                        f(
                            request.reportObject.pvKw,
                            0
                        )
                    } кВт, ВЕУ ${
                        f(
                            request.reportObject.windKw,
                            0
                        )
                    } кВт, BESS ${f(request.reportObject.batteryKwh, 0)} кВт·год"
                ),
                listOf("Виконавець", request.author),
                listOf(
                    "Сформовано",
                    dateTimeFormat.format(Instant.ofEpochMilli(content.generatedAt))
                )
            ),
            fontSize = 9.5f,
            zebra = false
        )

        // Table of contents: space is reserved now, page numbers are filled in at the end
        layout.heading("Зміст", 13f, keepWithNext = sections.size * 16f)
        val tocTop = layout.y
        val tocLine = 16f
        layout.advance(sections.size * tocLine + 10f)

        sections.forEachIndexed { index, section ->
            checkCancelled()
            onSection(index, sections.size)
            // Sections with charts and the big daily table start on a fresh page
            if (section == ReportSection.CHARTS || section == ReportSection.DAILY) layout.newPage()
            layout.heading("${index + 1}. ${section.title}")
            sectionPages[section] = layout.currentPage
            when (section) {
                ReportSection.SUMMARY -> summary(layout, content)
                ReportSection.CHARTS -> charts(layout, content)
                ReportSection.BALANCE -> balance(layout, content)
                ReportSection.DAILY -> daily(layout, content)
                ReportSection.QUALITY -> quality(layout, content)
                ReportSection.ALARMS -> alarms(layout, content)
                ReportSection.READINGS -> readings(layout, content)
                ReportSection.CONCLUSIONS -> conclusions(layout, content)
            }
        }
        onSection(sections.size, sections.size)

        // Fill the table of contents on page 1 (dotted leaders + page numbers)
        sections.forEachIndexed { i, section ->
            val baseline = tocTop + (i + 1) * tocLine
            val title = "${i + 1}. ${section.title}"
            val page = sectionPages.getValue(section).toString()
            val textEnd = layout.contentLeft + metrics.width(title, 10f, false) + 6f
            val numberStart =
                layout.contentLeft + layout.contentWidth - metrics.width(page, 10f, false) - 6f
            layout.pages[0] += TextOp(layout.contentLeft, baseline, title, 10f)
            layout.pages[0] += LineOp(
                textEnd,
                baseline,
                numberStart,
                baseline,
                0.75f,
                Palette.GRID,
                dashed = true
            )
            layout.pages[0] += TextOp(
                layout.contentLeft + layout.contentWidth,
                baseline,
                page,
                10f,
                align = Align.RIGHT
            )
        }

        layout.finish(
            request.title,
            "${request.reportObject.title} · ${date(content.periodStart)} – ${date(content.periodEnd - 1)}"
        )
        return ComposedReport(layout.pages.map { it.toList() }, sectionPages)
    }

    private fun summary(l: PageLayout, c: ReportContent) {
        val t = c.totals
        l.kpiGrid(
            listOf(
                "Генерація ВДЕ" to "${f(t.pvKwh + t.windKwh, 0)} кВт·год",
                "Споживання" to "${f(t.loadKwh, 0)} кВт·год",
                "Автономність" to "${f(c.selfSufficiencyPercent, 0)} %",
                "Імпорт з мережі" to "${f(t.importKwh, 0)} кВт·год",
                "Експорт у мережу" to "${f(t.exportKwh, 0)} кВт·год",
                "Уникнуто CO₂" to "${f(c.co2AvoidedKg, 0)} кг",
                "Пікове навантаження" to "${f(c.peakLoadKw)} кВт",
                "Пікова генерація" to "${f(c.peakGenerationKw)} кВт",
                "Середній SoC BESS" to "${f(t.avgSoc, 0)} %"
            )
        )
        l.paragraph(
            "За звітний період мікрогрід виробив ${
                f(
                    t.pvKwh + t.windKwh,
                    0
                )
            } кВт·год електроенергії з відновлюваних джерел, " +
                    "з них ${f(c.selfConsumptionPercent, 0)} % спожито всередині мікрогріду. " +
                    "Частка споживання, покрита без імпорту з мережі, становить ${
                        f(
                            c.selfSufficiencyPercent,
                            0
                        )
                    } %. " +
                    "Зафіксовано подій: ${c.events.size}."
        )
        l.advance(8f)
    }

    private fun charts(l: PageLayout, c: ReportContent) {
        // Hourly data for up to 3 days, daily averages for longer periods (keeps the chart readable)
        val hourly = c.request.days <= 3
        if (hourly) {
            l.paragraph("Погодинна потужність генерації та навантаження", 10f, bold = true)
            l.lineChart(
                listOf(
                    "Генерація" to c.hours.map { it.pvKw + it.windKw },
                    "Навантаження" to c.hours.map { it.loadKw }),
                listOf(Palette.PRIMARY, Palette.LOAD),
                c.hours.map { hourFormat.format(Instant.ofEpochMilli(it.time)) },
                "кВт"
            )
        } else {
            l.paragraph("Середня добова потужність генерації та навантаження", 10f, bold = true)
            l.lineChart(
                listOf(
                    "Генерація" to c.days.map { (it.pvKwh + it.windKwh) / 24 },
                    "Навантаження" to c.days.map { it.loadKwh / 24 }),
                listOf(Palette.PRIMARY, Palette.LOAD),
                c.days.map { dayFormat.format(Instant.ofEpochMilli(it.dayStart)) },
                "кВт"
            )
        }
        l.legend(listOf("Генерація ВДЕ" to Palette.PRIMARY, "Навантаження" to Palette.LOAD))

        l.paragraph("Добова генерація за джерелами", 10f, bold = true)
        l.stackedBars(
            c.days.map { dayFormat.format(Instant.ofEpochMilli(it.dayStart)) },
            listOf("СЕС" to c.days.map { it.pvKwh }, "ВЕУ" to c.days.map { it.windKwh }),
            listOf(Palette.SOLAR, Palette.WIND),
            "кВт·год"
        )
        l.legend(listOf("СЕС" to Palette.SOLAR, "ВЕУ" to Palette.WIND))

        l.paragraph("Структура генерації", 10f, bold = true)
        l.advance(4f)
        l.donut(
            listOf("СЕС" to c.totals.pvKwh, "ВЕУ" to c.totals.windKwh),
            listOf(Palette.SOLAR, Palette.WIND),
            "${f(c.totals.pvKwh + c.totals.windKwh, 0)} кВт·год"
        )
    }

    private fun balance(l: PageLayout, c: ReportContent) {
        val t = c.totals
        val generation = t.pvKwh + t.windKwh
        val rows = listOf(
            listOf("Генерація СЕС", f(t.pvKwh), share(t.pvKwh, generation)),
            listOf("Генерація ВЕУ", f(t.windKwh), share(t.windKwh, generation)),
            listOf("Імпорт із зовнішньої мережі", f(t.importKwh), share(t.importKwh, t.loadKwh)),
            listOf("Споживання навантаження", f(t.loadKwh), "100 %"),
            listOf("Експорт у зовнішню мережу", f(t.exportKwh), share(t.exportKwh, generation)),
            listOf("Власне споживання генерації", "${f(c.selfConsumptionPercent)} %", "—"),
            listOf("Автономність (самозабезпечення)", "${f(c.selfSufficiencyPercent)} %", "—")
        )
        l.table(
            listOf(
                Column("Показник", 3f),
                Column("Значення, кВт·год", 1.4f, Align.RIGHT),
                Column("Частка", 1f, Align.RIGHT)
            ),
            rows,
            fontSize = 9.5f
        )
        l.paragraph(
            "Частки генерації наведено відносно загальної генерації ВДЕ, частку імпорту — відносно споживання.",
            8.5f, color = Palette.MUTED
        )
    }

    private fun daily(l: PageLayout, c: ReportContent) {
        l.table(
            listOf(
                Column("Дата", 1.1f),
                Column("СЕС", 1f, Align.RIGHT),
                Column("ВЕУ", 1f, Align.RIGHT),
                Column("Споживання", 1.2f, Align.RIGHT),
                Column("Імпорт", 1f, Align.RIGHT),
                Column("Експорт", 1f, Align.RIGHT),
                Column("SoC сер., %", 1f, Align.RIGHT)
            ),
            c.days.map { d ->
                listOf(
                    date(d.dayStart),
                    f(d.pvKwh),
                    f(d.windKwh),
                    f(d.loadKwh),
                    f(d.importKwh),
                    f(d.exportKwh),
                    f(d.avgSoc, 0)
                )
            } + listOf(
                listOf(
                    "Разом",
                    f(c.totals.pvKwh),
                    f(c.totals.windKwh),
                    f(c.totals.loadKwh),
                    f(c.totals.importKwh),
                    f(c.totals.exportKwh),
                    f(c.totals.avgSoc, 0)
                )
            )
        )
        l.paragraph("Енергія наведена в кВт·год.", 8.5f, color = Palette.MUTED)
    }

    private fun quality(l: PageLayout, c: ReportContent) {
        val q = c.quality
        l.table(
            listOf(
                Column("Параметр", 2f),
                Column("Мін.", 1f, Align.RIGHT),
                Column("Сер.", 1f, Align.RIGHT),
                Column("Макс.", 1f, Align.RIGHT),
                Column("Год поза нормою", 1.3f, Align.RIGHT)
            ),
            listOf(
                listOf(
                    "Напруга, В (норма 207–253)",
                    f(q.voltageMin),
                    f(q.voltageAvg),
                    f(q.voltageMax),
                    q.voltageViolationsHours.toString()
                ),
                listOf(
                    "Частота, Гц (норма 49,8–50,2)",
                    f(q.frequencyMin, 2),
                    f(q.frequencyAvg, 3),
                    f(q.frequencyMax, 2),
                    q.frequencyViolationsHours.toString()
                )
            ),
            fontSize = 9.5f
        )
        val sample =
            if (c.hours.size > 168) c.hours.filterIndexed { i, _ -> i % (c.hours.size / 168 + 1) == 0 } else c.hours
        l.paragraph("Напруга на шинах 0,4 кВ", 10f, bold = true)
        l.lineChart(
            listOf("Напруга" to sample.map { it.voltageV - 180 }),
            listOf(Palette.WIND),
            sample.map { dayFormat.format(Instant.ofEpochMilli(it.time)) },
            "В − 180",
            height = 120f
        )
    }

    private fun alarms(l: PageLayout, c: ReportContent) {
        if (c.events.isEmpty()) {
            l.paragraph("Подій за звітний період не зафіксовано.", color = Palette.OK)
            return
        }
        l.table(
            listOf(
                Column("Початок", 1.3f),
                Column("Кінець", 1.3f),
                Column("Подія", 2.4f),
                Column("Екстремум", 1f, Align.RIGHT)
            ),
            c.events.map { e ->
                listOf(
                    hourFormat.format(Instant.ofEpochMilli(e.start)),
                    hourFormat.format(Instant.ofEpochMilli(e.end)),
                    e.type.title,
                    f(
                        e.extremeValue,
                        if (e.type == com.xaarlox.task24_microgrid_pdf_report.domain.EventType.FREQUENCY) 2 else 1
                    )
                )
            }
        )
    }

    private fun readings(l: PageLayout, c: ReportContent) {
        val readings = c.request.readings
        if (readings.isEmpty()) {
            l.paragraph("Показники не внесено.", color = Palette.MUTED)
            return
        }
        l.paragraph(
            "Показники внесені виконавцем вручну під час огляду об'єкта.",
            9f,
            color = Palette.MUTED
        )
        l.table(
            listOf(
                Column("№", 0.4f, Align.CENTER),
                Column("Показник", 3f),
                Column("Значення", 1.2f, Align.RIGHT),
                Column("Од.", 0.8f)
            ),
            readings.mapIndexed { i, r -> listOf("${i + 1}", r.name, f(r.value, 2), r.unit) }
        )
    }

    private fun conclusions(l: PageLayout, c: ReportContent) {
        c.recommendations.forEach { l.paragraph("•  $it", indent = 4f); l.advance(2f) }
        if (c.request.notes.isNotBlank()) {
            l.advance(8f)
            l.ensureSpace(60f) // keep the subtitle with the first lines of the notes
            l.paragraph("Примітки виконавця", 11f, bold = true)
            l.paragraph(c.request.notes)
        }
        l.advance(24f)
        l.ensureSpace(40f)
        l.paragraph("Виконавець: ${c.request.author}  ____________________", 10f)
    }

    private fun share(part: Double, whole: Double) =
        if (whole > 0) "${f(part / whole * 100)} %" else "—"
}