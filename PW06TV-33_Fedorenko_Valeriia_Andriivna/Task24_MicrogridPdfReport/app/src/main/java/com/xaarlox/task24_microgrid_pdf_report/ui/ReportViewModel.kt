package com.xaarlox.task24_microgrid_pdf_report.ui

import android.app.Application
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xaarlox.task24_microgrid_pdf_report.data.AndroidPdfWriter
import com.xaarlox.task24_microgrid_pdf_report.data.ReportFile
import com.xaarlox.task24_microgrid_pdf_report.data.ReportFiles
import com.xaarlox.task24_microgrid_pdf_report.domain.ReportDataBuilder
import com.xaarlox.task24_microgrid_pdf_report.domain.ReportObject
import com.xaarlox.task24_microgrid_pdf_report.domain.ReportRequest
import com.xaarlox.task24_microgrid_pdf_report.domain.ReportRequestValidator
import com.xaarlox.task24_microgrid_pdf_report.domain.ReportSection
import com.xaarlox.task24_microgrid_pdf_report.domain.pdf.ReportComposer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Raw text of the "add reading" row of the form */
data class ReadingDraft(
    val name: String = "",
    val value: String = "",
    val unit: String = "кВт·год",
    val error: String? = null
)

data class FormState(
    val request: ReportRequest = ReportRequest(),
    val draft: ReadingDraft = ReadingDraft(),
    val errors: List<String> = emptyList()
)

sealed interface Generation {
    data object Idle : Generation
    data class Running(val stage: String, val progress: Float) : Generation
    data class Done(val report: ReportFile) : Generation
    data class Failed(val message: String) : Generation
}

/**
 * Generation pipeline (all off the main thread, cancellable at every step):
 *  1) data for the period is built (Dispatchers.Default) — 0…15 %;
 *  2) layout of sections and pages — 15…55 %;
 *  3) pages are drawn into PdfDocument and written to a temporary file — 55…100 %;
 *  4) the temporary file is renamed, so a cancelled or failed run never leaves a broken PDF.
 */
class ReportViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application
    private val files = ReportFiles(application.filesDir)

    private val _form = MutableStateFlow(FormState())
    val form: StateFlow<FormState> = _form.asStateFlow()

    private val _generation = MutableStateFlow<Generation>(Generation.Idle)
    val generation: StateFlow<Generation> = _generation.asStateFlow()

    private val _reports = MutableStateFlow<List<ReportFile>>(emptyList())
    val reports: StateFlow<List<ReportFile>> = _reports.asStateFlow()

    private var job: Job? = null

    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { files.cleanup() }
            refresh()
        }
    }

    // Form

    fun update(transform: (ReportRequest) -> ReportRequest) =
        _form.update { it.copy(request = transform(it.request), errors = emptyList()) }

    fun setObject(obj: ReportObject) = update { it.copy(reportObject = obj) }
    fun setDays(days: Int) = update { it.copy(days = days) }

    fun toggleSection(section: ReportSection) = update {
        it.copy(sections = if (section in it.sections) it.sections - section else it.sections + section)
    }

    fun updateDraft(transform: (ReadingDraft) -> ReadingDraft) =
        _form.update { it.copy(draft = transform(it.draft).copy(error = null)) }

    fun addReading() {
        val d = _form.value.draft
        ReportRequestValidator.parseReading(d.name, d.value, d.unit).fold(
            onSuccess = { reading ->
                _form.update {
                    it.copy(
                        request = it.request.copy(readings = it.request.readings + reading),
                        draft = ReadingDraft(unit = d.unit)
                    )
                }
            },
            onFailure = { e -> _form.update { it.copy(draft = d.copy(error = e.message)) } }
        )
    }

    fun removeReading(index: Int) =
        update { it.copy(readings = it.readings.filterIndexed { i, _ -> i != index }) }

    // Generation

    fun generate() {
        val request = _form.value.request
        val errors = ReportRequestValidator.validate(request)
        if (errors.isNotEmpty()) {
            _form.update { it.copy(errors = errors) }
            return
        }
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            val now = System.currentTimeMillis()
            val (target, temp) = files.newTarget(now)
            try {
                val pdfFile = withContext(Dispatchers.Default) {
                    val context = currentCoroutineContext()
                    val cancelCheck = { context.ensureActive() }

                    progress("Розрахунок показників за період", 0.05f)
                    val content = ReportDataBuilder().build(request, now)
                    cancelCheck()

                    val writer = AndroidPdfWriter()
                    val composed = ReportComposer(writer.metrics).compose(
                        content,
                        onSection = { done, total ->
                            progress(
                                "Компонування розділів ($done з $total)",
                                0.15f + 0.4f * done / total
                            )
                        },
                        checkCancelled = cancelCheck
                    )

                    withContext(Dispatchers.IO) {
                        writer.write(
                            composed, temp,
                            onPage = { page, total ->
                                progress(
                                    "Запис сторінки $page з $total",
                                    0.55f + 0.45f * page / total
                                )
                            },
                            checkCancelled = cancelCheck
                        )
                        if (!temp.renameTo(target)) throw IOException("Не вдалося зберегти файл")
                    }
                    target
                }
                refresh()
                val report = _reports.value.firstOrNull { it.file == pdfFile }
                _generation.value = report?.let { Generation.Done(it) }
                    ?: Generation.Failed("Файл не знайдено після збереження")
            } catch (e: CancellationException) {
                temp.delete()
                _generation.value = Generation.Idle
                throw e
            } catch (e: IOException) {
                temp.delete()
                _generation.value = Generation.Failed("Помилка запису: ${e.message}")
            } catch (e: IllegalArgumentException) {
                temp.delete()
                _generation.value = Generation.Failed("Помилка даних: ${e.message}")
            }
        }
    }

    fun cancel() {
        job?.cancel()
        _generation.value = Generation.Idle
    }

    fun dismissResult() {
        _generation.value = Generation.Idle
    }

    private fun progress(stage: String, value: Float) {
        _generation.value = Generation.Running(stage, value.coerceIn(0f, 1f))
    }

    // Files

    fun delete(report: ReportFile) = viewModelScope.launch {
        withContext(Dispatchers.IO) { files.delete(report.file) }
        refresh()
    }

    fun uriFor(file: File): Uri = FileProvider.getUriForFile(app, "${app.packageName}.files", file)

    private suspend fun refresh() {
        _reports.value = withContext(Dispatchers.IO) { files.list() }
    }
}