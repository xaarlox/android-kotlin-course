package com.xaarlox.task18_microgrid_notifications.data.work

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.xaarlox.task18_microgrid_notifications.MicrogridApp
import com.xaarlox.task18_microgrid_notifications.domain.AlertKind
import com.xaarlox.task18_microgrid_notifications.domain.AlertPayload
import com.xaarlox.task18_microgrid_notifications.domain.ReminderType

/**
 * Background task of WorkManager that shows a notification at the scheduled time:
 *  - MODE_SNOOZE — returns a snoozed alert;
 *  - MODE_REMINDER — shows a planned maintenance reminder.
 * All the data comes in inputData, so the worker works even if the app process was killed in the meantime
 */
class MicrogridAlertWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val container = (applicationContext as MicrogridApp).container
        when (inputData.getString(KEY_MODE)) {
            MODE_SNOOZE -> {
                val kind = inputData.getString(KEY_KIND)
                    ?.let { name -> AlertKind.entries.firstOrNull { it.name == name } }
                    ?: return Result.failure()
                val payload = AlertPayload(
                    id = inputData.getInt(KEY_ID, -1),
                    kind = kind,
                    title = inputData.getString(KEY_TITLE) ?: kind.title,
                    message = inputData.getString(KEY_MESSAGE) ?: ""
                )
                if (payload.id < 0) return Result.failure()
                container.alertCenter.reactivate(payload)
            }

            MODE_REMINDER -> {
                val type = inputData.getString(KEY_REMINDER_TYPE)
                    ?.let { name -> ReminderType.entries.firstOrNull { it.name == name } }
                    ?: return Result.failure()
                inputData.getString(KEY_REMINDER_ID)?.let { container.scheduler.markFired(it) }
                container.alertCenter.raiseReminder(type)
            }

            else -> return Result.failure()
        }
        return Result.success()
    }

    companion object {
        const val KEY_MODE = "mode"
        const val MODE_SNOOZE = "snooze"
        const val MODE_REMINDER = "reminder"

        const val KEY_ID = "alert_id"
        const val KEY_KIND = "alert_kind"
        const val KEY_TITLE = "alert_title"
        const val KEY_MESSAGE = "alert_message"
        const val KEY_REMINDER_ID = "reminder_id"
        const val KEY_REMINDER_TYPE = "reminder_type"
    }
}