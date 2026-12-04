package com.xaarlox.task18_microgrid_notifications.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xaarlox.task18_microgrid_notifications.domain.AlertStatus
import com.xaarlox.task18_microgrid_notifications.domain.MicrogridAlert

/**
 * Alert card in the app. Its buttons do the same as the notification buttons,
 * so the user may react in either place — the state is common
 */
@Composable
fun AlertCard(
    alert: MicrogridAlert,
    snoozeMinutes: Int,
    onAcknowledge: () -> Unit,
    onSnooze: () -> Unit,
    onDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    // The background smoothly changes color when the status changes (e.g. after a button in the notification)
    val background by animateColorAsState(
        targetValue = statusColor(alert.status).copy(alpha = 0.08f),
        label = "alertBackground"
    )
    AppCard(modifier
        .fillMaxWidth()
        .clickable(onClick = onDetails), color = background) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Tag(alert.category.title, categoryColor(alert.category))
                Tag(alert.status.title, statusColor(alert.status))
                if (alert.repeatCount > 0) Tag(
                    "повтор ×${alert.repeatCount}",
                    MaterialTheme.colorScheme.outline
                )
            }
            Text(
                alert.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(alert.message, style = MaterialTheme.typography.bodyMedium)
            Text(
                buildString {
                    append("Створено о ${formatTime(alert.createdAtMs)}")
                    alert.snoozedUntilMs?.let { append(" · повернеться о ${formatTime(it)}") }
                    if (!alert.postedToSystem) append(" · категорія вимкнена, лише в застосунку")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (alert.status == AlertStatus.ACTIVE) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onAcknowledge) { Text("Підтвердити") }
                    OutlinedButton(onClick = onSnooze) { Text("Відкласти $snoozeMinutes хв") }
                }
            } else if (alert.status == AlertStatus.SNOOZED) {
                Button(onClick = onAcknowledge) { Text("Підтвердити зараз") }
            }
        }
    }
}

/** Details dialog — opened by the "Деталі" button in the notification */
@Composable
fun AlertDetailsDialog(
    alert: MicrogridAlert,
    snoozeMinutes: Int,
    onAcknowledge: () -> Unit,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(alert.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tag(alert.category.title, categoryColor(alert.category))
                    Tag(alert.status.title, statusColor(alert.status))
                }
                Text(alert.message, style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Ідентифікатор сповіщення: ${alert.id}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Канал: ${alert.category.channelId}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Створено: ${formatTime(alert.createdAtMs)}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (alert.repeatCount > 0) {
                    Text(
                        "Відкладалось і поверталось: ${alert.repeatCount} раз(и)",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            if (alert.isOpen) {
                Button(onClick = { onAcknowledge(); onDismiss() }) { Text("Підтвердити") }
            } else {
                TextButton(onClick = onDismiss) { Text("Закрити") }
            }
        },
        dismissButton = {
            if (alert.status == AlertStatus.ACTIVE) {
                TextButton(onClick = { onSnooze(); onDismiss() }) { Text("Відкласти $snoozeMinutes хв") }
            }
        }
    )
}