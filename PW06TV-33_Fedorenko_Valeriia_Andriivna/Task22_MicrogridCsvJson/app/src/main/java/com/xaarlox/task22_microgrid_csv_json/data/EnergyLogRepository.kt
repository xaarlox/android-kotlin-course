package com.xaarlox.task22_microgrid_csv_json.data

import com.xaarlox.task22_microgrid_csv_json.domain.EnergyRecord
import com.xaarlox.task22_microgrid_csv_json.domain.FileFormatException
import com.xaarlox.task22_microgrid_csv_json.domain.ParseReport
import com.xaarlox.task22_microgrid_csv_json.domain.StorageFormat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

enum class ImportMode(val title: String) {
    MERGE("Об'єднати (за id)"),
    REPLACE("Замінити все")
}

/** Outcome of an operation with a file, ready to be shown to the user */
sealed interface FileResult {
    data class Success(val report: ParseReport, val message: String) : FileResult
    data class Failure(val message: String) : FileResult
}

/**
 * Single source of truth for the energy log.
 *  - [records] is a StateFlow: every change is published to the UI immediately;
 *  - all file I/O runs on [io] (Dispatchers.IO), never on the main thread;
 *  - a Mutex serializes read-modify-write sequences, so two quick "add" taps cannot lose a record.
 */
class EnergyLogRepository(
    private val store: RecordFileStore,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    private val _records = MutableStateFlow<List<EnergyRecord>>(emptyList())
    val records: StateFlow<List<EnergyRecord>> = _records.asStateFlow()

    private val _format = MutableStateFlow(StorageFormat.CSV)
    val format: StateFlow<StorageFormat> = _format.asStateFlow()

    private val mutex = Mutex()

    /** Reads the file of the given format and makes it the active storage */
    suspend fun load(format: StorageFormat): FileResult = mutex.withLock {
        withContext(io) {
            safely {
                val report = store.read(format)
                _format.value = format
                _records.value = report.records
                FileResult.Success(
                    report,
                    "Завантажено ${report.records.size} записів з ${format.title}"
                )
            }
        }
    }

    suspend fun upsert(record: EnergyRecord): FileResult = modify("Запис збережено") { list ->
        val index = list.indexOfFirst { it.id == record.id }
        if (index >= 0) list.toMutableList().also { it[index] = record } else list + record
    }

    suspend fun delete(id: String): FileResult =
        modify("Запис видалено") { list -> list.filterNot { it.id == id } }

    suspend fun clear(): FileResult = modify("Журнал очищено") { emptyList() }

    suspend fun replaceAll(records: List<EnergyRecord>, message: String): FileResult =
        modify(message) { records }

    /**
     * Converts the log into another format: the current records are written into the new file,
     * then the new file becomes the active storage
     */
    suspend fun switchFormat(target: StorageFormat): FileResult = mutex.withLock {
        withContext(io) {
            safely {
                store.write(target, _records.value)
                _format.value = target
                val report = ParseReport(_records.value, emptyList(), target)
                FileResult.Success(report, "Журнал конвертовано у ${target.title}")
            }
        }
    }

    /** Import of a file picked by the user; broken lines are skipped and reported */
    suspend fun importText(text: String, format: StorageFormat, mode: ImportMode): FileResult =
        mutex.withLock {
            withContext(io) {
                safely {
                    val report = store.decode(text, format)
                    val merged = when (mode) {
                        ImportMode.REPLACE -> report.records
                        ImportMode.MERGE -> (_records.value.associateBy { it.id } + report.records.associateBy { it.id }).values.toList()
                    }
                    store.write(_format.value, merged)
                    _records.value = merged
                    val skipped =
                        if (report.issues.isEmpty()) "" else ", пропущено ${report.issues.size} з помилками"
                    FileResult.Success(report, "Імпортовано ${report.records.size} записів$skipped")
                }
            }
        }

    suspend fun exportText(format: StorageFormat): String =
        withContext(io) { store.encode(format, _records.value) }

    private suspend fun modify(
        message: String,
        transform: (List<EnergyRecord>) -> List<EnergyRecord>
    ): FileResult =
        mutex.withLock {
            withContext(io) {
                safely {
                    val updated = transform(_records.value)
                    // The file is written first: if it fails, the UI keeps showing what is really stored
                    store.write(_format.value, updated)
                    _records.value = updated
                    FileResult.Success(ParseReport(updated, emptyList(), _format.value), message)
                }
            }
        }

    private inline fun safely(block: () -> FileResult): FileResult = try {
        block()
    } catch (e: FileFormatException) {
        FileResult.Failure(e.message ?: "Невідомий формат файлу")
    } catch (e: IOException) {
        FileResult.Failure("Помилка доступу до файлу: ${e.message}")
    } catch (e: SecurityException) {
        FileResult.Failure("Немає доступу до файлу: ${e.message}")
    }
}