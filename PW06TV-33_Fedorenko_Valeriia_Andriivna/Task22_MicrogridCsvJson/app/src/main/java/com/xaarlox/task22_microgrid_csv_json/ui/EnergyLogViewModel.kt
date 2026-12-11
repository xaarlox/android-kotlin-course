package com.xaarlox.task22_microgrid_csv_json.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xaarlox.task22_microgrid_csv_json.data.EnergyLogRepository
import com.xaarlox.task22_microgrid_csv_json.data.FileInfo
import com.xaarlox.task22_microgrid_csv_json.data.FileResult
import com.xaarlox.task22_microgrid_csv_json.data.ImportMode
import com.xaarlox.task22_microgrid_csv_json.data.RecordFileStore
import com.xaarlox.task22_microgrid_csv_json.domain.AnalyticsSummary
import com.xaarlox.task22_microgrid_csv_json.domain.CsvCodec
import com.xaarlox.task22_microgrid_csv_json.domain.DateTimes
import com.xaarlox.task22_microgrid_csv_json.domain.DemoData
import com.xaarlox.task22_microgrid_csv_json.domain.EnergyAnalytics
import com.xaarlox.task22_microgrid_csv_json.domain.EnergyRecord
import com.xaarlox.task22_microgrid_csv_json.domain.FormField
import com.xaarlox.task22_microgrid_csv_json.domain.FormResult
import com.xaarlox.task22_microgrid_csv_json.domain.JsonCodec
import com.xaarlox.task22_microgrid_csv_json.domain.ParseIssue
import com.xaarlox.task22_microgrid_csv_json.domain.PeriodPreset
import com.xaarlox.task22_microgrid_csv_json.domain.RecordForm
import com.xaarlox.task22_microgrid_csv_json.domain.RecordFormValidator
import com.xaarlox.task22_microgrid_csv_json.domain.RecordQuery
import com.xaarlox.task22_microgrid_csv_json.domain.RecordStatus
import com.xaarlox.task22_microgrid_csv_json.domain.SortField
import com.xaarlox.task22_microgrid_csv_json.domain.SourceType
import com.xaarlox.task22_microgrid_csv_json.domain.StorageFormat
import com.xaarlox.task22_microgrid_csv_json.domain.toForm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

/** Filtered view of the log with the analytics prepared for charts */
data class LogView(
    val visible: List<EnergyRecord> = emptyList(),
    val total: Int = 0,
    val summary: AnalyticsSummary = AnalyticsSummary()
)

data class FilesState(
    val format: StorageFormat = StorageFormat.CSV,
    val info: FileInfo? = null,
    val preview: String = "",
    val lastIssues: List<ParseIssue> = emptyList(),
    val lastIssuesSource: String = "",
    val busy: Boolean = false
)

data class FormState(
    val form: RecordForm = RecordForm(),
    val errors: Map<FormField, String> = emptyMap(),
    val editingId: String? = null
)

/** One-off UI events (snackbar, tab switch) */
sealed interface UiEvent {
    data class Message(val text: String, val undoRecord: EnergyRecord? = null) : UiEvent
    data object OpenForm : UiEvent
    data object OpenLog : UiEvent
}

class EnergyLogViewModel(application: Application) : AndroidViewModel(application) {

    val dates = DateTimes()
    private val prefs = application.getSharedPreferences("energy_log", Context.MODE_PRIVATE)
    private val store = RecordFileStore(application.filesDir, CsvCodec(dates), JsonCodec(dates))
    private val repository = EnergyLogRepository(store)
    private val validator =
        RecordFormValidator(dates, System::currentTimeMillis) { UUID.randomUUID().toString() }

    private val _query = MutableStateFlow(RecordQuery())
    val query: StateFlow<RecordQuery> = _query.asStateFlow()

    private val _files = MutableStateFlow(FilesState())
    val files: StateFlow<FilesState> = _files.asStateFlow()

    private val _form =
        MutableStateFlow(FormState(RecordForm(dateTime = dates.format(System.currentTimeMillis()))))
    val form: StateFlow<FormState> = _form.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val events = Channel<UiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<UiEvent> = events.receiveAsFlow()

    /**
     * Filtering, sorting and aggregation run on Dispatchers.Default: with a 30-day demo log
     * (> 1000 records) this keeps the UI thread free while the user types in the search field
     */
    val logView: StateFlow<LogView> = combine(repository.records, _query) { records, q ->
        val visible = q.apply(records)
        LogView(visible, records.size, EnergyAnalytics.summarize(visible, dates))
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LogView())

    init {
        val saved = prefs.getString(KEY_FORMAT, null)
            ?.let { runCatching { StorageFormat.valueOf(it) }.getOrNull() }
        viewModelScope.launch {
            handle(
                repository.load(saved ?: StorageFormat.CSV),
                "Файл журналу",
                silentSuccess = true
            )
            _loading.value = false
        }
    }

    // Filters & sorting

    fun setPreset(preset: PeriodPreset) =
        _query.update { it.withPreset(preset, System.currentTimeMillis()) }

    /** Dates from DateRangePicker are UTC midnights; the end is extended to the end of the day */
    fun setCustomRange(startUtcMillis: Long, endUtcMillis: Long) {
        val start = dates.startOfDay(utcDateToLocal(startUtcMillis))
        val end = dates.startOfDay(utcDateToLocal(endUtcMillis)) + RecordQuery.DAY_MS - 1
        _query.update { it.copy(preset = PeriodPreset.CUSTOM, fromMillis = start, toMillis = end) }
    }

    fun toggleType(type: SourceType) = _query.update {
        val types = if (type in it.types) it.types - type else it.types + type
        it.copy(types = types.ifEmpty { SourceType.entries.toSet() })
    }

    fun toggleStatus(status: RecordStatus) = _query.update {
        val statuses = if (status in it.statuses) it.statuses - status else it.statuses + status
        it.copy(statuses = statuses.ifEmpty { RecordStatus.entries.toSet() })
    }

    fun setSearch(text: String) = _query.update { it.copy(search = text) }

    /** Tapping the active sort field flips the direction */
    fun setSort(field: SortField) = _query.update {
        if (it.sort == field) it.copy(descending = !it.descending) else it.copy(
            sort = field,
            descending = true
        )
    }

    fun resetFilters() = _query.update { RecordQuery(sort = it.sort, descending = it.descending) }

    // Form

    fun updateForm(transform: (RecordForm) -> RecordForm) =
        _form.update { it.copy(form = transform(it.form), errors = emptyMap()) }

    fun setNow() = updateForm { it.copy(dateTime = dates.format(System.currentTimeMillis())) }

    /** Energy helper: E = P · t for a typical logging interval */
    fun fillEnergy(hours: Double) = updateForm { f ->
        val power = com.xaarlox.task22_microgrid_csv_json.domain.parseDecimal(f.power)
        if (power == null) f else f.copy(energy = CsvCodec.number(power * hours))
    }

    fun submitForm() {
        val state = _form.value
        when (val result = validator.validate(state.form, state.editingId)) {
            is FormResult.Invalid -> _form.update { it.copy(errors = result.errors) }
            is FormResult.Valid -> viewModelScope.launch {
                val outcome = repository.upsert(result.record)
                handle(outcome, "Збереження")
                if (outcome is FileResult.Success) {
                    _form.value = FormState(
                        RecordForm(
                            dateTime = dates.format(System.currentTimeMillis()),
                            sourceType = result.record.sourceType,
                            sourceName = result.record.sourceName
                        )
                    )
                    events.send(UiEvent.OpenLog)
                }
            }
        }
    }

    fun edit(record: EnergyRecord) {
        _form.value = FormState(record.toForm(dates), editingId = record.id)
        events.trySend(UiEvent.OpenForm)
    }

    fun cancelEdit() {
        _form.value = FormState(RecordForm(dateTime = dates.format(System.currentTimeMillis())))
    }

    fun delete(record: EnergyRecord) = viewModelScope.launch {
        val result = repository.delete(record.id)
        if (result is FileResult.Success) events.send(
            UiEvent.Message(
                "Запис видалено",
                undoRecord = record
            )
        )
        else handle(result, "Видалення")
        refreshFiles()
    }

    fun undoDelete(record: EnergyRecord) = viewModelScope.launch {
        handle(repository.upsert(record), "Відновлення", silentSuccess = true)
    }

    // Files

    fun switchFormat(format: StorageFormat) {
        if (format == repository.format.value) return
        launchBusy {
            val result = repository.switchFormat(format)
            if (result is FileResult.Success) prefs.edit().putString(KEY_FORMAT, format.name)
                .apply()
            handle(result, "Конвертація")
        }
    }

    fun importFrom(uri: Uri, mode: ImportMode) = launchBusy {
        val resolver = getApplication<Application>().contentResolver
        val loaded = withContext(Dispatchers.IO) {
            try {
                val name =
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { c ->
                            if (c.moveToFirst()) c.getString(0) else null
                        }.orEmpty()
                val size = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
                if (size > MAX_IMPORT_BYTES) throw IOException("файл більший за ${MAX_IMPORT_BYTES / 1024 / 1024} МБ")
                val text = resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    ?: throw IOException("не вдалося відкрити файл")
                Result.success(name to text)
            } catch (e: IOException) {
                Result.failure(e)
            } catch (e: SecurityException) {
                Result.failure(e)
            }
        }
        loaded.fold(
            onSuccess = { (name, text) ->
                val format = detectFormat(name, text)
                handle(repository.importText(text, format, mode), "Імпорт «$name»")
            },
            onFailure = { events.send(UiEvent.Message("Помилка читання: ${it.message}")) }
        )
    }

    fun exportTo(uri: Uri, format: StorageFormat) = launchBusy {
        val text = repository.exportText(format)
        val ok = withContext(Dispatchers.IO) {
            try {
                getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use {
                    it.write(text.toByteArray(Charsets.UTF_8))
                } != null
            } catch (e: IOException) {
                false
            } catch (e: SecurityException) {
                false
            }
        }
        events.send(UiEvent.Message(if (ok) "Експортовано у ${format.title}" else "Не вдалося записати файл"))
    }

    fun seedDemo(days: Int = 30) = launchBusy {
        val demo = withContext(Dispatchers.Default) {
            DemoData.generate(
                days,
                System.currentTimeMillis(),
                dates
            )
        }
        handle(
            repository.replaceAll(demo, "Згенеровано ${demo.size} демо-записів за $days днів"),
            "Демо-дані"
        )
    }

    fun clear() = launchBusy { handle(repository.clear(), "Очищення") }

    fun refreshFiles() = viewModelScope.launch {
        val format = repository.format.value
        val (info, preview) = withContext(Dispatchers.IO) {
            store.info(format) to store.preview(
                format
            )
        }
        _files.update { it.copy(format = format, info = info, preview = preview) }
    }

    fun suggestedFileName(format: StorageFormat): String =
        "microgrid_energy_log_${
            dates.format(System.currentTimeMillis()).take(10)
        }.${format.extension}"

    // Helpers

    private fun launchBusy(block: suspend () -> Unit) = viewModelScope.launch {
        _files.update { it.copy(busy = true) }
        try {
            block()
        } finally {
            _files.update { it.copy(busy = false) }
            refreshFiles()
        }
    }

    private suspend fun handle(result: FileResult, source: String, silentSuccess: Boolean = false) {
        when (result) {
            is FileResult.Success -> {
                _files.update {
                    it.copy(
                        lastIssues = result.report.issues,
                        lastIssuesSource = source
                    )
                }
                val issues = result.report.issues.size
                if (!silentSuccess || issues > 0) {
                    val suffix =
                        if (issues > 0) " (рядків з помилками: $issues — див. «Файли»)" else ""
                    events.send(UiEvent.Message(result.message + suffix))
                }
            }

            is FileResult.Failure -> events.send(UiEvent.Message("$source: ${result.message}"))
        }
        refreshFiles()
    }

    /** By extension first, then by content: JSON starts with '{' or '[' */
    private fun detectFormat(name: String, text: String): StorageFormat = when {
        name.endsWith(".json", ignoreCase = true) -> StorageFormat.JSON
        name.endsWith(".csv", ignoreCase = true) -> StorageFormat.CSV
        text.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
            .let { it.startsWith("{") || it.startsWith("[") } -> StorageFormat.JSON

        else -> StorageFormat.CSV
    }

    private fun utcDateToLocal(utcMidnight: Long): Long {
        val date = java.time.Instant.ofEpochMilli(utcMidnight).atZone(java.time.ZoneOffset.UTC)
            .toLocalDate()
        return date.atStartOfDay(dates.zone).toInstant().toEpochMilli()
    }

    companion object {
        private const val KEY_FORMAT = "format"
        const val MAX_IMPORT_BYTES = 5L * 1024 * 1024
    }
}