package com.xaarlox.task22_microgrid_csv_json

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xaarlox.task22_microgrid_csv_json.ui.EnergyLogApp
import com.xaarlox.task22_microgrid_csv_json.ui.EnergyLogViewModel
import com.xaarlox.task22_microgrid_csv_json.ui.theme.EcoGridTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EcoGridTheme {
                val viewModel: EnergyLogViewModel = viewModel()
                EnergyLogApp(viewModel)
            }
        }
    }
}