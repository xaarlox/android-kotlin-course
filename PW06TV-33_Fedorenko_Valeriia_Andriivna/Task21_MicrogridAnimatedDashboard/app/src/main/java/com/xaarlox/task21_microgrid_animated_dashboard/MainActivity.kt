package com.xaarlox.task21_microgrid_animated_dashboard

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xaarlox.task21_microgrid_animated_dashboard.ui.DashboardScreen
import com.xaarlox.task21_microgrid_animated_dashboard.ui.DashboardViewModel
import com.xaarlox.task21_microgrid_animated_dashboard.ui.theme.EcoGridTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EcoGridTheme {
                // The ViewModel survives rotation: the simulated clock, SoC and chart history are kept
                val viewModel: DashboardViewModel = viewModel()
                DashboardScreen(viewModel)
            }
        }
    }
}