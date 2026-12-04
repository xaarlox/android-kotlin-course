package com.xaarlox.task18_microgrid_notifications.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xaarlox.task18_microgrid_notifications.data.NotificationSettings
import com.xaarlox.task18_microgrid_notifications.domain.AlertCategory
import com.xaarlox.task18_microgrid_notifications.domain.AlertKind
import com.xaarlox.task18_microgrid_notifications.domain.AlertStatus
import com.xaarlox.task18_microgrid_notifications.domain.ReminderType
import com.xaarlox.task18_microgrid_notifications.domain.ScheduledReminder

/** Buttons that generate an event with simulated sensor values */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SimulationCard(onSimulate: (AlertKind) -> Unit, modifier: Modifier = Modifier) {
    AppCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Згенерувати подію")
            Text(
                "Події також створюються автоматично: потрусіть телефон (вібрація ВЕУ), накрийте датчик світла " +
                        "(низька інсоляція) або змініть заряд батареї в емуляторі (СНЕ).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AlertKind.entries.filter { it != AlertKind.MAINTENANCE }.forEach { kind ->
                    OutlinedButton(onClick = { onSimulate(kind) }) { Text(kind.title) }
                }
            }
        }
    }
}

private val DelayOptions = listOf(15L to "15 с", 60L to "1 хв", 300L to "5 хв", 900L to "15 хв")

/** Planning of reminders: type + delay → WorkManager */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderPlannerCard(
    reminders: List<ScheduledReminder>,
    onSchedule: (ReminderType, Long) -> Unit,
    onCancel: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Local form state; rememberSaveable keeps it on rotation
    var type by rememberSaveable { mutableStateOf(ReminderType.PANEL_CLEANING) }
    var delaySeconds by rememberSaveable { mutableStateOf(60L) }

    AppCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Планові нагадування")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReminderType.entries.forEach { option ->
                    FilterChip(
                        selected = type == option,
                        onClick = { type = option },
                        label = { Text(option.title) })
                }
            }
            Text("Через:", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DelayOptions.forEach { (seconds, label) ->
                    FilterChip(
                        selected = delaySeconds == seconds,
                        onClick = { delaySeconds = seconds },
                        label = { Text(label) }
                    )
                }
            }
            Button(onClick = { onSchedule(type, delaySeconds) }) { Text("Запланувати") }

            if (reminders.isNotEmpty()) {
                Text("Заплановано:", style = MaterialTheme.typography.labelLarge)
                reminders.forEach { reminder ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${formatTime(reminder.fireAtMs)} — ${reminder.type.title}",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onCancel(reminder.id) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Скасувати")
                        }
                    }
                }
            }
        }
    }
}

private val SnoozeOptions = listOf(1, 5, 15)

/**
 * Notification categories: switching them on/off in the app, the system state of the channel
 * and a shortcut to the system channel settings (sound, priority are changed there)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategorySettingsCard(
    settings: NotificationSettings,
    blocked: Set<AlertCategory>,
    onToggle: (AlertCategory, Boolean) -> Unit,
    onOpenChannelSettings: (AlertCategory) -> Unit,
    onSnoozeMinutes: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    AppCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Категорії сповіщень")
            AlertCategory.entries.filter { it != AlertCategory.STATUS }.forEach { category ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Tag(category.title, categoryColor(category))
                            if (category in blocked) {
                                Text(
                                    "вимкнено в системі",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        Text(
                            category.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { onOpenChannelSettings(category) }) { Text("Налаштування каналу") }
                    }
                    Switch(
                        checked = category in settings.enabledCategories,
                        onCheckedChange = { onToggle(category, it) }
                    )
                }
            }
            Text("Тривалість відкладання:", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SnoozeOptions.forEach { minutes ->
                    FilterChip(
                        selected = settings.snoozeMinutes == minutes,
                        onClick = { onSnoozeMinutes(minutes) },
                        label = { Text("$minutes хв") }
                    )
                }
            }
        }
    }
}

/** Shown when there is no permission POST_NOTIFICATIONS or notifications are turned off for the app */
@Composable
fun PermissionCard(onRequest: () -> Unit, modifier: Modifier = Modifier) {
    val color = statusColor(AlertStatus.ACTIVE)
    AppCard(modifier.fillMaxWidth(), color = color.copy(alpha = 0.1f)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Сповіщення вимкнені", style = MaterialTheme.typography.titleMedium, color = color)
            Text(
                "Без дозволу події будуть видні лише в застосунку. Дозвольте сповіщення, щоб отримувати аварійні сигнали.",
                style = MaterialTheme.typography.bodyMedium
            )
            Button(onClick = onRequest) { Text("Дозволити") }
        }
    }
}