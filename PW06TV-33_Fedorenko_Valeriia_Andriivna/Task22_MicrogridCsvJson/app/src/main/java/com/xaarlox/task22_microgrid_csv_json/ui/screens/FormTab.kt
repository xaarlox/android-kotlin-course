package com.xaarlox.task22_microgrid_csv_json.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.xaarlox.task22_microgrid_csv_json.domain.FormField
import com.xaarlox.task22_microgrid_csv_json.domain.RecordForm
import com.xaarlox.task22_microgrid_csv_json.domain.RecordRules
import com.xaarlox.task22_microgrid_csv_json.domain.RecordStatus
import com.xaarlox.task22_microgrid_csv_json.domain.SourceType
import com.xaarlox.task22_microgrid_csv_json.domain.StorageFormat
import com.xaarlox.task22_microgrid_csv_json.ui.FormState
import com.xaarlox.task22_microgrid_csv_json.ui.components.AppCard

class FormActions(
    val onChange: ((RecordForm) -> RecordForm) -> Unit,
    val onNow: () -> Unit,
    val onFillEnergy: (Double) -> Unit,
    val onSubmit: () -> Unit,
    val onCancelEdit: () -> Unit
)

/** Input form; errors come from RecordFormValidator and are shown under the fields */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FormTab(
    state: FormState,
    format: StorageFormat,
    actions: FormActions,
    contentPadding: PaddingValues
) {
    val f = state.form
    val e = state.errors
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (state.editingId != null) "Редагування запису" else "Новий запис",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Запис буде збережено у файл ${format.title} у внутрішньому сховищі",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = f.dateTime,
                    onValueChange = { v -> actions.onChange { it.copy(dateTime = v) } },
                    label = { Text("Дата і час") },
                    placeholder = { Text("2026-12-11T10:30") },
                    isError = FormField.DATE in e,
                    supportingText = { e[FormField.DATE]?.let { Text(it) } },
                    trailingIcon = {
                        IconButton(onClick = actions.onNow) {
                            Icon(
                                Icons.Filled.Schedule,
                                contentDescription = "Зараз"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Тип джерела", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SourceType.entries.forEach { type ->
                        FilterChip(
                            selected = f.sourceType == type,
                            onClick = { actions.onChange { it.copy(sourceType = type) } },
                            label = { Text(type.shortTitle) }
                        )
                    }
                }

                OutlinedTextField(
                    value = f.sourceName,
                    onValueChange = { v -> actions.onChange { it.copy(sourceName = v) } },
                    label = { Text("Назва джерела") },
                    isError = FormField.NAME in e,
                    supportingText = {
                        Text(
                            e[FormField.NAME] ?: "${f.sourceName.length}/${RecordRules.MAX_NAME}"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row {
                    NumberField(
                        value = f.power,
                        onValueChange = { v -> actions.onChange { it.copy(power = v) } },
                        label = "Потужність, кВт",
                        error = e[FormField.POWER],
                        hint = if (RecordRules.allowsNegative(f.sourceType)) "«−» = розряд/експорт" else null,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    NumberField(
                        value = f.energy,
                        onValueChange = { v -> actions.onChange { it.copy(energy = v) } },
                        label = "Енергія, кВт·год",
                        error = e[FormField.ENERGY],
                        modifier = Modifier.weight(1f)
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Енергія = P ×",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(top = 14.dp)
                    )
                    listOf(1.0, 3.0, 24.0).forEach { h ->
                        AssistChip(
                            onClick = { actions.onFillEnergy(h) },
                            label = { Text("${h.toInt()} год") })
                    }
                }

                Text("Статус", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RecordStatus.entries.forEach { status ->
                        FilterChip(
                            selected = f.status == status,
                            onClick = { actions.onChange { it.copy(status = status) } },
                            label = { Text(status.title) }
                        )
                    }
                }

                Row {
                    NumberField(
                        value = f.voltage,
                        onValueChange = { v -> actions.onChange { it.copy(voltage = v) } },
                        label = "Напруга, В (необов.)",
                        error = e[FormField.VOLTAGE],
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    NumberField(
                        value = f.frequency,
                        onValueChange = { v -> actions.onChange { it.copy(frequency = v) } },
                        label = "Частота, Гц (необов.)",
                        error = e[FormField.FREQUENCY],
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = f.note,
                    onValueChange = { v -> actions.onChange { it.copy(note = v) } },
                    label = { Text("Примітка") },
                    isError = FormField.NOTE in e,
                    supportingText = {
                        Text(
                            e[FormField.NOTE] ?: "${f.note.length}/${RecordRules.MAX_NOTE}"
                        )
                    },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                AnimatedVisibility(FormField.GENERAL in e) {
                    Text(
                        e[FormField.GENERAL].orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Row {
                    Button(onClick = actions.onSubmit, modifier = Modifier.weight(1f)) {
                        Text(if (state.editingId != null) "Зберегти зміни" else "Додати запис")
                    }
                    if (state.editingId != null) {
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = actions.onCancelEdit) { Text("Скасувати") }
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    modifier: Modifier = Modifier,
    hint: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = { (error ?: hint)?.let { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier
    )
}