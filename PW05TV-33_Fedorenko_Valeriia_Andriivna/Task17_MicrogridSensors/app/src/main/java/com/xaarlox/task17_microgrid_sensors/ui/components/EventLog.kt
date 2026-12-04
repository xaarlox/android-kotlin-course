package com.xaarlox.task17_microgrid_sensors.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xaarlox.task17_microgrid_sensors.domain.ChannelRow
import com.xaarlox.task17_microgrid_sensors.domain.ThresholdEvent
import com.xaarlox.task17_microgrid_sensors.domain.ValueZone

/** Banner at the top of the screen: which channels are in the alarm zone right now */
@Composable
fun AlertBanner(alerts: List<ChannelRow>, modifier: Modifier = Modifier) {
    val color = zoneColor(ValueZone.ALERT)
    AppCard(modifier.fillMaxWidth(), color = color.copy(alpha = 0.12f)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "Перевищено поріг: ${alerts.size}",
                style = MaterialTheme.typography.titleMedium,
                color = color
            )
            alerts.forEach { row ->
                Text(
                    "• ${row.channel.microgridRole}: ${
                        formatValue(
                            row.stats.current,
                            row.channel
                        )
                    } " +
                            "(поріг ${formatThreshold(row.threshold, row.channel)})",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

/** Log of threshold crossings: only the transitions, not every reading */
@Composable
fun EventLog(events: List<ThresholdEvent>, modifier: Modifier = Modifier) {
    val alertColor = zoneColor(ValueZone.ALERT)
    val okColor = zoneColor(ValueZone.NORMAL)
    AppCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Журнал спрацювань порогів")
            if (events.isEmpty()) {
                Text(
                    "Подій ще немає. Змініть поріг або дію на сенсор (наприклад, накрийте датчик світла).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            events.forEach { event ->
                val color = if (event.raised) alertColor else okColor
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .background(color, CircleShape)
                    )
                    Text(
                        formatTime(event.timestampMs),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        (if (event.raised) "Тривога: " else "Норма: ") +
                                "${event.channel.microgridRole} — ${
                                    formatValue(
                                        event.value,
                                        event.channel
                                    )
                                }",
                        style = MaterialTheme.typography.bodySmall,
                        color = color
                    )
                }
            }
        }
    }
}