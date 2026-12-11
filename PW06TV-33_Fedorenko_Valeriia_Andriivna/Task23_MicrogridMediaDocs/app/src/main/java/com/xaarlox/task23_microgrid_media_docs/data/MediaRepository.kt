package com.xaarlox.task23_microgrid_media_docs.data

import com.google.gson.GsonBuilder
import com.google.gson.JsonParseException
import com.xaarlox.task23_microgrid_media_docs.domain.MediaItem
import com.xaarlox.task23_microgrid_media_docs.domain.MediaKind
import com.xaarlox.task23_microgrid_media_docs.domain.MediaTypeDetector
import com.xaarlox.task23_microgrid_media_docs.domain.NameRules
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID

/** Image work is Android-specific (BitmapFactory), so it is injected; unit tests use a fake */
fun interface ImageOptimizer {
    /** Writes an optimized JPEG of [source] to [target]; returns the final size in pixels */
    @Throws(IOException::class)
    fun optimize(source: File, target: File): Pair<Int, Int>
}

/** PdfRenderer is Android-only too */
fun interface PdfInspector {
    fun pageCount(file: File): Int?
}

sealed interface ImportResult {
    data class Success(val item: MediaItem) : ImportResult
    data class Rejected(val fileName: String, val reason: String) : ImportResult
}

class FileTooLargeException(val limit: Long) :
    IOException("Файл більший за ${limit / 1024 / 1024} МБ")

/**
 * Stores photos and documents of energy objects in the app's internal storage:
 *   <root>/media/<objectId>/<uuid>.<ext>  — files,
 *   <root>/media/media_index.json          — metadata (display names, sizes, dates).
 * Internal storage needs no permissions and is private to the app; a file reaches other apps
 * only through FileProvider with a temporary read grant
 */
class MediaRepository(
    root: File,
    private val optimizer: ImageOptimizer,
    private val pdfInspector: PdfInspector,
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    private val mediaDir = File(root, "media")
    private val tmpDir = File(mediaDir, ".tmp")
    private val indexFile = File(mediaDir, "media_index.json")
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private val mutex = Mutex()

    private val _items = MutableStateFlow<List<MediaItem>>(emptyList())
    val items: StateFlow<List<MediaItem>> = _items.asStateFlow()

    private data class IndexDto(val version: Int = 1, val items: List<MediaItem> = emptyList())

    fun fileOf(item: MediaItem) = File(File(mediaDir, item.objectId), item.fileName)

    /** Reads the index; entries whose files disappeared are dropped */
    suspend fun load() = mutex.withLock {
        withContext(io) {
            val stored = try {
                if (indexFile.exists()) gson.fromJson(
                    indexFile.readText(),
                    IndexDto::class.java
                )?.items.orEmpty() else emptyList()
            } catch (e: JsonParseException) {
                emptyList()
            }
            _items.value = stored.filter { fileOf(it).exists() }
            tmpDir.deleteRecursively() // leftovers of an interrupted import
        }
    }

    /**
     * Copies a file picked by the user into internal storage.
     * @param open opens the source stream (ContentResolver in the app, a File in tests)
     */
    suspend fun import(
        objectId: String,
        sourceName: String,
        declaredMime: String?,
        maxBytes: Long,
        open: () -> InputStream
    ): ImportResult = mutex.withLock {
        withContext(io) {
            tmpDir.mkdirs()
            val temp = File(tmpDir, newId())
            try {
                val header = ByteArray(MediaTypeDetector.HEADER_SIZE)
                val headerLength: Int
                BufferedInputStream(open()).use { input ->
                    input.mark(MediaTypeDetector.HEADER_SIZE)
                    headerLength = readUpTo(input, header)
                    input.reset()
                    val detection = MediaTypeDetector.detect(
                        header.copyOf(headerLength),
                        declaredMime,
                        sourceName
                    )
                    if (detection is MediaTypeDetector.Detection.Rejected) {
                        return@withContext ImportResult.Rejected(sourceName, detection.reason)
                    }
                    copyLimited(input, temp, maxBytes)
                }
                val kind =
                    (MediaTypeDetector.detect(header.copyOf(headerLength), declaredMime, sourceName)
                            as MediaTypeDetector.Detection.Supported).kind

                val id = newId()
                val target =
                    File(File(mediaDir, objectId).apply { mkdirs() }, "$id.${kind.extension}")
                val originalSize = temp.length()
                var width: Int? = null
                var height: Int? = null
                var pages: Int? = null
                when (kind) {
                    MediaKind.PHOTO -> optimizer.optimize(temp, target)
                        .let { (w, h) -> width = w; height = h }

                    MediaKind.DOCX -> {
                        if (!MediaTypeDetector.isValidDocx(temp)) {
                            return@withContext ImportResult.Rejected(
                                sourceName,
                                "Пошкоджений DOCX: немає word/document.xml"
                            )
                        }
                        moveFile(temp, target)
                    }

                    MediaKind.PDF -> {
                        moveFile(temp, target)
                        pages = pdfInspector.pageCount(target)
                        if (pages == null) {
                            target.delete()
                            return@withContext ImportResult.Rejected(
                                sourceName,
                                "PDF пошкоджений або захищений паролем"
                            )
                        }
                    }
                }
                val siblings =
                    _items.value.filter { it.objectId == objectId }.map { it.displayName }
                val item = MediaItem(
                    id = id,
                    objectId = objectId,
                    kind = kind,
                    displayName = NameRules.unique(
                        NameRules.fromFileName(sourceName, kind.title),
                        siblings
                    ),
                    fileName = target.name,
                    sizeBytes = target.length(),
                    addedAt = now(),
                    originalSizeBytes = originalSize,
                    width = width,
                    height = height,
                    pageCount = pages
                )
                persist(_items.value + item)
                ImportResult.Success(item)
            } catch (e: FileTooLargeException) {
                ImportResult.Rejected(sourceName, e.message.orEmpty())
            } catch (e: IOException) {
                ImportResult.Rejected(sourceName, "Помилка копіювання: ${e.message}")
            } catch (e: SecurityException) {
                ImportResult.Rejected(sourceName, "Немає доступу до файлу")
            } finally {
                temp.delete()
            }
        }
    }

    /** @return error text or null on success */
    suspend fun rename(id: String, newName: String): String? = mutex.withLock {
        withContext(io) {
            val item =
                _items.value.firstOrNull { it.id == id } ?: return@withContext "Файл не знайдено"
            val others = _items.value.filter { it.objectId == item.objectId && it.id != id }
                .map { it.displayName }
            NameRules.validate(newName, others)?.let { return@withContext it }
            try {
                persist(_items.value.map { if (it.id == id) it.copy(displayName = newName.trim()) else it })
                null
            } catch (e: IOException) {
                "Не вдалося зберегти: ${e.message}"
            }
        }
    }

    suspend fun delete(id: String): Boolean = mutex.withLock {
        withContext(io) {
            val item = _items.value.firstOrNull { it.id == id } ?: return@withContext false
            fileOf(item).delete()
            persist(_items.value.filterNot { it.id == id })
            true
        }
    }

    fun totalBytes(): Long = _items.value.sumOf { it.sizeBytes }

    private fun persist(items: List<MediaItem>) {
        mediaDir.mkdirs()
        val temp = File(mediaDir, "media_index.json.tmp")
        temp.writeText(gson.toJson(IndexDto(items = items)))
        moveFile(temp, indexFile)
        _items.value = items
    }

    /** InputStream.read may return fewer bytes than requested; keep reading until the header is full */
    private fun readUpTo(input: InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val n = input.read(buffer, total, buffer.size - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    private fun copyLimited(input: InputStream, target: File, maxBytes: Long) {
        target.outputStream().use { out ->
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) throw FileTooLargeException(maxBytes)
                out.write(buffer, 0, read)
            }
        }
    }

    private fun moveFile(from: File, to: File) {
        if (!from.renameTo(to)) {
            from.copyTo(to, overwrite = true)
            from.delete()
        }
    }
}