package com.xaarlox.task18_microgrid_notifications.data.notification

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.xaarlox.task18_microgrid_notifications.MainActivity
import com.xaarlox.task18_microgrid_notifications.domain.AlertKind
import com.xaarlox.task18_microgrid_notifications.domain.AlertPayload

/**
 * Intents behind the notification buttons.
 *
 * Buttons "Підтвердити" / "Відкласти" and swiping the notification away go to [NotificationActionReceiver] —
 * the action is executed without opening the app. "Деталі" and a tap on the notification open MainActivity.
 * Every PendingIntent is FLAG_IMMUTABLE (required since Android 12) and has a unique requestCode,
 * otherwise the system would reuse one PendingIntent for different alerts
 */
object NotificationIntents {
    const val ACTION_ACKNOWLEDGE = "com.xaarlox.task18.ACTION_ACKNOWLEDGE"
    const val ACTION_SNOOZE = "com.xaarlox.task18.ACTION_SNOOZE"
    const val ACTION_DISMISS = "com.xaarlox.task18.ACTION_DISMISS"
    const val ACTION_LIVE_DISMISSED = "com.xaarlox.task18.ACTION_LIVE_DISMISSED"

    const val EXTRA_ALERT_ID = "alert_id"
    private const val EXTRA_KIND = "alert_kind"
    private const val EXTRA_TITLE = "alert_title"
    private const val EXTRA_MESSAGE = "alert_message"

    private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    /** Action for the receiver. The payload is attached so the alert can be restored even after the process was killed */
    fun action(context: Context, action: String, payload: AlertPayload, slot: Int): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java)
            .setAction(action)
            .putExtra(EXTRA_ALERT_ID, payload.id)
            .putExtra(EXTRA_KIND, payload.kind.name)
            .putExtra(EXTRA_TITLE, payload.title)
            .putExtra(EXTRA_MESSAGE, payload.message)
        return PendingIntent.getBroadcast(context, payload.id * 10 + slot, intent, FLAGS)
    }

    /** Opens the app; with an alert id the details dialog of that alert is shown */
    fun openApp(context: Context, alertId: Int? = null): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (alertId != null) intent.putExtra(EXTRA_ALERT_ID, alertId)
        return PendingIntent.getActivity(context, alertId ?: 0, intent, FLAGS)
    }

    fun liveDismissed(context: Context): PendingIntent {
        val intent =
            Intent(context, NotificationActionReceiver::class.java).setAction(ACTION_LIVE_DISMISSED)
        return PendingIntent.getBroadcast(context, 1, intent, FLAGS)
    }

    fun payloadFrom(intent: Intent): AlertPayload? {
        val id = intent.getIntExtra(EXTRA_ALERT_ID, -1)
        val kind = intent.getStringExtra(EXTRA_KIND)
            ?.let { name -> AlertKind.entries.firstOrNull { it.name == name } }
        if (id < 0 || kind == null) return null
        return AlertPayload(
            id = id,
            kind = kind,
            title = intent.getStringExtra(EXTRA_TITLE) ?: kind.title,
            message = intent.getStringExtra(EXTRA_MESSAGE) ?: ""
        )
    }

    /** Request-code slots of one alert */
    const val SLOT_ACK = 1
    const val SLOT_SNOOZE = 2
    const val SLOT_DISMISS = 3
}