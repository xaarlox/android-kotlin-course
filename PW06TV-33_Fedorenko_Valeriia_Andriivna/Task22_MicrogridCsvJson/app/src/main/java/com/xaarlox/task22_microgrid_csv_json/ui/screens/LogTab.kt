package com.xaarlox.task22_microgrid_csv_json.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaarlox.task22_microgrid_csv_json.domain.EnergyRecord
import com.xaarlox.task22_microgrid_csv_json.domain.RecordQuery
import com.xaarlox.task22_microgrid_csv_json.ui.LogView
import com.xaarlox.task22_microgrid_csv_json.ui.components.AppCard
import com.xaarlox.task22_microgrid_csv_json.ui.components.FilterActions
import com.xaarlox.task22_microgrid_csv_json.ui.components.FilterPanel
import com.xaarlox.task22_microgrid_csv_json.ui.components.RecordCard
import com.xaarlox.task22_microgrid_csv_json.domain.DateTimes

/** Records are drawn lazily: with 1000+ demo rows only the visible cards are composed */
@Composable
fun LogTab(
    view: LogView,
    query: RecordQuery,
    dates: DateTimes,
    loading: Boolean,
    filterActions: FilterActions,
    onEdit: (EnergyRecord) -> Unit,
    onDelete: (EnergyRecord) -> Unit,
    onSeedDemo: () -> Unit,
    contentPadding: PaddingValues
) {
    var filtersExpanded by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    FilterPanel(query, dates, filterActions, showDetails = filtersExpanded)
                    TextButton(onClick = { filtersExpanded = !filtersExpanded }) {
                        Text(if (filtersExpanded) "Сховати фільтри" else "Більше фільтрів (джерела, статус, пошук)")
                    }
                }
            }
        }
        item {
            Text(
                if (loading) "Читання файлу…" else "Показано ${view.visible.size} із ${view.total} записів",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (!loading && view.total == 0) {
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Журнал порожній", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Додайте запис у вкладці «Додати», імпортуйте файл або згенеруйте демо-дані за 30 днів",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(
                            onClick = onSeedDemo,
                            modifier = Modifier.padding(top = 8.dp)
                        ) { Text("Згенерувати демо-дані") }
                    }
                }
            }
        }
        items(view.visible, key = { it.id }) { record ->
            RecordCard(
                record = record,
                dates = dates,
                onEdit = { onEdit(record) },
                onDelete = { onDelete(record) },
                // Smooth reordering when the sort or filter changes
                modifier = Modifier.animateItem()
            )
        }
    }
}