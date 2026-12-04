package com.xaarlox.task18_microgrid_notifications.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xaarlox.task18_microgrid_notifications.domain.AlertCategory
import com.xaarlox.task18_microgrid_notifications.ui.components.AlertCard
import com.xaarlox.task18_microgrid_notifications.ui.components.AlertDetailsDialog
import com.xaarlox.task18_microgrid_notifications.ui.components.CategorySettingsCard
import com.xaarlox.task18_microgrid_notifications.ui.components.LiveDataCard
import com.xaarlox.task18_microgrid_notifications.ui.components.PermissionCard
import com.xaarlox.task18_microgrid_notifications.ui.components.ReminderPlannerCard
import com.xaarlox.task18_microgrid_notifications.ui.components.SectionTitle
import com.xaarlox.task18_microgrid_notifications.ui.components.SimulationCard
import com.xaarlox.task18_microgrid_notifications.ui.theme.advancedScreenBackground

/** Interactive notifications of the microgrid (advanced level) */
@Composable
fun NotificationsScreen(viewModel: NotificationsViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Android 13+: runtime permission POST_NOTIFICATIONS
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshSystemState() }

    LaunchedEffect(Unit) {
        if (needsPermission(context)) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    // The user could change the notification settings in the system while the app was in the background
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshSystemState()
        onPauseOrDispose { }
    }

    state.selectedAlert?.let { alert ->
        AlertDetailsDialog(
            alert = alert,
            snoozeMinutes = state.settings.snoozeMinutes,
            onAcknowledge = { viewModel.acknowledge(alert.id) },
            onSnooze = { viewModel.snooze(alert.id) },
            onDismiss = viewModel::closeDetails
        )
    }

    Scaffold(containerColor = advancedScreenBackground()) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 16.dp,
                bottom = innerPadding.calculateBottomPadding() + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        "Сповіщення мікромережі",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Варіант 19 · мікрогрід з відновлюваними джерелами",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (!state.system.canPost) {
                item {
                    PermissionCard(onRequest = {
                        if (needsPermission(context)) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            openAppNotificationSettings(context)
                        }
                    })
                }
            }
            item {
                LiveDataCard(
                    snapshot = state.snapshot,
                    thresholds = state.thresholds,
                    liveStatusEnabled = state.settings.liveStatus,
                    onLiveStatusChange = viewModel::setLiveStatus
                )
            }

            item { SectionTitle("Відкриті події: ${state.openAlerts.size}") }
            if (state.openAlerts.isEmpty()) {
                item {
                    Text(
                        "Немає активних подій — мікромережа працює в штатному режимі.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(state.openAlerts, key = { it.id }) { alert ->
                AlertCard(
                    alert = alert,
                    snoozeMinutes = state.settings.snoozeMinutes,
                    onAcknowledge = { viewModel.acknowledge(alert.id) },
                    onSnooze = { viewModel.snooze(alert.id) },
                    onDetails = { viewModel.openAlert(alert.id) },
                    modifier = Modifier.animateItem()
                )
            }

            item { SimulationCard(onSimulate = viewModel::simulate) }
            item {
                ReminderPlannerCard(
                    reminders = state.reminders,
                    onSchedule = viewModel::scheduleReminder,
                    onCancel = viewModel::cancelReminder
                )
            }
            item {
                CategorySettingsCard(
                    settings = state.settings,
                    blocked = state.system.blockedCategories,
                    onToggle = viewModel::setCategoryEnabled,
                    onOpenChannelSettings = { openChannelSettings(context, it) },
                    onSnoozeMinutes = viewModel::setSnoozeMinutes
                )
            }

            if (state.history.isNotEmpty()) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("Історія: ${state.history.size}", Modifier.weight(1f))
                        TextButton(onClick = viewModel::clearHistory) { Text("Очистити") }
                    }
                }
                items(state.history, key = { it.id }) { alert ->
                    AlertCard(
                        alert = alert,
                        snoozeMinutes = state.settings.snoozeMinutes,
                        onAcknowledge = {},
                        onSnooze = {},
                        onDetails = { viewModel.openAlert(alert.id) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}

private fun needsPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED

/** System settings of one channel: there the user changes the sound, vibration and importance */
private fun openChannelSettings(context: Context, category: AlertCategory) {
    val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .putExtra(Settings.EXTRA_CHANNEL_ID, category.channelId)
    context.startActivity(intent)
}

private fun openAppNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    context.startActivity(intent)
}