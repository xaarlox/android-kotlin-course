package com.xaarlox.task22_microgrid_csv_json.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xaarlox.task22_microgrid_csv_json.data.ImportMode
import com.xaarlox.task22_microgrid_csv_json.domain.DateTimes
import com.xaarlox.task22_microgrid_csv_json.domain.StorageFormat
import com.xaarlox.task22_microgrid_csv_json.ui.FilesState
import com.xaarlox.task22_microgrid_csv_json.ui.bytes
import com.xaarlox.task22_microgrid_csv_json.ui.components.AppCard

class FilesActions(
    val onFormat: (StorageFormat) -> Unit,
    val onImport: (ImportMode) -> Unit,
    val onExport: (StorageFormat) -> Unit,
    val onSeedDemo: () -> Unit,
    val onClear: () -> Unit
)

/** Storage management: active format, file info, raw preview, import/export and parse errors */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilesTab(
    state: FilesState,
    recordCount: Int,
    dates: DateTimes,
    actions: FilesActions,
    contentPadding: PaddingValues
) {
    var importMode by rememberSaveable { mutableStateOf(ImportMode.MERGE) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            AnimatedVisibility(state.busy) { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        }
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Формат сховища",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Під час перемикання журнал конвертується в інший формат",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StorageFormat.entries.forEach { format ->
                            FilterChip(
                                selected = state.format == format,
                                onClick = { actions.onFormat(format) },
                                enabled = !state.busy,
                                label = { Text(format.title) }
                            )
                        }
                    }
                    state.info?.let { info ->
                        Text("Файл: ${info.path}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            if (info.exists) "Розмір: ${bytes(info.sizeBytes)} · змінено ${
                                dates.display(
                                    info.modifiedAt
                                )
                            } · записів: $recordCount"
                            else "Файл ще не створено",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Імпорт та експорт",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ImportMode.entries.forEach { mode ->
                            FilterChip(
                                selected = importMode == mode,
                                onClick = { importMode = mode },
                                label = { Text(mode.title) })
                        }
                    }
                    Button(
                        onClick = { actions.onImport(importMode) },
                        enabled = !state.busy
                    ) { Text("Імпортувати CSV / JSON…") }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StorageFormat.entries.forEach { format ->
                            OutlinedButton(
                                onClick = { actions.onExport(format) },
                                enabled = !state.busy
                            ) {
                                Text("Експорт ${format.title}")
                            }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = actions.onSeedDemo,
                            enabled = !state.busy
                        ) { Text("Демо-дані за 30 днів") }
                        TextButton(onClick = { confirmClear = true }, enabled = !state.busy) {
                            Text(
                                "Очистити журнал"
                            )
                        }
                    }
                }
            }
        }
        if (state.lastIssues.isNotEmpty()) {
            item {
                Text(
                    "${state.lastIssuesSource}: пропущено ${state.lastIssues.size} рядків",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(state.lastIssues.take(MAX_ISSUES)) { issue ->
                val unit = if (state.format == StorageFormat.JSON) "Елемент" else "Рядок"
                Text(
                    "$unit ${issue.position}: ${issue.message}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Вміст файлу (перші 4000 символів)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        state.preview.ifEmpty { "—" },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        softWrap = false,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                    )
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Очистити журнал?") },
            text = { Text("Усі записи буде видалено з файлу ${state.format.title}. Дію не можна скасувати.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false; actions.onClear()
                }) { Text("Очистити") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Скасувати") } }
        )
    }
}

private const val MAX_ISSUES = 50