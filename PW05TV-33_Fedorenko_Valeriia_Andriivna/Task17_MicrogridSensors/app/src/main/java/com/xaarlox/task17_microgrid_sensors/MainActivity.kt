package com.xaarlox.task17_microgrid_sensors

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xaarlox.task17_microgrid_sensors.ui.SensorPanelScreen
import com.xaarlox.task17_microgrid_sensors.ui.SensorPanelViewModel
import com.xaarlox.task17_microgrid_sensors.ui.theme.EcoGridTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EcoGridTheme {
                // AndroidViewModel gets Application from the default factory — it needs a Context for SensorManager.
                // The ViewModel survives rotation, so statistics and thresholds are not lost
                val viewModel: SensorPanelViewModel = viewModel()
                SensorPanelScreen(viewModel)
            }
        }
    }
}