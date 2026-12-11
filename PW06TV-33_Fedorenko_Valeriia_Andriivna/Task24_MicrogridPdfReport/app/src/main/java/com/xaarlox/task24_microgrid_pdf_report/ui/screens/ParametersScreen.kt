package com.xaarlox.task24_microgrid_pdf_report.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.xaarlox.task24_microgrid_pdf_report.domain.ReportObject
import com.xaarlox.task24_microgrid_pdf_report.domain.ReportRequest
import com.xaarlox.task24_microgrid_pdf_report.domain.ReportSection
import com.xaarlox.task24_microgrid_pdf_report.ui.FormState
import com.xaarlox.task24_microgrid_pdf_report.ui.ReadingDraft
import com.xaarlox.task24_microgrid_pdf_report.ui.components.AppCard
import java.util.Locale

class ParametersActions(
    val onUpdate: ((ReportRequest) -> ReportRequest) -> Unit,
    val onObject: (ReportObject) -> Unit,
    val onDays: (Int) -> Unit,
    val onSection: (ReportSection) -> Unit,
    val onDraft: ((ReadingDraft) -> ReadingDraft) -> Unit,
    val onAddReading: () -> Unit,
    val onRemoveReading: (Int) -> Unit,
    val onGenerate: () -> Unit
)

/** Data the user provides for the report: title, object, period, sections, meter readings, notes */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParametersScreen(
    state: FormState,
    busy: Boolean,
    actions: ParametersActions,
    contentPadding: PaddingValues
) {
    val r = state.request
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            "PDF-звіт мікрогріду",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = r.title,
                    onValueChange = { v -> actions.onUpdate { it.copy(title = v) } },
                    label = { Text("Назва звіту") },
                    supportingText = { Text("${r.title.length}/${ReportRequest.MAX_TITLE}") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = r.author,
                    onValueChange = { v -> actions.onUpdate { it.copy(author = v) } },
                    label = { Text("Виконавець (ПІБ)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Об'єкт", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReportObject.entries.forEach { obj ->
                        FilterChip(
                            selected = r.reportObject == obj,
                            onClick = { actions.onObject(obj) },
                            label = { Text(obj.title) })
                    }
                }
                Text("Період (закінчується сьогодні)", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 3, 7, 14, 31).forEach { d ->
                        FilterChip(
                            selected = r.days == d,
                            onClick = { actions.onDays(d) },
                            label = { Text("$d дн.") })
                    }
                }
            }
        }

        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 8.dp)) {
                Text(
                    "Розділи звіту",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                ReportSection.entries.forEach { section ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { actions.onSection(section) }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = section in r.sections,
                            onCheckedChange = { actions.onSection(section) })
                        Text(section.title, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Ручні показники лічильників",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                r.readings.forEachIndexed { i, reading ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${i + 1}. ${reading.name}: ${
                                String.format(
                                    Locale.forLanguageTag("uk-UA"),
                                    "%.2f",
                                    reading.value
                                )
                            } ${reading.unit}",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        IconButton(onClick = { actions.onRemoveReading(i) }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Видалити показник"
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = state.draft.name,
                    onValueChange = { v -> actions.onDraft { it.copy(name = v) } },
                    label = { Text("Показник (напр. «Лічильник СЕС-1, A+»)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row {
                    OutlinedTextField(
                        value = state.draft.value,
                        onValueChange = { v -> actions.onDraft { it.copy(value = v) } },
                        label = { Text("Значення") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = state.draft.unit,
                        onValueChange = { v -> actions.onDraft { it.copy(unit = v) } },
                        label = { Text("Од.") },
                        singleLine = true,
                        modifier = Modifier.width(110.dp)
                    )
                }
                AnimatedVisibility(state.draft.error != null) {
                    Text(
                        state.draft.error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                FilledTonalButton(onClick = actions.onAddReading) { Text("Додати показник") }
            }
        }

        AppCard(Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = r.notes,
                onValueChange = { v -> actions.onUpdate { it.copy(notes = v) } },
                label = { Text("Примітки виконавця (потраплять у висновки)") },
                supportingText = { Text("${r.notes.length}/${ReportRequest.MAX_NOTES}") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            )
        }

        AnimatedVisibility(state.errors.isNotEmpty()) {
            Column {
                state.errors.forEach {
                    Text(
                        "• $it",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
        Button(onClick = actions.onGenerate, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
            Text("  Згенерувати PDF")
        }
    }
}