package com.xaarlox.task17_microgrid_sensors.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaarlox.task17_microgrid_sensors.domain.ChannelRow
import com.xaarlox.task17_microgrid_sensors.domain.PanelCriteria
import com.xaarlox.task17_microgrid_sensors.domain.SensorCategory
import com.xaarlox.task17_microgrid_sensors.domain.SensorChannel
import com.xaarlox.task17_microgrid_sensors.domain.SortMode
import com.xaarlox.task17_microgrid_sensors.domain.ValueZone
import com.xaarlox.task17_microgrid_sensors.ui.ViewMode

/**
 * Selection of the sensors to display. A sensor that the device does not have is shown,
 * but it is disabled — the user sees why it is missing on the panel
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SensorSelector(
    rows: List<ChannelRow>,
    onToggle: (SensorChannel) -> Unit,
    modifier: Modifier = Modifier
) {
    AppCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Сенсори для моніторингу")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                rows.forEach { row ->
                    SelectChip(
                        label = if (row.available) row.channel.sensorName else "${row.channel.sensorName} (немає)",
                        selected = row.enabled && row.available,
                        enabled = row.available,
                        onClick = { onToggle(row.channel) }
                    )
                }
            }
            val missing = rows.count { !it.available }
            if (missing > 0) {
                Text(
                    "На цьому пристрої відсутні сенсори: $missing. В емуляторі їх можна задати в Extended Controls → Virtual sensors.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Filtering by sensor type and value range (zone), sorting and the display mode */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterSortPanel(
    criteria: PanelCriteria,
    viewMode: ViewMode,
    shown: Int,
    total: Int,
    onToggleCategory: (SensorCategory) -> Unit,
    onToggleZone: (ValueZone) -> Unit,
    onSort: (SortMode) -> Unit,
    onViewMode: (ViewMode) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Фільтри та сортування", Modifier.weight(1f))
                if (criteria.isFiltered) TextButton(onClick = onClear) { Text("Скинути") }
            }

            Label("Тип сенсора")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SensorCategory.entries.forEach { category ->
                    SelectChip(category.title, category in criteria.categories) {
                        onToggleCategory(
                            category
                        )
                    }
                }
            }

            Label("Діапазон значень")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ValueZone.entries.forEach { zone ->
                    SelectChip(zone.title, zone in criteria.zones) { onToggleZone(zone) }
                }
            }

            Label("Сортування")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SortMode.entries.forEach { sort ->
                    SelectChip(sort.title, criteria.sort == sort) { onSort(sort) }
                }
            }

            Label("Відображення")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ViewMode.entries.forEach { mode ->
                    SelectChip(mode.title, viewMode == mode) { onViewMode(mode) }
                }
            }

            Text(
                "Показано каналів: $shown з $total",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
    )
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun SelectChip(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = { Text(label) },
        leadingIcon = if (selected) {
            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
        } else null
    )
}