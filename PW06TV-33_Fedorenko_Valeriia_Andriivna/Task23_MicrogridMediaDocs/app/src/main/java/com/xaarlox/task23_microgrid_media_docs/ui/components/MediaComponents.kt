package com.xaarlox.task23_microgrid_media_docs.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xaarlox.task23_microgrid_media_docs.data.ThumbnailCache
import com.xaarlox.task23_microgrid_media_docs.domain.MediaItem
import com.xaarlox.task23_microgrid_media_docs.domain.MediaKind
import com.xaarlox.task23_microgrid_media_docs.domain.NameRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun MediaKind.icon(): ImageVector = when (this) {
    MediaKind.PHOTO -> Icons.Filled.Image
    MediaKind.PDF -> Icons.Filled.PictureAsPdf
    MediaKind.DOCX -> Icons.AutoMirrored.Filled.Article
}

/**
 * Thumbnail loaded asynchronously from the two-level cache. produceState is keyed by the item id,
 * so a recycled grid cell never shows the picture of another file
 */
@Composable
fun MediaThumbnail(
    item: MediaItem,
    cache: ThumbnailCache,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val px = with(LocalDensity.current) { size.roundToPx() }
    val bitmap by produceState<Bitmap?>(initialValue = null, item.id, px) {
        value = withContext(Dispatchers.IO) { cache.get(item, px) }
    }
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Crossfade(targetState = bitmap, label = "thumbnail") { b ->
            if (b != null) {
                Image(
                    bitmap = b.asImageBitmap(),
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        item.kind.icon(),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        item.kind.title,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/** Rename dialog: validates on the fly, the repository repeats the check before saving */
@Composable
fun RenameDialog(
    item: MediaItem,
    otherNames: List<String>,
    onRename: suspend (String) -> String?,
    onDismiss: () -> Unit
) {
    var name by remember(item.id) { mutableStateOf(item.displayName) }
    var serverError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val localError =
        if (name.trim() == item.displayName) null else NameRules.validate(name, otherNames)
    val error = serverError ?: localError

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Перейменувати") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; serverError = null },
                singleLine = true,
                isError = error != null,
                supportingText = {
                    Text(
                        error
                            ?: "${name.length}/${NameRules.MAX_LENGTH} · розширення .${item.kind.extension} додається автоматично"
                    )
                },
                label = { Text("Назва файлу") }
            )
        },
        confirmButton = {
            TextButton(
                enabled = error == null && name.isNotBlank(),
                onClick = {
                    scope.launch {
                        val result = onRename(name)
                        if (result == null) onDismiss() else serverError = result
                    }
                }
            ) { Text("Зберегти") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Скасувати") } }
    )
}