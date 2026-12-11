package com.xaarlox.task23_microgrid_media_docs.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaarlox.task23_microgrid_media_docs.data.PdfDocumentRenderer
import com.xaarlox.task23_microgrid_media_docs.data.decodeSampled
import com.xaarlox.task23_microgrid_media_docs.domain.DocParagraph
import com.xaarlox.task23_microgrid_media_docs.domain.DocxTextExtractor
import com.xaarlox.task23_microgrid_media_docs.domain.MediaItem
import com.xaarlox.task23_microgrid_media_docs.domain.MediaKind
import com.xaarlox.task23_microgrid_media_docs.domain.ParagraphStyle
import com.xaarlox.task23_microgrid_media_docs.ui.formatBytes
import com.xaarlox.task23_microgrid_media_docs.ui.formatDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** In-app preview: photo (zoom/pan), PDF (pages rendered lazily), DOCX (text with structure) */
@Composable
fun ViewerScreen(item: MediaItem, file: File, contentPadding: PaddingValues) {
    Column(Modifier
        .fillMaxSize()
        .padding(contentPadding)) {
        Text(
            "${item.kind.title} · ${formatBytes(item.sizeBytes)} · додано ${formatDate(item.addedAt)}" +
                    (item.width?.let { " · ${it}×${item.height} px" } ?: "") +
                    (item.pageCount?.let { " · $it стор." } ?: ""),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )
        when (item.kind) {
            MediaKind.PHOTO -> PhotoViewer(file)
            MediaKind.PDF -> PdfViewer(file)
            MediaKind.DOCX -> DocxViewer(file)
        }
    }
}

@Composable
private fun PhotoViewer(file: File) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val w = with(density) { maxWidth.roundToPx() }
        val h = with(density) { maxHeight.roundToPx() }
        // Decoded for the screen size, not for the full 2560 px original
        val bitmap by produceState<Bitmap?>(null, file, w, h) {
            value = withContext(Dispatchers.IO) { decodeSampled(file, w, h) }
        }
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        val animatedScale by animateFloatAsState(scale, label = "zoom")

        val b = bitmap
        if (b == null) {
            CircularProgressIndicator()
        } else {
            Image(
                bitmap = b.asImageBitmap(),
                contentDescription = file.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 5f)
                            offset = if (scale == 1f) Offset.Zero else offset + pan
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = {
                            if (scale > 1f) {
                                scale = 1f; offset = Offset.Zero
                            } else scale = 2.5f
                        })
                    }
                    .graphicsLayer {
                        scaleX = animatedScale
                        scaleY = animatedScale
                        translationX = offset.x
                        translationY = offset.y
                    }
            )
        }
    }
}

@Composable
private fun PdfViewer(file: File) {
    // One renderer per opened document; closed when the viewer leaves the composition
    val renderer = remember(file) { runCatching { PdfDocumentRenderer(file) }.getOrNull() }
    DisposableEffect(renderer) { onDispose { renderer?.close() } }
    if (renderer == null) {
        Text(
            "Не вдалося відкрити PDF",
            Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.error
        )
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val widthPx = with(LocalDensity.current) { maxWidth.roundToPx() }
        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items((0 until renderer.pageCount).toList()) { index ->
                // Only visible pages are rendered: LazyColumn composes them on demand
                val page by produceState<Bitmap?>(null, index, widthPx) {
                    value = withContext(Dispatchers.IO) {
                        runCatching {
                            renderer.render(
                                index,
                                widthPx
                            )
                        }.getOrNull()
                    }
                }
                Surface(shadowElevation = 2.dp) {
                    val p = page
                    if (p == null) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.707f),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    } else {
                        Image(
                            p.asImageBitmap(),
                            contentDescription = "Сторінка ${index + 1}",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Text(
                    "Сторінка ${index + 1} з ${renderer.pageCount}",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun DocxViewer(file: File) {
    val paragraphs by produceState<Result<List<DocParagraph>>?>(null, file) {
        value = withContext(Dispatchers.IO) { runCatching { DocxTextExtractor.extract(file) } }
    }
    val result = paragraphs
    when {
        result == null -> Box(
            Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) { CircularProgressIndicator() }

        result.isFailure -> Text(
            "Не вдалося прочитати DOCX: ${result.exceptionOrNull()?.message}",
            Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.error
        )

        else -> Surface(
            Modifier
                .fillMaxSize()
                .padding(12.dp),
            color = Color.White,
            shadowElevation = 2.dp
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val list = result.getOrDefault(emptyList())
                if (list.isEmpty()) item {
                    Text(
                        "Документ не містить тексту",
                        color = Color.DarkGray
                    )
                }
                items(list) { p ->
                    when (p.style) {
                        ParagraphStyle.TITLE -> Text(
                            p.text,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )

                        ParagraphStyle.HEADING -> Text(
                            p.text,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )

                        ParagraphStyle.LIST_ITEM -> Text(
                            "•  ${p.text}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.Black
                        )

                        ParagraphStyle.TABLE_ROW -> Text(
                            p.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Black,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF3F3F3))
                                .padding(6.dp)
                        )

                        ParagraphStyle.BODY -> Text(
                            p.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.Black
                        )
                    }
                }
            }
        }
    }
}