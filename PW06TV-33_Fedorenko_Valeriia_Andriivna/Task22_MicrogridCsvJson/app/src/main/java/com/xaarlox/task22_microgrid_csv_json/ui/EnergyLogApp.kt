package com.xaarlox.task22_microgrid_csv_json.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xaarlox.task22_microgrid_csv_json.data.ImportMode
import com.xaarlox.task22_microgrid_csv_json.domain.StorageFormat
import com.xaarlox.task22_microgrid_csv_json.ui.components.FilterActions
import com.xaarlox.task22_microgrid_csv_json.ui.screens.AnalyticsTab
import com.xaarlox.task22_microgrid_csv_json.ui.screens.FilesActions
import com.xaarlox.task22_microgrid_csv_json.ui.screens.FilesTab
import com.xaarlox.task22_microgrid_csv_json.ui.screens.FormActions
import com.xaarlox.task22_microgrid_csv_json.ui.screens.FormTab
import com.xaarlox.task22_microgrid_csv_json.ui.screens.LogTab
import com.xaarlox.task22_microgrid_csv_json.ui.theme.advancedScreenBackground
import kotlinx.coroutines.launch

enum class Tab(val title: String, val icon: ImageVector) {
    LOG("Журнал", Icons.AutoMirrored.Filled.List),
    FORM("Додати", Icons.Filled.AddCircle),
    ANALYTICS("Аналітика", Icons.Filled.BarChart),
    FILES("Файли", Icons.Filled.Folder)
}

/**
 * Root of the app: bottom navigation between the log, the form, analytics and file management.
 * File pickers use the Storage Access Framework (no storage permissions needed)
 */
@Composable
fun EnergyLogApp(viewModel: EnergyLogViewModel) {
    val view by viewModel.logView.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val files by viewModel.files.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.LOG) }
    var pendingImportMode by rememberSaveable { mutableStateOf(ImportMode.MERGE) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // One-off events from the ViewModel
    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is UiEvent.Message -> scope.launch {
                    val result = snackbar.showSnackbar(
                        message = event.text,
                        actionLabel = if (event.undoRecord != null) "Скасувати" else null,
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) event.undoRecord?.let(viewModel::undoDelete)
                }

                UiEvent.OpenForm -> tab = Tab.FORM
                UiEvent.OpenLog -> tab = Tab.LOG
            }
        }
    }
    LaunchedEffect(tab) { if (tab == Tab.FILES) viewModel.refreshFiles() }

    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { viewModel.importFrom(it, pendingImportMode) }
        }
    val exportCsv =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            uri?.let { viewModel.exportTo(it, StorageFormat.CSV) }
        }
    val exportJson =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            uri?.let { viewModel.exportTo(it, StorageFormat.JSON) }
        }

    val filterActions = FilterActions(
        onPreset = viewModel::setPreset,
        onCustomRange = viewModel::setCustomRange,
        onType = viewModel::toggleType,
        onStatus = viewModel::toggleStatus,
        onSearch = viewModel::setSearch,
        onSort = viewModel::setSort,
        onReset = viewModel::resetFilters
    )

    Scaffold(
        containerColor = advancedScreenBackground(),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.title) }
                    )
                }
            }
        }
    ) { inner ->
        val padding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = inner.calculateTopPadding() + 16.dp,
            bottom = inner.calculateBottomPadding() + 16.dp
        )
        when (tab) {
            Tab.LOG -> LogTab(
                view = view,
                query = query,
                dates = viewModel.dates,
                loading = loading,
                filterActions = filterActions,
                onEdit = viewModel::edit,
                onDelete = { viewModel.delete(it) },
                onSeedDemo = { viewModel.seedDemo() },
                contentPadding = padding
            )

            Tab.FORM -> FormTab(
                state = form,
                format = files.format,
                actions = FormActions(
                    onChange = viewModel::updateForm,
                    onNow = viewModel::setNow,
                    onFillEnergy = viewModel::fillEnergy,
                    onSubmit = viewModel::submitForm,
                    onCancelEdit = viewModel::cancelEdit
                ),
                contentPadding = padding
            )

            Tab.ANALYTICS -> AnalyticsTab(view, query, viewModel.dates, filterActions, padding)
            Tab.FILES -> FilesTab(
                state = files,
                recordCount = view.total,
                dates = viewModel.dates,
                actions = FilesActions(
                    onFormat = viewModel::switchFormat,
                    onImport = { mode ->
                        pendingImportMode = mode
                        importLauncher.launch(
                            arrayOf(
                                "text/*",
                                "application/json",
                                "application/octet-stream"
                            )
                        )
                    },
                    onExport = { target ->
                        val fileName = viewModel.suggestedFileName(target)
                        when (target) {
                            StorageFormat.CSV -> exportCsv.launch(fileName)
                            StorageFormat.JSON -> exportJson.launch(fileName)
                        }
                    },
                    onSeedDemo = { viewModel.seedDemo() },
                    onClear = { viewModel.clear() }
                ),
                contentPadding = padding
            )
        }
    }
}