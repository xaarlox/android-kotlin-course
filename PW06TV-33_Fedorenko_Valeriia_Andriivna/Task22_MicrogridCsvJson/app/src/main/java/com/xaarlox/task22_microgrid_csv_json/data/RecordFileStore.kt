package com.xaarlox.task22_microgrid_csv_json.data

import com.xaarlox.task22_microgrid_csv_json.domain.CsvCodec
import com.xaarlox.task22_microgrid_csv_json.domain.EnergyRecord
import com.xaarlox.task22_microgrid_csv_json.domain.JsonCodec
import com.xaarlox.task22_microgrid_csv_json.domain.ParseReport
import com.xaarlox.task22_microgrid_csv_json.domain.StorageFormat
import java.io.File
import java.io.IOException

/** Information about a storage file for the "Files" tab */
data class FileInfo(
    val format: StorageFormat,
    val path: String,
    val exists: Boolean,
    val sizeBytes: Long,
    val modifiedAt: Long
)

/**
 * Plain java.io storage in the app's internal directory (Context.filesDir):
 * no permissions are needed and other apps cannot read the files.
 *
 * Writing is atomic: data goes to a temporary file first and then replaces the old one,
 * so a crash in the middle of saving never leaves a half-written log
 */
class RecordFileStore(
    private val directory: File,
    private val csv: CsvCodec,
    private val json: JsonCodec
) {
    fun file(format: StorageFormat) = File(directory, "$BASE_NAME.${format.extension}")

    /** Missing file = empty log (first launch), not an error */
    @Throws(IOException::class)
    fun read(format: StorageFormat): ParseReport {
        val f = file(format)
        if (!f.exists()) return ParseReport(emptyList(), emptyList(), format)
        return decode(f.readText(Charsets.UTF_8), format)
    }

    @Throws(IOException::class)
    fun write(format: StorageFormat, records: List<EnergyRecord>) {
        if (!directory.exists() && !directory.mkdirs()) throw IOException("Не вдалося створити теку ${directory.path}")
        val target = file(format)
        val temp = File(directory, "${target.name}.tmp")
        temp.writeText(encode(format, records), Charsets.UTF_8)
        if (!temp.renameTo(target)) {
            // renameTo may fail if the target exists on some file systems — fall back to copy
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
    }

    fun encode(format: StorageFormat, records: List<EnergyRecord>): String = when (format) {
        StorageFormat.CSV -> csv.encode(records)
        StorageFormat.JSON -> json.encode(records)
    }

    fun decode(text: String, format: StorageFormat): ParseReport = when (format) {
        StorageFormat.CSV -> csv.decode(text)
        StorageFormat.JSON -> json.decode(text)
    }

    fun info(format: StorageFormat): FileInfo {
        val f = file(format)
        return FileInfo(
            format,
            f.absolutePath,
            f.exists(),
            if (f.exists()) f.length() else 0,
            f.lastModified()
        )
    }

    /** First [maxChars] characters for the raw file preview */
    fun preview(format: StorageFormat, maxChars: Int = 4_000): String {
        val f = file(format)
        if (!f.exists()) return ""
        return f.bufferedReader(Charsets.UTF_8).use { reader ->
            val buffer = CharArray(maxChars)
            val read = reader.read(buffer)
            if (read <= 0) "" else String(buffer, 0, read)
        }
    }

    fun delete(format: StorageFormat) = file(format).delete()

    companion object {
        const val BASE_NAME = "energy_log"
    }
}