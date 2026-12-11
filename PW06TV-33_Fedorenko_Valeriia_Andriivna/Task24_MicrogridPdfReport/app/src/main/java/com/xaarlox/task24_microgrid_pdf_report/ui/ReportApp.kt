package com.xaarlox.task24_microgrid_pdf_report.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xaarlox.task24_microgrid_pdf_report.data.ReportFile
import com.xaarlox.task24_microgrid_pdf_report.ui.screens.ParametersActions
import com.xaarlox.task24_microgrid_pdf_report.ui.screens.ParametersScreen
import com.xaarlox.task24_microgrid_pdf_report.ui.screens.PdfPreviewScreen
import com.xaarlox.task24_microgrid_pdf_report.ui.screens.ReportsScreen
import com.xaarlox.task24_microgrid_pdf_report.ui.theme.advancedScreenBackground
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportApp(viewModel: ReportViewModel) {
    val context = LocalContext.current
    val form by viewModel.form.collectAsStateWithLifecycle()
    val generation by viewModel.generation.collectAsStateWithLifecycle()
    val reports by viewModel.reports.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(0) }
    var previewPath by rememberSaveable { mutableStateOf<String?>(null) }
    var deletePath by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(enabled = previewPath != null) { previewPath = null }

    fun share(file: File) {
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/pdf")
            .putExtra(Intent.EXTRA_STREAM, viewModel.uriFor(file))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            context.startActivity(Intent.createChooser(send, "Надіслати звіт"))
        } catch (e: ActivityNotFoundException) {
            // No app can receive the file — nothing to do
        }
    }

    Scaffold(
        containerColor = advancedScreenBackground(),
        topBar = {
            previewPath?.let { path ->
                TopAppBar(
                    title = {
                        Text(
                            File(path).name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            previewPath = null
                        }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") }
                    },
                    actions = {
                        IconButton(onClick = { share(File(path)) }) {
                            Icon(
                                Icons.Filled.Share,
                                "Поділитися"
                            )
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (previewPath == null) {
                NavigationBar {
                    NavigationBarItem(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        icon = { Icon(Icons.Filled.Tune, null) },
                        label = { Text("Параметри") })
                    NavigationBarItem(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        icon = { Icon(Icons.Filled.Folder, null) },
                        label = { Text("Звіти (${reports.size})") })
                }
            }
        }
    ) { inner ->
        val padding = PaddingValues(
            16.dp,
            inner.calculateTopPadding() + 12.dp,
            16.dp,
            inner.calculateBottomPadding() + 16.dp
        )
        val path = previewPath
        when {
            path != null -> PdfPreviewScreen(File(path), padding)
            tab == 0 -> ParametersScreen(
                state = form,
                busy = generation is Generation.Running,
                actions = ParametersActions(
                    onUpdate = viewModel::update,
                    onObject = viewModel::setObject,
                    onDays = viewModel::setDays,
                    onSection = viewModel::toggleSection,
                    onDraft = viewModel::updateDraft,
                    onAddReading = viewModel::addReading,
                    onRemoveReading = { viewModel.removeReading(it) },
                    onGenerate = viewModel::generate
                ),
                contentPadding = padding
            )

            else -> ReportsScreen(
                reports = reports,
                onOpen = { previewPath = it.file.path },
                onShare = { share(it.file) },
                onDelete = { deletePath = it.file.path },
                contentPadding = padding
            )
        }
    }

    when (val g = generation) {
        is Generation.Running -> AlertDialog(
            onDismissRequest = {},
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            ),
            title = { Text("Формування звіту") },
            text = {
                Column {
                    Text(g.stage)
                    LinearProgressIndicator(
                        progress = { g.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    )
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = viewModel::cancel) { Text("Скасувати") } }
        )

        is Generation.Done -> AlertDialog(
            onDismissRequest = viewModel::dismissResult,
            title = { Text("Звіт готовий") },
            text = { Text("${g.report.name}\n${g.report.pages ?: "?"} стор., ${g.report.sizeBytes / 1024} КБ") },
            confirmButton = {
                TextButton(onClick = {
                    previewPath = g.report.file.path; viewModel.dismissResult()
                }) { Text("Переглянути") }
            },
            dismissButton = {
                TextButton(onClick = { share(g.report.file); viewModel.dismissResult() }) {
                    Text(
                        "Поділитися"
                    )
                }
            }
        )

        is Generation.Failed -> AlertDialog(
            onDismissRequest = viewModel::dismissResult,
            title = { Text("Не вдалося сформувати звіт") },
            text = { Text(g.message) },
            confirmButton = { TextButton(onClick = viewModel::dismissResult) { Text("OK") } }
        )

        Generation.Idle -> Unit
    }

    reports.firstOrNull { it.file.path == deletePath }?.let { report: ReportFile ->
        AlertDialog(
            onDismissRequest = { deletePath = null },
            title = { Text("Видалити звіт?") },
            text = { Text(report.name) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(report); deletePath = null
                }) { Text("Видалити") }
            },
            dismissButton = { TextButton(onClick = { deletePath = null }) { Text("Скасувати") } }
        )
    }
}