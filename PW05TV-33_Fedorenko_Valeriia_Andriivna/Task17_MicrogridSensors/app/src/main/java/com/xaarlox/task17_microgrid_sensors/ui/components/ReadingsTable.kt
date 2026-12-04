package com.xaarlox.task17_microgrid_sensors.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xaarlox.task17_microgrid_sensors.domain.ChannelRow

private val NameWidth = 150.dp
private val CellWidth = 78.dp

/**
 * Tabular view of the monitored channels (the same filtered and sorted list as the cards).
 * The table scrolls horizontally, so it fits narrow screens
 */
@Composable
fun ReadingsTable(rows: List<ChannelRow>, modifier: Modifier = Modifier) {
    AppCard(modifier.fillMaxWidth()) {
        Column(
            Modifier
                .padding(vertical = 12.dp)
                .horizontalScroll(rememberScrollState())
        ) {
            TableRow(
                cells = listOf("Канал", "Зараз", "Мін", "Сер.", "Макс", "Поріг", "Стан"),
                header = true
            )
            HorizontalDivider()
            rows.forEach { row ->
                val stats = row.stats
                TableRow(
                    cells = listOf(
                        "${row.channel.sensorName}, ${row.channel.unit}",
                        formatNumber(stats.current),
                        formatNumber(stats.min),
                        formatNumber(stats.average),
                        formatNumber(stats.max),
                        "${row.channel.direction.sign} ${formatNumber(row.threshold)}",
                        row.zone.title
                    ),
                    statusColor = zoneColor(row.zone)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
            }
        }
    }
}

@Composable
private fun TableRow(cells: List<String>, header: Boolean = false, statusColor: Color? = null) {
    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        cells.forEachIndexed { index, text ->
            val isStatus = index == cells.lastIndex && statusColor != null
            val width: Dp = if (index == 0) NameWidth else CellWidth
            Text(
                text = text,
                modifier = Modifier
                    .width(width)
                    .then(
                        if (isStatus) Modifier.background(statusColor!!.copy(alpha = 0.15f)) else Modifier
                    )
                    .padding(horizontal = 4.dp),
                style = if (header) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
                fontWeight = if (header || isStatus) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isStatus) statusColor!! else MaterialTheme.colorScheme.onSurface,
                textAlign = if (index == 0) TextAlign.Start else TextAlign.End
            )
        }
    }
}