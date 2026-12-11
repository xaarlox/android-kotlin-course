package com.xaarlox.task22_microgrid_csv_json.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaarlox.task22_microgrid_csv_json.domain.DateTimes
import com.xaarlox.task22_microgrid_csv_json.domain.PeriodPreset
import com.xaarlox.task22_microgrid_csv_json.domain.RecordQuery
import com.xaarlox.task22_microgrid_csv_json.domain.RecordStatus
import com.xaarlox.task22_microgrid_csv_json.domain.SortField
import com.xaarlox.task22_microgrid_csv_json.domain.SourceType

/** Callbacks of the filter panel, grouped to keep signatures short */
class FilterActions(
    val onPreset: (PeriodPreset) -> Unit,
    val onCustomRange: (Long, Long) -> Unit,
    val onType: (SourceType) -> Unit,
    val onStatus: (RecordStatus) -> Unit,
    val onSearch: (String) -> Unit,
    val onSort: (SortField) -> Unit,
    val onReset: () -> Unit
)

/** Period (presets + date range picker), source types, statuses, text search and sorting */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FilterPanel(
    query: RecordQuery,
    dates: DateTimes,
    actions: FilterActions,
    showSort: Boolean = true,
    showDetails: Boolean = true
) {
    var pickRange by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "Період",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PeriodPreset.entries.filter { it != PeriodPreset.CUSTOM }.forEach { preset ->
                FilterChip(
                    selected = query.preset == preset,
                    onClick = { actions.onPreset(preset) },
                    label = { Text(preset.title) }
                )
            }
            FilterChip(
                selected = query.preset == PeriodPreset.CUSTOM,
                onClick = { pickRange = true },
                label = {
                    Text(
                        if (query.preset == PeriodPreset.CUSTOM && query.fromMillis != null && query.toMillis != null)
                            "${dates.dayLabel(query.fromMillis)} – ${dates.dayLabel(query.toMillis)}"
                        else PeriodPreset.CUSTOM.title
                    )
                },
                leadingIcon = { Icon(Icons.Filled.DateRange, contentDescription = null) }
            )
        }

        AnimatedVisibility(showDetails) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Джерела",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SourceType.entries.forEach { type ->
                        FilterChip(
                            selected = type in query.types,
                            onClick = { actions.onType(type) },
                            label = { Text(type.shortTitle) }
                        )
                    }
                }
                Text(
                    "Статус",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RecordStatus.entries.forEach { status ->
                        FilterChip(
                            selected = status in query.statuses,
                            onClick = { actions.onStatus(status) },
                            label = { Text(status.title) }
                        )
                    }
                }
                OutlinedTextField(
                    value = query.search,
                    onValueChange = actions.onSearch,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Пошук за назвою або приміткою") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.search.isNotEmpty()) {
                            IconButton(onClick = { actions.onSearch("") }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Очистити пошук")
                            }
                        }
                    }
                )
            }
        }

        if (showSort) {
            Text(
                "Сортування",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SortField.entries.forEach { field ->
                    val active = query.sort == field
                    FilterChip(
                        selected = active,
                        onClick = { actions.onSort(field) },
                        label = { Text(field.title) },
                        trailingIcon = if (active) {
                            {
                                Icon(
                                    if (query.descending) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                                    contentDescription = if (query.descending) "За спаданням" else "За зростанням"
                                )
                            }
                        } else null
                    )
                }
            }
        }
        if (query.isFiltered) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = actions.onReset,
                    modifier = Modifier.padding(0.dp)
                ) { Text("Скинути фільтри") }
            }
        }
    }

    if (pickRange) {
        val state = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { pickRange = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val start = state.selectedStartDateMillis
                        val end = state.selectedEndDateMillis ?: start
                        if (start != null && end != null) actions.onCustomRange(start, end)
                        pickRange = false
                    },
                    enabled = state.selectedStartDateMillis != null
                ) { Text("Застосувати") }
            },
            dismissButton = { TextButton(onClick = { pickRange = false }) { Text("Скасувати") } }
        ) {
            DateRangePicker(state = state, modifier = Modifier.weight(1f))
        }
    }
}