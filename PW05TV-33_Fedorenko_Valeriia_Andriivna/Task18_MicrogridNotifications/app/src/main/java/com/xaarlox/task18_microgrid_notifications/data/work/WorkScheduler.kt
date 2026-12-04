package com.xaarlox.task18_microgrid_notifications.data.work

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.xaarlox.task18_microgrid_notifications.domain.AlertPayload
import com.xaarlox.task18_microgrid_notifications.domain.ReminderType
import com.xaarlox.task18_microgrid_notifications.domain.ScheduledReminder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Planning of delayed notifications with WorkManager.
 *
 * WorkManager is chosen instead of AlarmManager because it guarantees execution
 * (the task survives the closing of the app and even a reboot) and does not need the exact alarm permission.
 * Unique work names let us replace ("snooze again") or cancel a specific task
 */
class WorkScheduler(context: Context) {

    private val workManager = WorkManager.getInstance(context)

    private val _reminders = MutableStateFlow<List<ScheduledReminder>>(emptyList())
    val reminders: StateFlow<List<ScheduledReminder>> = _reminders.asStateFlow()

    /** "Відкласти": the alert will come back after [minutes] */
    fun scheduleSnooze(payload: AlertPayload, minutes: Int) {
        val request = OneTimeWorkRequestBuilder<MicrogridAlertWorker>()
            .setInitialDelay(minutes.toLong(), TimeUnit.MINUTES)
            .setInputData(
                workDataOf(
                    MicrogridAlertWorker.KEY_MODE to MicrogridAlertWorker.MODE_SNOOZE,
                    MicrogridAlertWorker.KEY_ID to payload.id,
                    MicrogridAlertWorker.KEY_KIND to payload.kind.name,
                    MicrogridAlertWorker.KEY_TITLE to payload.title,
                    MicrogridAlertWorker.KEY_MESSAGE to payload.message
                )
            )
            .addTag(TAG)
            .build()
        // REPLACE: a repeated "snooze" restarts the timer instead of creating a second task
        workManager.enqueueUniqueWork(snoozeName(payload.id), ExistingWorkPolicy.REPLACE, request)
    }

    fun cancelSnooze(alertId: Int) {
        workManager.cancelUniqueWork(snoozeName(alertId))
    }

    /** A planned maintenance reminder in [delaySeconds] seconds */
    fun scheduleReminder(type: ReminderType, delaySeconds: Long): ScheduledReminder {
        val reminder = ScheduledReminder(
            id = UUID.randomUUID().toString(),
            type = type,
            fireAtMs = System.currentTimeMillis() + delaySeconds * 1000
        )
        val request = OneTimeWorkRequestBuilder<MicrogridAlertWorker>()
            .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
            .setInputData(
                workDataOf(
                    MicrogridAlertWorker.KEY_MODE to MicrogridAlertWorker.MODE_REMINDER,
                    MicrogridAlertWorker.KEY_REMINDER_ID to reminder.id,
                    MicrogridAlertWorker.KEY_REMINDER_TYPE to type.name
                )
            )
            .addTag(TAG)
            .build()
        workManager.enqueueUniqueWork(
            reminderName(reminder.id),
            ExistingWorkPolicy.REPLACE,
            request
        )
        _reminders.update { (it + reminder).sortedBy { r -> r.fireAtMs } }
        return reminder
    }

    fun cancelReminder(reminderId: String) {
        workManager.cancelUniqueWork(reminderName(reminderId))
        markFired(reminderId)
    }

    /** Called by the worker: the reminder has been shown, it is no longer "planned" */
    fun markFired(reminderId: String) {
        _reminders.update { list -> list.filterNot { it.id == reminderId } }
    }

    private fun snoozeName(id: Int) = "snooze-$id"
    private fun reminderName(id: String) = "reminder-$id"

    private companion object {
        const val TAG = "microgrid_notifications"
    }
}