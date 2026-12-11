package com.xaarlox.task26_microgrid_resource_monitor.data

import android.content.Context
import android.content.SharedPreferences
import com.xaarlox.task26_microgrid_resource_monitor.domain.SamplingInterval
import com.xaarlox.task26_microgrid_resource_monitor.domain.ThemeMode
import com.xaarlox.task26_microgrid_resource_monitor.domain.UiPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * User preferences (theme, dynamic colors, sampling interval, animations) stored in SharedPreferences,
 * so the chosen theme is applied already on the next cold start
 */
class PreferencesRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("ui_preferences", Context.MODE_PRIVATE)
    private val _preferences = MutableStateFlow(read())
    val preferences: StateFlow<UiPreferences> = _preferences.asStateFlow()

    fun update(transform: (UiPreferences) -> UiPreferences) {
        val updated = transform(_preferences.value)
        prefs.edit()
            .putString(KEY_THEME, updated.theme.name)
            .putBoolean(KEY_DYNAMIC, updated.dynamicColor)
            .putString(KEY_INTERVAL, updated.interval.name)
            .putBoolean(KEY_ANIMATIONS, updated.animations)
            .apply() // asynchronous disk write, does not block the UI thread
        _preferences.value = updated
    }

    private fun read() = UiPreferences(
        theme = enumOrDefault(prefs.getString(KEY_THEME, null), ThemeMode.SYSTEM),
        dynamicColor = prefs.getBoolean(KEY_DYNAMIC, false),
        interval = enumOrDefault(prefs.getString(KEY_INTERVAL, null), SamplingInterval.NORMAL),
        animations = prefs.getBoolean(KEY_ANIMATIONS, true)
    )

    private inline fun <reified E : Enum<E>> enumOrDefault(name: String?, default: E): E =
        name?.let { runCatching { enumValueOf<E>(it) }.getOrNull() } ?: default

    companion object {
        private const val KEY_THEME = "theme"
        private const val KEY_DYNAMIC = "dynamic_color"
        private const val KEY_INTERVAL = "interval"
        private const val KEY_ANIMATIONS = "animations"
    }
}