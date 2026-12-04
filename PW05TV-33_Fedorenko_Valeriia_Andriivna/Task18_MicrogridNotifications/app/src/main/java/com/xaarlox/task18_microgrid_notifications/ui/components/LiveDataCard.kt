package com.xaarlox.task18_microgrid_notifications.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaarlox.task18_microgrid_notifications.domain.AlertStatus
import com.xaarlox.task18_microgrid_notifications.domain.AlertThresholds
import com.xaarlox.task18_microgrid_notifications.domain.MicrogridSnapshot
import com.xaarlox.task18_microgrid_notifications.domain.fmt

/**
 * Live sensor data of the microgrid + the switch of the ongoing status notification.
 * Values are red when the automatic detector considers them dangerous
 */
@Composable
fun LiveDataCard(
    snapshot: MicrogridSnapshot,
    thresholds: AlertThresholds,
    liveStatusEnabled: Boolean,
    onLiveStatusChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val alarm = statusColor(AlertStatus.ACTIVE)
    val normal = MaterialTheme.colorScheme.onSurface

    AppCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Дані сенсорів у реальному часі")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Metric(
                    label = "Генерація СЕС",
                    value = snapshot.pvPowerKw?.let { "${fmt(it)} кВт" } ?: "—",
                    hint = snapshot.lightLux?.let { "${fmt(it, 0)} лк" } ?: "немає датчика світла",
                    highlight = snapshot.lightLux?.let { it < thresholds.lowLightLux } == true,
                    alarmColor = alarm,
                    normalColor = normal
                )
                Metric(
                    label = "Вібрація ВЕУ",
                    value = snapshot.vibration?.let { "${fmt(it, 2)} м/с²" } ?: "—",
                    hint = "поріг ${fmt(thresholds.vibration)}",
                    highlight = snapshot.vibration?.let { it > thresholds.vibration } == true,
                    alarmColor = alarm,
                    normalColor = normal
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Metric(
                    label = "Заряд СНЕ",
                    value = snapshot.storagePercent?.let { "$it %" } ?: "—",
                    hint = if (snapshot.storageCharging) "заряджається" else "розряджається",
                    highlight = snapshot.storagePercent?.let { it < thresholds.storageLowPercent } == true,
                    alarmColor = alarm,
                    normalColor = normal
                )
                Metric(
                    label = "Температура СНЕ",
                    value = snapshot.storageTempC?.let { "${fmt(it)} °C" } ?: "—",
                    hint = "поріг ${fmt(thresholds.storageHotC, 0)} °C",
                    highlight = snapshot.storageTempC?.let { it > thresholds.storageHotC } == true,
                    alarmColor = alarm,
                    normalColor = normal
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Живий статус у шторці", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Постійне тихе сповіщення, оновлюється кожні 2 с",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = liveStatusEnabled, onCheckedChange = onLiveStatusChange)
            }
        }
    }
}

@Composable
private fun Metric(
    label: String,
    value: String,
    hint: String,
    highlight: Boolean,
    alarmColor: Color,
    normalColor: Color
) {
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (highlight) alarmColor else normalColor
        )
        Text(
            hint,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}