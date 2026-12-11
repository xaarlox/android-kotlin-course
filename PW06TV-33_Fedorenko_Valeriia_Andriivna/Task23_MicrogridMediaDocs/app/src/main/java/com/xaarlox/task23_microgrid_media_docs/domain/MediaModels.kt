package com.xaarlox.task23_microgrid_media_docs.domain

/** Energy object of the microgrid the files belong to */
data class EnergyObject(
    val id: String,
    val name: String,
    val type: ObjectType,
    val location: String
)

enum class ObjectType(val title: String) {
    SOLAR("Сонячна електростанція"),
    WIND("Вітрова установка"),
    STORAGE("Накопичувач енергії"),
    SUBSTATION("Трансформаторна підстанція")
}

/** Objects of the demo microgrid (the task is about media, not about editing objects) */
val MicrogridObjects = listOf(
    EnergyObject("pv-1", "СЕС-1 «Дах корпусу А»", ObjectType.SOLAR, "Київ, вул. Політехнічна, 41"),
    EnergyObject("wt-1", "ВЕУ-1 20 кВт", ObjectType.WIND, "Майданчик Б"),
    EnergyObject("bess-1", "BESS-100 кВт·год", ObjectType.STORAGE, "Контейнер біля ТП"),
    EnergyObject("tp-12", "ТП-12 10/0,4 кВ", ObjectType.SUBSTATION, "Корпус 7")
)

enum class MediaKind(val title: String, val extension: String, val mimeType: String) {
    PHOTO("Фото", "jpg", "image/jpeg"),
    PDF("PDF", "pdf", "application/pdf"),
    DOCX("DOCX", "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document");

    val isDocument: Boolean get() = this != PHOTO
}

/**
 * Metadata of a file stored in the app's internal storage.
 * @property displayName name shown to the user (editable, without extension)
 * @property fileName internal file name (stable, never changes on rename)
 */
data class MediaItem(
    val id: String,
    val objectId: String,
    val kind: MediaKind,
    val displayName: String,
    val fileName: String,
    val sizeBytes: Long,
    val addedAt: Long,
    val originalSizeBytes: Long = sizeBytes,
    val width: Int? = null,
    val height: Int? = null,
    val pageCount: Int? = null
) {
    /** Bytes saved by image optimization on import */
    val savedBytes: Long get() = (originalSizeBytes - sizeBytes).coerceAtLeast(0)
}