package com.xaarlox.task18_microgrid_notifications.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xaarlox.task18_microgrid_notifications.MicrogridApp
import com.xaarlox.task18_microgrid_notifications.data.NotificationSettings
import com.xaarlox.task18_microgrid_notifications.domain.AlertCategory
import com.xaarlox.task18_microgrid_notifications.domain.AlertDetector
import com.xaarlox.task18_microgrid_notifications.domain.AlertKind
import com.xaarlox.task18_microgrid_notifications.domain.AlertThresholds
import com.xaarlox.task18_microgrid_notifications.domain.MicrogridAlert
import com.xaarlox.task18_microgrid_notifications.domain.MicrogridSnapshot
import com.xaarlox.task18_microgrid_notifications.domain.ReminderType
import com.xaarlox.task18_microgrid_notifications.domain.ScheduledReminder
import com.xaarlox.task18_microgrid_notifications.domain.describe
import com.xaarlox.task18_microgrid_notifications.domain.simulated
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** What the system says about notifications: permission and channels turned off by the user */
data class SystemNotificationState(
    val canPost: Boolean = true,
    val blockedCategories: Set<AlertCategory> = emptySet()
)

data class NotificationsUiState(
    val snapshot: MicrogridSnapshot = MicrogridSnapshot(),
    val thresholds: AlertThresholds = AlertThresholds(),
    val alerts: List<MicrogridAlert> = emptyList(),
    val settings: NotificationSettings = NotificationSettings(),
    val reminders: List<ScheduledReminder> = emptyList(),
    val selectedAlert: MicrogridAlert? = null,
    val system: SystemNotificationState = SystemNotificationState()
) {
    val openAlerts: List<MicrogridAlert> get() = alerts.filter { it.isOpen }
    val history: List<MicrogridAlert> get() = alerts.filterNot { it.isOpen }
}

/**
 * The screen ViewModel. It does not store alerts itself — it observes AlertCenter,
 * which is also changed by the notification buttons and WorkManager. Thanks to StateFlow
 * the screen immediately shows what happened in the notification shade, and vice versa
 */
@OptIn(FlowPreview::class)
class NotificationsViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as MicrogridApp).container
    private val alertCenter = container.alertCenter
    private val preferences = container.preferences
    private val scheduler = container.scheduler
    private val notifier = container.notifier

    private val detector = AlertDetector()
    private val snapshot = MutableStateFlow(MicrogridSnapshot())
    private val selectedAlertId = MutableStateFlow<Int?>(null)
    private val system = MutableStateFlow(readSystemState())

    init {
        // 1) Real-time data: sensors + battery. 500 ms is enough for the UI and the detector
        viewModelScope.launch {
            container.monitor.snapshots()
                .sample(SNAPSHOT_PERIOD_MS)
                .collect { snapshot.value = it }
        }

        // 2) Event detector. It works on a timer, because the condition must hold for some time
        //    even when the sensor value does not change (the light sensor reports only changes)
        viewModelScope.launch {
            while (isActive) {
                val current = snapshot.value.copy(timestampMs = System.currentTimeMillis())
                detector.evaluate(current).forEach { kind ->
                    alertCenter.raise(kind, kind.describe(current, detector.thresholds))
                }
                delay(DETECTOR_PERIOD_MS)
            }
        }

        // 3) The "live status" notification: updated not more often than every 2 s
        viewModelScope.launch {
            combine(
                preferences.settings.map { it.liveStatus }.distinctUntilChanged(),
                snapshot.sample(LIVE_PERIOD_MS).onStart { emit(snapshot.value) }
            ) { enabled, data -> enabled to data }
                .collect { (enabled, data) ->
                    if (enabled) notifier.showLiveStatus(data) else notifier.cancelLiveStatus()
                }
        }
    }

    val uiState: StateFlow<NotificationsUiState> = combine(
        snapshot,
        alertCenter.alerts,
        preferences.settings,
        scheduler.reminders,
        combine(selectedAlertId, system) { id, sys -> id to sys }
    ) { data, alerts, settings, reminders, (selectedId, sys) ->
        NotificationsUiState(
            snapshot = data,
            thresholds = detector.thresholds,
            alerts = alerts,
            settings = settings,
            reminders = reminders,
            selectedAlert = selectedId?.let { id -> alerts.firstOrNull { it.id == id } },
            system = sys
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotificationsUiState())

    fun acknowledge(id: Int) = alertCenter.acknowledge(id)

    fun snooze(id: Int) = alertCenter.snooze(id)

    /** Opened from the "Деталі" button / a tap on the notification, or from the alert card */
    fun openAlert(id: Int) {
        selectedAlertId.value = id
    }

    fun closeDetails() {
        selectedAlertId.value = null
    }

    /** "Simulate an event": convenient on the emulator and during the defence of the work */
    fun simulate(kind: AlertKind) {
        val data = kind.simulated(snapshot.value, detector.thresholds)
        alertCenter.raise(kind, kind.describe(data, detector.thresholds))
    }

    fun clearHistory() = alertCenter.clearHistory()

    fun scheduleReminder(type: ReminderType, delaySeconds: Long) {
        scheduler.scheduleReminder(type, delaySeconds)
    }

    fun cancelReminder(id: String) = scheduler.cancelReminder(id)

    fun setCategoryEnabled(category: AlertCategory, enabled: Boolean) {
        preferences.setCategoryEnabled(category, enabled)
        alertCenter.resyncNotifications()
    }

    fun setLiveStatus(enabled: Boolean) = preferences.setLiveStatus(enabled)

    fun setSnoozeMinutes(minutes: Int) = preferences.setSnoozeMinutes(minutes)

    /** Called after the permission dialog and when the screen returns (the user could change the system settings) */
    fun refreshSystemState() {
        val fresh = readSystemState()
        if (fresh == system.value) return
        system.value = fresh
        // E.g. the permission has just been granted — post the notifications of already open alerts
        alertCenter.resyncNotifications()
    }

    private fun readSystemState() = SystemNotificationState(
        canPost = notifier.hasPermission() && notifier.areNotificationsEnabled(),
        blockedCategories = AlertCategory.entries.filter { notifier.isChannelBlocked(it) }.toSet()
    )

    override fun onCleared() {
        // Without the screen there is nobody to update the live data — remove the stale notification
        notifier.cancelLiveStatus()
    }

    private companion object {
        const val SNAPSHOT_PERIOD_MS = 500L
        const val DETECTOR_PERIOD_MS = 1_000L
        const val LIVE_PERIOD_MS = 2_000L
    }
}