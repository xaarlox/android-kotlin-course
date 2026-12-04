package com.xaarlox.task18_microgrid_notifications.data

import android.content.Context
import com.xaarlox.task18_microgrid_notifications.domain.AlertCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The user's notification settings inside the app */
data class NotificationSettings(
    /** Categories for which system notifications are posted (the others are only logged in the app) */
    val enabledCategories: Set<AlertCategory> = setOf(
        AlertCategory.CRITICAL, AlertCategory.WARNING, AlertCategory.REMINDER
    ),
    /** The ongoing notification with live sensor data */
    val liveStatus: Boolean = false,
    val snoozeMinutes: Int = 1
)

/**
 * Settings are stored in SharedPreferences (they survive restarts) and exposed as StateFlow,
 * so the screen, the receiver of notification buttons and the workers see the same values
 */
class NotificationPreferences(context: Context) {

    private val prefs = context.getSharedPreferences("notification_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<NotificationSettings> = _settings.asStateFlow()

    fun setCategoryEnabled(category: AlertCategory, enabled: Boolean) = save {
        it.copy(
            enabledCategories = if (enabled) it.enabledCategories + category else it.enabledCategories - category
        )
    }

    fun setLiveStatus(enabled: Boolean) = save { it.copy(liveStatus = enabled) }

    fun setSnoozeMinutes(minutes: Int) = save { it.copy(snoozeMinutes = minutes) }

    private fun save(transform: (NotificationSettings) -> NotificationSettings) {
        _settings.update(transform)
        val s = _settings.value
        prefs.edit()
            .putStringSet(KEY_CATEGORIES, s.enabledCategories.map { it.name }.toSet())
            .putBoolean(KEY_LIVE, s.liveStatus)
            .putInt(KEY_SNOOZE, s.snoozeMinutes)
            .apply()
    }

    private fun load(): NotificationSettings {
        val defaults = NotificationSettings()
        val names = prefs.getStringSet(KEY_CATEGORIES, null)
        return NotificationSettings(
            enabledCategories = names?.mapNotNull { name -> AlertCategory.entries.firstOrNull { it.name == name } }
                ?.toSet() ?: defaults.enabledCategories,
            liveStatus = prefs.getBoolean(KEY_LIVE, defaults.liveStatus),
            snoozeMinutes = prefs.getInt(KEY_SNOOZE, defaults.snoozeMinutes)
        )
    }

    private companion object {
        const val KEY_CATEGORIES = "enabled_categories"
        const val KEY_LIVE = "live_status"
        const val KEY_SNOOZE = "snooze_minutes"
    }
}