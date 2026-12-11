package com.xaarlox.task23_microgrid_media_docs.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaarlox.task23_microgrid_media_docs.data.CacheStats
import com.xaarlox.task23_microgrid_media_docs.data.ThumbnailCache
import com.xaarlox.task23_microgrid_media_docs.domain.EnergyObject
import com.xaarlox.task23_microgrid_media_docs.domain.MediaItem
import com.xaarlox.task23_microgrid_media_docs.domain.MediaKind
import com.xaarlox.task23_microgrid_media_docs.domain.MicrogridObjects
import com.xaarlox.task23_microgrid_media_docs.ui.components.AppCard
import com.xaarlox.task23_microgrid_media_docs.ui.components.MediaThumbnail
import com.xaarlox.task23_microgrid_media_docs.ui.formatBytes

/** List of energy objects with a cover photo and per-type file counts */
@Composable
fun ObjectsScreen(
    items: List<MediaItem>,
    cache: ThumbnailCache,
    cacheStats: CacheStats?,
    onOpen: (EnergyObject) -> Unit,
    onClearCache: () -> Unit,
    contentPadding: PaddingValues
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                "Медіа енергооб'єктів",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Фото, PDF і DOCX зберігаються у внутрішньому сховищі застосунку",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(MicrogridObjects, key = { it.id }) { obj ->
            val own = items.filter { it.objectId == obj.id }
            val cover = own.filter { it.kind == MediaKind.PHOTO }.maxByOrNull { it.addedAt }
            AppCard(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(obj) }
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (cover != null) {
                        MediaThumbnail(cover, cache, 72.dp)
                    } else {
                        Spacer(Modifier.size(72.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            obj.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${obj.type.title} · ${obj.location}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            MediaKind.entries.joinToString(" · ") { k -> "${k.title}: ${own.count { it.kind == k }}" } +
                                    " · ${formatBytes(own.sumOf { it.sizeBytes })}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        "Кеш мініатюр",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    cacheStats?.let { s ->
                        Text(
                            "Пам'ять: ${s.memoryEntries} шт., ${s.memoryKb} з ${s.memoryLimitKb} КБ · " +
                                    "диск: ${s.diskFiles} шт., ${formatBytes(s.diskBytes)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "Влучання: пам'ять ${s.memoryHits}, диск ${s.diskHits}; згенеровано ${s.generated}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    TextButton(onClick = onClearCache) { Text("Очистити кеш") }
                }
            }
        }
    }
}