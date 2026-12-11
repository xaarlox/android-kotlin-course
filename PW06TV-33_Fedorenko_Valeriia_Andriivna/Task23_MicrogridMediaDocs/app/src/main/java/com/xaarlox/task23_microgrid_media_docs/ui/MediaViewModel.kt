package com.xaarlox.task23_microgrid_media_docs.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xaarlox.task23_microgrid_media_docs.data.AndroidImageOptimizer
import com.xaarlox.task23_microgrid_media_docs.data.AndroidPdfInspector
import com.xaarlox.task23_microgrid_media_docs.data.CacheStats
import com.xaarlox.task23_microgrid_media_docs.data.ImportResult
import com.xaarlox.task23_microgrid_media_docs.data.MediaRepository
import com.xaarlox.task23_microgrid_media_docs.data.ThumbnailCache
import com.xaarlox.task23_microgrid_media_docs.domain.MediaItem
import com.xaarlox.task23_microgrid_media_docs.domain.MediaKind
import com.xaarlox.task23_microgrid_media_docs.domain.MediaQuery
import com.xaarlox.task23_microgrid_media_docs.domain.MediaSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Progress of a multi-file import */
data class ImportProgress(val done: Int, val total: Int)

class MediaViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application
    val repository =
        MediaRepository(application.filesDir, AndroidImageOptimizer(), AndroidPdfInspector())
    val thumbnails = ThumbnailCache(application.cacheDir, repository::fileOf)
    val items: StateFlow<List<MediaItem>> = repository.items

    private val _query = MutableStateFlow(MediaQuery())
    val query: StateFlow<MediaQuery> = _query.asStateFlow()

    private val _progress = MutableStateFlow<ImportProgress?>(null)
    val progress: StateFlow<ImportProgress?> = _progress.asStateFlow()

    private val _cacheStats = MutableStateFlow<CacheStats?>(null)
    val cacheStats: StateFlow<CacheStats?> = _cacheStats.asStateFlow()

    private val messages = Channel<String>(Channel.BUFFERED)
    val messageFlow: Flow<String> = messages.receiveAsFlow()

    /** Camera output file; kept across the camera activity round-trip */
    private var pendingCameraFile: File? = null

    init {
        viewModelScope.launch { repository.load() }
    }

    // Query

    fun toggleKind(kind: MediaKind) = _query.update {
        val kinds = if (kind in it.kinds) it.kinds - kind else it.kinds + kind
        it.copy(kinds = kinds.ifEmpty { MediaKind.entries.toSet() })
    }

    fun showOnly(kinds: Set<MediaKind>) = _query.update { it.copy(kinds = kinds) }
    fun setSearch(text: String) = _query.update { it.copy(search = text) }
    fun toggleSort(sort: MediaSort) = _query.update { it.toggleSort(sort) }

    // Import

    /** Imports files picked with the photo picker or the document picker */
    fun importUris(objectId: String, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val resolver = app.contentResolver
            val results = mutableListOf<ImportResult>()
            uris.forEachIndexed { index, uri ->
                _progress.value = ImportProgress(index, uris.size)
                val (name, size) = withContext(Dispatchers.IO) { queryNameAndSize(uri) }
                val mime = resolver.getType(uri)
                results += if (size > MAX_BYTES) {
                    ImportResult.Rejected(name, "Файл більший за ${MAX_BYTES / 1024 / 1024} МБ")
                } else {
                    repository.import(objectId, name, mime, MAX_BYTES) {
                        resolver.openInputStream(uri)
                            ?: throw IOException("Не вдалося відкрити $name")
                    }
                }
            }
            _progress.value = null
            messages.send(summary(results))
            refreshCacheStats()
        }
    }

    /** Creates a file for TakePicture and returns its content:// URI (through FileProvider) */
    fun createCameraUri(): Uri {
        val dir = File(app.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "IMG_${System.currentTimeMillis()}.jpg")
        pendingCameraFile = file
        return FileProvider.getUriForFile(app, authority(), file)
    }

    fun onCameraResult(objectId: String, success: Boolean) {
        val file = pendingCameraFile ?: return
        pendingCameraFile = null
        if (!success || !file.exists() || file.length() == 0L) {
            file.delete()
            return
        }
        viewModelScope.launch {
            val result = repository.import(
                objectId,
                "Фото ${dateLabel()}.jpg",
                "image/jpeg",
                MAX_BYTES
            ) { file.inputStream() }
            file.delete()
            messages.send(summary(listOf(result)))
        }
    }

    // Edit

    /** @return error to show in the dialog, or null when renamed */
    suspend fun rename(item: MediaItem, newName: String): String? =
        repository.rename(item.id, newName)

    fun delete(item: MediaItem) = viewModelScope.launch {
        if (repository.delete(item.id)) {
            withContext(Dispatchers.IO) { thumbnails.invalidate(item.id) }
            messages.send("«${item.displayName}» видалено")
            refreshCacheStats()
        }
    }

    /** content:// URI with a temporary read grant for viewing in another app */
    fun shareUri(item: MediaItem): Uri =
        FileProvider.getUriForFile(app, authority(), repository.fileOf(item))

    // Cache

    fun refreshCacheStats() = viewModelScope.launch {
        _cacheStats.value = withContext(Dispatchers.IO) { thumbnails.stats() }
    }

    fun clearCache() = viewModelScope.launch {
        withContext(Dispatchers.IO) { thumbnails.clear() }
        refreshCacheStats()
        messages.send("Кеш мініатюр очищено")
    }

    // Helpers

    private fun authority() = "${app.packageName}.files"

    private fun queryNameAndSize(uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment ?: "file"
        var size = -1L
        try {
            app.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )
                ?.use { c ->
                    if (c.moveToFirst()) {
                        c.getString(0)?.let { name = it }
                        if (!c.isNull(1)) size = c.getLong(1)
                    }
                }
        } catch (e: SecurityException) {
            // Name stays the URI segment; the copy will fail later with a readable message
        }
        return name to size
    }

    private fun summary(results: List<ImportResult>): String {
        val ok = results.filterIsInstance<ImportResult.Success>()
        val rejected = results.filterIsInstance<ImportResult.Rejected>()
        val saved = ok.sumOf { it.item.savedBytes }
        return buildString {
            append("Додано: ${ok.size}")
            if (saved > 0) append(", оптимізація фото зекономила ${formatBytes(saved)}")
            if (rejected.isNotEmpty()) {
                append(". Відхилено: ")
                append(rejected.joinToString("; ") { "${it.fileName} — ${it.reason}" })
            }
        }
    }

    private fun dateLabel(): String =
        java.text.SimpleDateFormat("dd.MM.yyyy HH-mm", java.util.Locale.forLanguageTag("uk-UA"))
            .format(java.util.Date())

    companion object {
        const val MAX_BYTES = 30L * 1024 * 1024
    }
}