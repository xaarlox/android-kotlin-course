package com.xaarlox.task24_microgrid_pdf_report.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaarlox.task24_microgrid_pdf_report.data.PdfPreview
import com.xaarlox.task24_microgrid_pdf_report.data.ReportFile
import com.xaarlox.task24_microgrid_pdf_report.ui.components.AppCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReportsScreen(
    reports: List<ReportFile>,
    onOpen: (ReportFile) -> Unit,
    onShare: (ReportFile) -> Unit,
    onDelete: (ReportFile) -> Unit,
    contentPadding: PaddingValues
) {
    val format = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.forLanguageTag("uk-UA")) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(
                "Збережені звіти",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        if (reports.isEmpty()) item { Text("Звітів ще немає — сформуйте перший на вкладці «Параметри»") }
        items(reports, key = { it.file.path }) { report ->
            AppCard(Modifier
                .fillMaxWidth()
                .clickable { onOpen(report) }) {
                Row(
                    Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            report.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${format.format(Date(report.modifiedAt))} · ${report.sizeBytes / 1024} КБ" + (report.pages?.let { " · $it стор." }
                                ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onShare(report) }) {
                        Icon(
                            Icons.Filled.Share,
                            contentDescription = "Поділитися"
                        )
                    }
                    IconButton(onClick = { onDelete(report) }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Видалити"
                        )
                    }
                }
            }
        }
    }
}

/** Page-by-page preview; pages are rendered lazily on a background thread */
@Composable
fun PdfPreviewScreen(file: File, contentPadding: PaddingValues) {
    val preview = remember(file) { runCatching { PdfPreview(file) }.getOrNull() }
    DisposableEffect(preview) { onDispose { preview?.close() } }
    if (preview == null) {
        Text(
            "Не вдалося відкрити PDF",
            Modifier.padding(contentPadding),
            color = MaterialTheme.colorScheme.error
        )
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val widthPx = with(LocalDensity.current) { maxWidth.roundToPx() }
        LazyColumn(
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items((0 until preview.pageCount).toList()) { index ->
                val bitmap by produceState<Bitmap?>(null, index) {
                    value = withContext(Dispatchers.IO) {
                        runCatching {
                            preview.render(
                                index,
                                widthPx
                            )
                        }.getOrNull()
                    }
                }
                Surface(shadowElevation = 3.dp) {
                    val b = bitmap
                    if (b == null) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(595f / 842f),
                            contentAlignment = Alignment.Center
                        ) { CircularProgressIndicator() }
                    } else {
                        Image(
                            b.asImageBitmap(),
                            contentDescription = "Сторінка ${index + 1}",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}