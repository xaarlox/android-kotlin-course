package com.xaarlox.task26_microgrid_resource_monitor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xaarlox.task26_microgrid_resource_monitor.domain.ThemeMode
import com.xaarlox.task26_microgrid_resource_monitor.ui.MonitorScreen
import com.xaarlox.task26_microgrid_resource_monitor.ui.MonitorViewModel
import com.xaarlox.task26_microgrid_resource_monitor.ui.theme.EcoGridTheme
import com.xaarlox.task26_microgrid_resource_monitor.ui.theme.advancedScreenBackground

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MonitorViewModel = viewModel()
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            // The saved choice overrides the system setting; SYSTEM follows it dynamically
            val dark = when (prefs.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            EcoGridTheme(darkTheme = dark, dynamicColor = prefs.dynamicColor) {
                // Smooth background transition when the theme is switched
                val background by animateColorAsState(
                    advancedScreenBackground(dark),
                    tween(500),
                    label = "background"
                )
                MonitorScreen(viewModel, background)
            }
        }
    }
}