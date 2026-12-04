package com.xaarlox.task18_microgrid_notifications.data.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.xaarlox.task18_microgrid_notifications.MicrogridApp

/**
 * Handles the notification buttons without opening the app.
 * The receiver only forwards the action to AlertCenter — the same object the screen observes,
 * so if the app is open, the alert card changes its status immediately
 */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as MicrogridApp).container
        val alertId = intent.getIntExtra(NotificationIntents.EXTRA_ALERT_ID, -1)
        when (intent.action) {
            NotificationIntents.ACTION_ACKNOWLEDGE -> container.alertCenter.acknowledge(alertId)
            NotificationIntents.ACTION_SNOOZE ->
                container.alertCenter.snooze(
                    alertId,
                    fallback = NotificationIntents.payloadFrom(intent)
                )

            NotificationIntents.ACTION_DISMISS -> container.alertCenter.markDismissed(alertId)
            // The user swiped the live status away (possible since Android 14) — turn it off in the settings too
            NotificationIntents.ACTION_LIVE_DISMISSED -> container.preferences.setLiveStatus(false)
        }
    }
}