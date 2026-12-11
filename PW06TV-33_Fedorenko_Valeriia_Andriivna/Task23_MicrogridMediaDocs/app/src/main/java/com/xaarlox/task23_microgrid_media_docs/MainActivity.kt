package com.xaarlox.task23_microgrid_media_docs

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xaarlox.task23_microgrid_media_docs.ui.MediaApp
import com.xaarlox.task23_microgrid_media_docs.ui.MediaViewModel
import com.xaarlox.task23_microgrid_media_docs.ui.theme.EcoGridTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EcoGridTheme {
                val viewModel: MediaViewModel = viewModel()
                MediaApp(viewModel)
            }
        }
    }
}