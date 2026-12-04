package com.xaarlox.task18_microgrid_notifications.data

import com.xaarlox.task18_microgrid_notifications.data.notification.MicrogridNotifier
import com.xaarlox.task18_microgrid_notifications.data.work.WorkScheduler
import com.xaarlox.task18_microgrid_notifications.domain.AlertKind
import com.xaarlox.task18_microgrid_notifications.domain.AlertPayload
import com.xaarlox.task18_microgrid_notifications.domain.AlertStatus
import com.xaarlox.task18_microgrid_notifications.domain.MicrogridAlert
import com.xaarlox.task18_microgrid_notifications.domain.ReminderType
import com.xaarlox.task18_microgrid_notifications.domain.toPayload
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger

/**
 * The single source of truth about alerts.
 *
 * The same object is used by the screen (ViewModel), by the receiver of notification buttons and by WorkManager workers.
 * Any change of the status goes through here and does two things at once:
 *  1) updates [alerts] (StateFlow) — the UI redraws itself;
 *  2) posts / cancels the system notification — the notification shade shows the same state.
 * That is how the notifications and the app stay synchronized in both directions
 */
class AlertCenter(
    private val notifier: MicrogridNotifier,
    private val preferences: NotificationPreferences,
    private val scheduler: WorkScheduler
) {
    private val _alerts = MutableStateFlow<List<MicrogridAlert>>(emptyList())
    val alerts: StateFlow<List<MicrogridAlert>> = _alerts.asStateFlow()

    // Ids are unique within the process; the seed reduces the chance of clashing with notifications left from a previous run
    private val nextId = AtomicInteger(
        MicrogridNotifier.FIRST_ALERT_ID + ((System.currentTimeMillis() / 1000) % 10_000).toInt() * 10
    )

    /** A new event from sensors or from the "simulate" button */
    fun raise(kind: AlertKind, message: String, title: String = kind.title): MicrogridAlert {
        val alert = MicrogridAlert(
            id = nextId.getAndIncrement(),
            kind = kind,
            title = title,
            message = message,
            createdAtMs = System.currentTimeMillis(),
            postedToSystem = kind.category in preferences.settings.value.enabledCategories
        )
        _alerts.update { (listOf(alert) + it).take(MAX_ALERTS) }
        post(alert)
        return alert
    }

    fun raiseReminder(type: ReminderType): MicrogridAlert =
        raise(AlertKind.MAINTENANCE, type.message, title = type.title)

    /** "Підтвердити" — from the notification or from the app */
    fun acknowledge(id: Int) {
        setStatus(id, AlertStatus.ACKNOWLEDGED)
        scheduler.cancelSnooze(id)
        notifier.cancel(id)
        refreshSummary()
    }

    /**
     * "Відкласти": the notification disappears, WorkManager will bring it back later.
     * [fallback] is used when the process was restarted and the alert is not in memory anymore
     */
    fun snooze(id: Int, fallback: AlertPayload? = null) {
        val minutes = preferences.settings.value.snoozeMinutes
        val alert = find(id) ?: fallback?.let { restore(it) } ?: return
        update(id) {
            it.copy(
                status = AlertStatus.SNOOZED,
                snoozedUntilMs = System.currentTimeMillis() + minutes * 60_000L
            )
        }
        notifier.cancel(id)
        scheduler.scheduleSnooze(alert.toPayload(), minutes)
        refreshSummary()
    }

    /** The user swiped the notification away. Only an active alert changes its status */
    fun markDismissed(id: Int) {
        if (find(id)?.status == AlertStatus.ACTIVE) setStatus(id, AlertStatus.DISMISSED)
        refreshSummary()
    }

    /** Called by the worker when the snooze time is over */
    fun reactivate(payload: AlertPayload) {
        val existing = find(payload.id) ?: restore(payload)
        // If the user confirmed the alert in the meantime, it must not come back
        if (existing.status == AlertStatus.ACKNOWLEDGED) return
        update(payload.id) {
            it.copy(
                status = AlertStatus.ACTIVE,
                snoozedUntilMs = null,
                repeatCount = it.repeatCount + 1,
                postedToSystem = it.category in preferences.settings.value.enabledCategories
            )
        }
        find(payload.id)?.let { post(it) }
    }

    /** Removes closed alerts from the history */
    fun clearHistory() = _alerts.update { list -> list.filter { it.isOpen } }

    /** After the category settings change — show / hide the system notifications of open alerts */
    fun resyncNotifications() {
        val enabled = preferences.settings.value.enabledCategories
        _alerts.value.filter { it.status == AlertStatus.ACTIVE }.forEach { alert ->
            val shouldPost = alert.category in enabled
            update(alert.id) { it.copy(postedToSystem = shouldPost) }
            if (shouldPost) notifier.showAlert(alert, preferences.settings.value.snoozeMinutes)
            else notifier.cancel(alert.id)
        }
        refreshSummary()
    }

    fun find(id: Int): MicrogridAlert? = _alerts.value.firstOrNull { it.id == id }

    private fun post(alert: MicrogridAlert) {
        if (alert.postedToSystem) notifier.showAlert(
            alert,
            preferences.settings.value.snoozeMinutes
        )
        refreshSummary()
    }

    private fun restore(payload: AlertPayload): MicrogridAlert {
        val alert = MicrogridAlert(
            id = payload.id,
            kind = payload.kind,
            title = payload.title,
            message = payload.message,
            createdAtMs = System.currentTimeMillis()
        )
        _alerts.update { listOf(alert) + it }
        return alert
    }

    private fun refreshSummary() {
        notifier.updateSummary(_alerts.value.filter { it.status == AlertStatus.ACTIVE && it.postedToSystem })
    }

    private fun setStatus(id: Int, status: AlertStatus) =
        update(id) { it.copy(status = status, snoozedUntilMs = null) }

    private fun update(id: Int, transform: (MicrogridAlert) -> MicrogridAlert) {
        _alerts.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    private companion object {
        const val MAX_ALERTS = 50
    }
}