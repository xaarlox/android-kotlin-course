package com.xaarlox.task17_microgrid_sensors.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaarlox.task17_microgrid_sensors.domain.ChannelRow
import com.xaarlox.task17_microgrid_sensors.domain.ThresholdDirection
import com.xaarlox.task17_microgrid_sensors.domain.ValueZone

/**
 * Card of one microgrid channel: current value, zone, mini chart, statistics and the threshold slider.
 * The card is stateless — it receives a row and reports the user's actions through lambdas
 */
@Composable
fun ChannelCard(
    row: ChannelRow,
    hardwareName: String?,
    onThresholdChange: (Float) -> Unit,
    onThresholdReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val channel = row.channel
    val stats = row.stats
    val color = zoneColor(row.zone)

    AppCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header: role in the microgrid + phone sensor + zone badge
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        channel.microgridRole,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "${channel.sensorName} · ${channel.category.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ZoneBadge(row)
            }

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    formatValue(stats.current, channel),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = color,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "до порогу: ${formatPercent(row.ratio)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // How close the value is to the threshold (100 % = at the threshold)
            LinearProgressIndicator(
                progress = { (row.ratio ?: 0f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = color,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            SensorSparkline(
                history = stats.history,
                threshold = row.threshold,
                lineColor = color,
                thresholdColor = zoneColor(ValueZone.ALERT),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
            )

            // Statistics since monitoring was turned on
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatCell("Мін", formatNumber(stats.min))
                StatCell("Середнє", formatNumber(stats.average))
                StatCell("Макс", formatNumber(stats.max))
                StatCell("Вимірів", stats.count.toString())
                StatCell("Відхилено", stats.rejected.toString())
            }

            // Threshold setting for notifications
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Поріг сповіщення: ${formatThreshold(row.threshold, channel)}",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onThresholdReset) { Text("Скинути") }
            }
            Slider(
                value = row.threshold,
                onValueChange = onThresholdChange,
                valueRange = channel.thresholdRange
            )
            Text(
                when (channel.direction) {
                    ThresholdDirection.ABOVE -> "Тривога, коли значення вище порогу"
                    ThresholdDirection.BELOW -> "Тривога, коли значення нижче порогу"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (hardwareName != null) {
                Text(
                    "Апаратний сенсор: $hardwareName",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ZoneBadge(row: ChannelRow, modifier: Modifier = Modifier) {
    val color = zoneColor(row.zone)
    Row(
        modifier
            .background(color.copy(alpha = 0.15f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Text(row.zone.title, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Composable
private fun StatCell(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}