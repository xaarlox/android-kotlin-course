package com.xaarlox.task24_microgrid_pdf_report

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xaarlox.task24_microgrid_pdf_report.ui.ReportApp
import com.xaarlox.task24_microgrid_pdf_report.ui.ReportViewModel
import com.xaarlox.task24_microgrid_pdf_report.ui.theme.EcoGridTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EcoGridTheme {
                val viewModel: ReportViewModel = viewModel()
                ReportApp(viewModel)
            }
        }
    }
}