package com.xaarlox.task18_microgrid_notifications.data.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.xaarlox.task18_microgrid_notifications.R
import com.xaarlox.task18_microgrid_notifications.domain.AlertCategory
import com.xaarlox.task18_microgrid_notifications.domain.MicrogridAlert
import com.xaarlox.task18_microgrid_notifications.domain.MicrogridSnapshot
import com.xaarlox.task18_microgrid_notifications.domain.fmt
import com.xaarlox.task18_microgrid_notifications.domain.toPayload

/**
 * Everything related to NotificationManager: channels, alert notifications with action buttons,
 * the group summary and the ongoing "live status" notification
 */
class MicrogridNotifier(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    /**
     * Channels are created once (repeated creation does not change the existing settings).
     * Since Android 8 importance, sound and vibration belong to the channel, not to a single notification
     */
    fun createChannels() {
        val system = context.getSystemService(NotificationManager::class.java)
        AlertCategory.entries.forEach { category ->
            val importance = when (category) {
                AlertCategory.CRITICAL -> NotificationManager.IMPORTANCE_HIGH // heads-up + sound
                AlertCategory.WARNING, AlertCategory.REMINDER -> NotificationManager.IMPORTANCE_DEFAULT
                AlertCategory.STATUS -> NotificationManager.IMPORTANCE_LOW // no sound, only in the shade
            }
            val channel =
                NotificationChannel(category.channelId, category.title, importance).apply {
                    description = category.description
                    when (category) {
                        AlertCategory.CRITICAL -> {
                            enableVibration(true)
                            vibrationPattern = longArrayOf(0, 400, 200, 400)
                            setSound(
                                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                    .build()
                            )
                        }

                        AlertCategory.STATUS -> setShowBadge(false)
                        else -> Unit
                    }
                }
            system.createNotificationChannel(channel)
        }
    }

    /** Since Android 13 posting notifications requires the runtime permission POST_NOTIFICATIONS */
    fun hasPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) ==
                PackageManager.PERMISSION_GRANTED

    fun areNotificationsEnabled(): Boolean = manager.areNotificationsEnabled()

    /** The user may turn a channel off in the system settings — the app shows it */
    fun isChannelBlocked(category: AlertCategory): Boolean =
        manager.getNotificationChannel(category.channelId)?.importance == NotificationManager.IMPORTANCE_NONE

    /** Alert notification with three actions: confirm, snooze, details */
    @SuppressLint("MissingPermission") // checked in hasPermission()
    fun showAlert(alert: MicrogridAlert, snoozeMinutes: Int) {
        if (!hasPermission()) return
        val payload = alert.toPayload()
        val title = if (alert.repeatCount > 0) "Повторно: ${alert.title}" else alert.title
        val isReminder = alert.category == AlertCategory.REMINDER

        val notification = NotificationCompat.Builder(context, alert.category.channelId)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setContentTitle(title)
            .setContentText(alert.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.message))
            .setSubText(alert.category.title)
            .setCategory(
                when (alert.category) {
                    AlertCategory.CRITICAL -> NotificationCompat.CATEGORY_ALARM
                    AlertCategory.REMINDER -> NotificationCompat.CATEGORY_REMINDER
                    else -> NotificationCompat.CATEGORY_STATUS
                }
            )
            .setPriority(
                if (alert.category == AlertCategory.CRITICAL) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setWhen(alert.createdAtMs)
            .setShowWhen(true)
            // A tap opens the details; the notification stays until it is confirmed or snoozed
            .setContentIntent(NotificationIntents.openApp(context, alert.id))
            .setAutoCancel(false)
            // Swiping the notification away — the app learns about it as well
            .setDeleteIntent(
                NotificationIntents.action(
                    context,
                    NotificationIntents.ACTION_DISMISS,
                    payload,
                    NotificationIntents.SLOT_DISMISS
                )
            )
            .setGroup(GROUP_KEY)
            // A repeated notify() with the same id (e.g. after the settings change) does not make a sound again
            .setOnlyAlertOnce(true)
            .addAction(
                0,
                if (isReminder) "Виконано" else "Підтвердити",
                NotificationIntents.action(
                    context,
                    NotificationIntents.ACTION_ACKNOWLEDGE,
                    payload,
                    NotificationIntents.SLOT_ACK
                )
            )
            .addAction(
                0,
                "Відкласти на $snoozeMinutes хв",
                NotificationIntents.action(
                    context,
                    NotificationIntents.ACTION_SNOOZE,
                    payload,
                    NotificationIntents.SLOT_SNOOZE
                )
            )
            .addAction(0, "Деталі", NotificationIntents.openApp(context, alert.id))
            .build()

        manager.notify(alert.id, notification)
    }

    fun cancel(id: Int) = manager.cancel(id)

    /**
     * Group summary: when there are several open alerts, Android collapses them into one group
     * with this summary. GROUP_ALERT_CHILDREN — the summary itself does not make a sound
     */
    @SuppressLint("MissingPermission")
    fun updateSummary(posted: List<MicrogridAlert>) {
        if (posted.size < 2 || !hasPermission()) {
            manager.cancel(SUMMARY_ID)
            return
        }
        val inbox = NotificationCompat.InboxStyle().setSummaryText("Мікромережа з ВДЕ")
        posted.take(6).forEach { inbox.addLine(it.title) }

        val summary = NotificationCompat.Builder(context, AlertCategory.WARNING.channelId)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setContentTitle("Активних подій: ${posted.size}")
            .setContentText(posted.joinToString { it.title })
            .setStyle(inbox)
            .setGroup(GROUP_KEY)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setContentIntent(NotificationIntents.openApp(context))
            .build()
        manager.notify(SUMMARY_ID, summary)
    }

    /**
     * Ongoing low-importance notification with live sensor data.
     * setOnlyAlertOnce(true) — frequent updates do not make a sound and do not pop up again
     */
    @SuppressLint("MissingPermission")
    fun showLiveStatus(s: MicrogridSnapshot) {
        if (!hasPermission()) return
        val pv = s.pvPowerKw?.let { "${fmt(it)} кВт" } ?: "—"
        val storage = s.storagePercent?.let { "$it %" } ?: "—"
        val vibration = s.vibration?.let { "${fmt(it, 2)} м/с²" } ?: "—"
        val temp = s.storageTempC?.let { "${fmt(it)} °C" } ?: "—"
        val lines = "Генерація СЕС: $pv (${s.lightLux?.let { fmt(it, 0) } ?: "—"} лк)\n" +
                "Вібрація ВЕУ: $vibration\n" +
                "СНЕ: $storage, $temp${if (s.storageCharging) ", заряджається" else ""}"

        val builder = NotificationCompat.Builder(context, AlertCategory.STATUS.channelId)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setContentTitle("Мікромережа онлайн · СЕС $pv")
            .setContentText("СНЕ $storage · вібрація ВЕУ $vibration")
            .setStyle(NotificationCompat.BigTextStyle().bigText(lines))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(NotificationIntents.openApp(context))
            .setDeleteIntent(NotificationIntents.liveDismissed(context))
        s.storagePercent?.let { builder.setProgress(100, it, false) }
        manager.notify(LIVE_ID, builder.build())
    }

    fun cancelLiveStatus() = manager.cancel(LIVE_ID)

    companion object {
        private const val GROUP_KEY = "com.xaarlox.task18.MICROGRID_ALERTS"
        private const val SUMMARY_ID = 1
        private const val LIVE_ID = 2

        /** Alert ids start after the service notification ids */
        const val FIRST_ALERT_ID = 100
    }
}