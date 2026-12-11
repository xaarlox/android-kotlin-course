package com.xaarlox.task23_microgrid_media_docs.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xaarlox.task23_microgrid_media_docs.data.ThumbnailCache
import com.xaarlox.task23_microgrid_media_docs.domain.MediaItem
import com.xaarlox.task23_microgrid_media_docs.domain.MediaKind
import com.xaarlox.task23_microgrid_media_docs.domain.MediaQuery
import com.xaarlox.task23_microgrid_media_docs.domain.MediaSort
import com.xaarlox.task23_microgrid_media_docs.ui.ImportProgress
import com.xaarlox.task23_microgrid_media_docs.ui.components.AppCard
import com.xaarlox.task23_microgrid_media_docs.ui.components.MediaThumbnail
import com.xaarlox.task23_microgrid_media_docs.ui.formatBytes
import com.xaarlox.task23_microgrid_media_docs.ui.formatDate

class MediaActions(
    val onKind: (MediaKind) -> Unit,
    val onSearch: (String) -> Unit,
    val onSort: (MediaSort) -> Unit,
    val onOpen: (MediaItem) -> Unit,
    val onRename: (MediaItem) -> Unit,
    val onShare: (MediaItem) -> Unit,
    val onDelete: (MediaItem) -> Unit
)

/** Gallery of one object: adaptive grid (photos and documents together), filters, sorting, item menu */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ObjectMediaScreen(
    items: List<MediaItem>,
    totalForObject: Int,
    query: MediaQuery,
    progress: ImportProgress?,
    cache: ThumbnailCache,
    actions: MediaActions,
    contentPadding: PaddingValues
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AnimatedVisibility(progress != null) {
                    Column {
                        val p = progress ?: ImportProgress(0, 1)
                        Text(
                            "Імпорт ${p.done + 1} з ${p.total}…",
                            style = MaterialTheme.typography.labelMedium
                        )
                        LinearProgressIndicator(
                            progress = { (p.done + 0.5f) / p.total },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MediaKind.entries.forEach { kind ->
                        FilterChip(
                            selected = kind in query.kinds,
                            onClick = { actions.onKind(kind) },
                            label = { Text(kind.title) })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MediaSort.entries.forEach { sort ->
                        val active = query.sort == sort
                        FilterChip(
                            selected = active,
                            onClick = { actions.onSort(sort) },
                            label = { Text(sort.title) },
                            trailingIcon = if (active) {
                                {
                                    Icon(
                                        if (query.descending) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                                        contentDescription = null
                                    )
                                }
                            } else null
                        )
                    }
                }
                OutlinedTextField(
                    value = query.search,
                    onValueChange = actions.onSearch,
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    label = { Text("Пошук за назвою") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Показано ${items.size} з $totalForObject",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (totalForObject == 0) {
                    Text(
                        "Файлів ще немає. Натисніть «Додати»: камера, фото з галереї або документи PDF/DOCX",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
        items(items, key = { it.id }) { item ->
            MediaTile(item, cache, actions, Modifier.animateItem())
        }
    }
}

@Composable
private fun MediaTile(
    item: MediaItem,
    cache: ThumbnailCache,
    actions: MediaActions,
    modifier: Modifier = Modifier
) {
    var menu by remember { mutableStateOf(false) }
    AppCard(modifier.clickable { actions.onOpen(item) }) {
        Column(Modifier.padding(8.dp)) {
            MediaThumbnail(item, cache, 134.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier
                    .weight(1f)
                    .padding(top = 6.dp)) {
                    Text(
                        item.displayName,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "${item.kind.title} · ${formatBytes(item.sizeBytes)}" + (item.pageCount?.let { " · $it стор." }
                            ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        formatDate(item.addedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = "Дії"
                        )
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Перейменувати") },
                            onClick = { menu = false; actions.onRename(item) })
                        DropdownMenuItem(
                            text = { Text("Відкрити в іншому застосунку") },
                            onClick = { menu = false; actions.onShare(item) })
                        DropdownMenuItem(
                            text = { Text("Видалити") },
                            onClick = { menu = false; actions.onDelete(item) })
                    }
                }
            }
        }
    }
}