package com.xaarlox.task18_microgrid_notifications

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.xaarlox.task18_microgrid_notifications.data.notification.NotificationIntents
import com.xaarlox.task18_microgrid_notifications.ui.NotificationsScreen
import com.xaarlox.task18_microgrid_notifications.ui.NotificationsViewModel
import com.xaarlox.task18_microgrid_notifications.ui.theme.EcoGridTheme

class MainActivity : ComponentActivity() {

    private val viewModel: NotificationsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleAlertIntent(intent)
        setContent {
            EcoGridTheme {
                NotificationsScreen(viewModel)
            }
        }
    }

    /** launchMode="singleTop": a tap on a notification while the app is open comes here */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAlertIntent(intent)
    }

    /** "Деталі" / a tap on the notification → open the dialog of that alert */
    private fun handleAlertIntent(intent: Intent?) {
        val id = intent?.getIntExtra(NotificationIntents.EXTRA_ALERT_ID, -1) ?: -1
        if (id >= 0) {
            viewModel.openAlert(id)
            // So that the dialog does not open again after a screen rotation
            intent?.removeExtra(NotificationIntents.EXTRA_ALERT_ID)
        }
    }
}