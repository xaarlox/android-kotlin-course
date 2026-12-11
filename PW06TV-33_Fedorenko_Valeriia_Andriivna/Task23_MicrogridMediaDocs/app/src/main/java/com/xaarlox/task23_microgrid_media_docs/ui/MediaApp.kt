package com.xaarlox.task23_microgrid_media_docs.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xaarlox.task23_microgrid_media_docs.domain.MediaItem
import com.xaarlox.task23_microgrid_media_docs.domain.MediaKind
import com.xaarlox.task23_microgrid_media_docs.domain.MicrogridObjects
import com.xaarlox.task23_microgrid_media_docs.ui.components.RenameDialog
import com.xaarlox.task23_microgrid_media_docs.ui.screens.MediaActions
import com.xaarlox.task23_microgrid_media_docs.ui.screens.ObjectMediaScreen
import com.xaarlox.task23_microgrid_media_docs.ui.screens.ObjectsScreen
import com.xaarlox.task23_microgrid_media_docs.ui.screens.ViewerScreen
import com.xaarlox.task23_microgrid_media_docs.ui.theme.advancedScreenBackground

/**
 * Three-level navigation kept in rememberSaveable (survives rotation):
 * objects → media of an object → viewer. The system Back button goes one level up
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaApp(viewModel: MediaViewModel) {
    val context = LocalContext.current
    val allItems by viewModel.items.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val cacheStats by viewModel.cacheStats.collectAsStateWithLifecycle()

    var objectId by rememberSaveable { mutableStateOf<String?>(null) }
    var viewerId by rememberSaveable { mutableStateOf<String?>(null) }
    var renameId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var addMenu by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }

    val currentObject = MicrogridObjects.firstOrNull { it.id == objectId }
    val viewerItem = allItems.firstOrNull { it.id == viewerId }
    val objectItems = allItems.filter { it.objectId == objectId }

    LaunchedEffect(viewModel) {
        viewModel.refreshCacheStats()
        viewModel.messageFlow.collect {
            snackbar.showSnackbar(
                it,
                duration = SnackbarDuration.Long
            )
        }
    }

    BackHandler(enabled = objectId != null) {
        if (viewerId != null) viewerId = null else objectId = null
    }

    // --- Activity result launchers (no storage permissions are needed for any of them) ---
    val photoPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
            objectId?.let { viewModel.importUris(it, uris) }
        }
    val documentPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            objectId?.let { viewModel.importUris(it, uris) }
        }
    val camera =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            objectId?.let { viewModel.onCameraResult(it, success) }
        }

    fun share(item: MediaItem) {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(viewModel.shareUri(item), item.kind.mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            context.startActivity(Intent.createChooser(intent, "Відкрити за допомогою"))
        } catch (e: ActivityNotFoundException) {
            // handled by the chooser; kept for devices without any viewer
        }
    }

    Scaffold(
        containerColor = advancedScreenBackground(),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            if (currentObject != null) {
                TopAppBar(
                    title = {
                        Text(
                            viewerItem?.displayName ?: currentObject.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            if (viewerId != null) viewerId = null else objectId = null
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                        }
                    },
                    actions = {
                        if (viewerItem != null) {
                            IconButton(onClick = { renameId = viewerItem.id }) {
                                Icon(
                                    Icons.Filled.DriveFileRenameOutline,
                                    contentDescription = "Перейменувати"
                                )
                            }
                            IconButton(onClick = { share(viewerItem) }) {
                                Icon(
                                    Icons.Filled.Share,
                                    contentDescription = "Відкрити в іншому застосунку"
                                )
                            }
                            IconButton(onClick = {
                                deleteId = viewerItem.id
                            }) { Icon(Icons.Filled.Delete, contentDescription = "Видалити") }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        },
        floatingActionButton = {
            if (currentObject != null && viewerItem == null) {
                Box {
                    ExtendedFloatingActionButton(
                        onClick = { addMenu = true },
                        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                        text = { Text("Додати") }
                    )
                    DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Зробити фото") },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.CameraAlt,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                addMenu = false; camera.launch(viewModel.createCameraUri())
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Фото з галереї") },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.PhotoLibrary,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                addMenu = false
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Документи PDF / DOCX") },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.Description,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                addMenu = false
                                documentPicker.launch(
                                    arrayOf(
                                        MediaKind.PDF.mimeType,
                                        MediaKind.DOCX.mimeType,
                                        "image/*"
                                    )
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { inner ->
        val padding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = inner.calculateTopPadding() + 8.dp,
            bottom = inner.calculateBottomPadding() + 88.dp
        )
        when {
            currentObject == null -> ObjectsScreen(
                items = allItems,
                cache = viewModel.thumbnails,
                cacheStats = cacheStats,
                onOpen = { objectId = it.id; viewModel.refreshCacheStats() },
                onClearCache = { viewModel.clearCache() },
                contentPadding = padding
            )

            viewerItem != null -> ViewerScreen(
                item = viewerItem,
                file = viewModel.repository.fileOf(viewerItem),
                contentPadding = PaddingValues(
                    top = inner.calculateTopPadding(),
                    bottom = inner.calculateBottomPadding()
                )
            )

            else -> ObjectMediaScreen(
                items = query.apply(objectItems),
                totalForObject = objectItems.size,
                query = query,
                progress = progress,
                cache = viewModel.thumbnails,
                actions = MediaActions(
                    onKind = viewModel::toggleKind,
                    onSearch = viewModel::setSearch,
                    onSort = viewModel::toggleSort,
                    onOpen = { viewerId = it.id },
                    onRename = { renameId = it.id },
                    onShare = ::share,
                    onDelete = { deleteId = it.id }
                ),
                contentPadding = padding
            )
        }
    }

    allItems.firstOrNull { it.id == renameId }?.let { item ->
        RenameDialog(
            item = item,
            otherNames = allItems.filter { it.objectId == item.objectId && it.id != item.id }
                .map { it.displayName },
            onRename = { viewModel.rename(item, it) },
            onDismiss = { renameId = null }
        )
    }

    allItems.firstOrNull { it.id == deleteId }?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text("Видалити файл?") },
            text = { Text("«${item.displayName}» буде видалено з пам'яті пристрою.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteId = null
                    if (viewerId == item.id) viewerId = null
                    viewModel.delete(item)
                }) { Text("Видалити") }
            },
            dismissButton = { TextButton(onClick = { deleteId = null }) { Text("Скасувати") } }
        )
    }
}