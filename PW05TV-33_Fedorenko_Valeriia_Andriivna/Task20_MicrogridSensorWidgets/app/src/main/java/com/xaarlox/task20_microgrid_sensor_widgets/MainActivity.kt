package com.xaarlox.task20_microgrid_sensor_widgets

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xaarlox.task20_microgrid_sensor_widgets.ui.SensorWidgetsScreen
import com.xaarlox.task20_microgrid_sensor_widgets.ui.SensorWidgetsViewModel
import com.xaarlox.task20_microgrid_sensor_widgets.ui.theme.EcoGridTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EcoGridTheme {
                // The ViewModel keeps the component settings and the sensor history on rotation
                val viewModel: SensorWidgetsViewModel = viewModel()
                SensorWidgetsScreen(viewModel)
            }
        }
    }
}