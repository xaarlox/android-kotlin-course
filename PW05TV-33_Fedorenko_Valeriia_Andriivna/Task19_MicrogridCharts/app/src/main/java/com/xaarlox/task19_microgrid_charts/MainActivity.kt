package com.xaarlox.task19_microgrid_charts

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xaarlox.task19_microgrid_charts.ui.ChartsScreen
import com.xaarlox.task19_microgrid_charts.ui.ChartsViewModel
import com.xaarlox.task19_microgrid_charts.ui.theme.EcoGridTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EcoGridTheme {
                // The ViewModel keeps the data, zoom and selection on screen rotation
                val viewModel: ChartsViewModel = viewModel()
                ChartsScreen(viewModel)
            }
        }
    }
}