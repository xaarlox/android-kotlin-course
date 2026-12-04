package com.xaarlox.task18_microgrid_notifications

import android.app.Application
import android.content.Context
import com.xaarlox.task18_microgrid_notifications.data.AlertCenter
import com.xaarlox.task18_microgrid_notifications.data.MicrogridMonitor
import com.xaarlox.task18_microgrid_notifications.data.NotificationPreferences
import com.xaarlox.task18_microgrid_notifications.data.notification.MicrogridNotifier
import com.xaarlox.task18_microgrid_notifications.data.work.WorkScheduler

/**
 * Manual DI: one set of objects for the whole process.
 * Activity, BroadcastReceiver and Worker get the same AlertCenter through the Application
 */
class AppContainer(context: Context) {
    val preferences = NotificationPreferences(context)
    val notifier = MicrogridNotifier(context)
    val scheduler = WorkScheduler(context)
    val alertCenter = AlertCenter(notifier, preferences, scheduler)
    val monitor = MicrogridMonitor(context)
}

class MicrogridApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Channels must exist before the first notification (also before a worker runs after a reboot)
        container.notifier.createChannels()
    }
}