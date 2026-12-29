package com.example.ui.home

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.DocumentEntity
import com.example.data.local.ExportFormat
import com.example.data.model.SortMode
import com.example.ui.theme.LocalWordDocColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenDocument: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val extraColors = LocalWordDocColors.current

    var showTemplates by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showNewFolder by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var moveTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var pendingExportDoc by remember { mutableStateOf<Pair<String, ExportFormat>?>(null) }

    // Zero-permission SAF OpenDocument launcher for .docx / .txt / .md / .html
    val openLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importFromUri(uri, onOpenDocument)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val pair = pendingExportDoc
        if (uri != null && pair != null) {
            viewModel.exportDocument(pair.first, pair.second, uri)
        }
        pendingExportDoc = null
    }

    Scaffold(
        containerColor = extraColors.deskBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showTemplates = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .testTag("new_document_fab"),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "New document")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Clean Header
            Surface(
                color = extraColors.chromeSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars),
            ) {
                Column(modifier = Modifier.padding(bottom = 8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .padding(start = 16.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "W",
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "WordDoc",
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                openLauncher.launch(
                                    arrayOf(
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                        "text/plain",
                                        "text/markdown",
                                        "text/html",
                                        "*/*",
                                    )
                                )
                            },
                            modifier = Modifier.testTag("open_storage_button"),
                        ) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = "Open file")
                        }
                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(Icons.Outlined.Sort, contentDescription = "Sort")
                            }
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                SortMode.entries.forEach { mode ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = mode.label,
                                                fontWeight = if (state.sortMode == mode) FontWeight.SemiBold else FontWeight.Normal,
                                            )
                                        },
                                        onClick = { viewModel.setSort(mode); showSortMenu = false },
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { showSettings = true }, modifier = Modifier.testTag("settings_button")) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                        }
                    }

                    // Search Bar
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(44.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            BasicTextField(
                                value = state.searchQuery,
                                onValueChange = viewModel::setSearch,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("search_documents_input"),
                                decorationBox = { inner ->
                                    if (state.searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 14.sp,
                                        )
                                    }
                                    inner()
                                },
                            )
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setSearch("") }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Clear", modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Home Tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HomeTab.entries.forEach { tab ->
                            FilterChip(
                                selected = state.tab == tab,
                                onClick = { viewModel.setTab(tab) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("home_tab_${tab.name.lowercase()}"),
                            )
                        }
                        if (state.tab == HomeTab.FOLDERS) {
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { showNewFolder = true }) {
                                Icon(Icons.Outlined.CreateNewFolder, contentDescription = "New folder", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    // Folder chips row
                    if (state.tab == HomeTab.FOLDERS && state.folders.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = state.selectedFolderId == null,
                                onClick = { viewModel.selectFolder(null) },
                                label = { Text("All") },
                            )
                            state.folders.forEach { folder ->
                                FilterChip(
                                    selected = state.selectedFolderId == folder.id,
                                    onClick = { viewModel.selectFolder(folder.id) },
                                    leadingIcon = { Icon(Icons.Outlined.Folder, null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(folder.name) },
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.75.dp, color = extraColors.subtleDivider)

            // Document List
            if (state.documents.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.size(56.dp),
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = 12.dp,
                        bottom = 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    items(state.documents, key = { it.id }) { doc ->
                        DocumentCard(
                            entity = doc,
                            onClick = { onOpenDocument(doc.id) },
                            onTogglePin = { viewModel.togglePinned(doc) },
                            onRename = { renameTarget = doc },
                            onDuplicate = { viewModel.duplicateDocument(doc.id) },
                            onMove = { moveTarget = doc },
                            onExportDocx = {
                                pendingExportDoc = doc.id to ExportFormat.DOCX
                                exportLauncher.launch("${doc.title}.docx")
                            },
                            onExportPdf = {
                                pendingExportDoc = doc.id to ExportFormat.PDF
                                exportLauncher.launch("${doc.title}.pdf")
                            },
                            onShareDocx = {
                                viewModel.shareDocument(doc.id, ExportFormat.DOCX) { intent ->
                                    context.startActivity(Intent.createChooser(intent, null))
                                }
                            },
                            onDelete = { viewModel.deleteDocument(doc.id) },
                        )
                    }
                }
            }
        }
    }

    if (showTemplates) {
        TemplatesDialog(
            onSelect = { kind -> viewModel.createFromTemplate(kind, onOpenDocument) },
            onDismiss = { showTemplates = false },
        )
    }
    if (showSettings) {
        SettingsDialog(
            prefs = state.preferences,
            onThemeChange = viewModel::setThemeMode,
            onFontChange = viewModel::setDefaultFont,
            onPageSizeChange = viewModel::setDefaultPageSize,
            onViewModeChange = viewModel::setDefaultViewMode,
            onAutoSaveChange = viewModel::setAutoSave,
            onDismiss = { showSettings = false },
        )
    }
    if (showNewFolder) {
        RenameDialog(
            initialName = "",
            title = "New Folder",
            onConfirm = viewModel::createFolder,
            onDismiss = { showNewFolder = false },
        )
    }
    renameTarget?.let { target ->
        RenameDialog(
            initialName = target.title,
            title = "Rename",
            onConfirm = { newName -> viewModel.renameDocument(target.id, newName) },
            onDismiss = { renameTarget = null },
        )
    }
    moveTarget?.let { target ->
        MoveToFolderDialog(
            folders = state.folders,
            currentFolderId = target.folderId,
            onSelect = { fId -> viewModel.moveToFolder(target.id, fId) },
            onDismiss = { moveTarget = null },
        )
    }
}

@Composable
private fun DocumentCard(
    entity: DocumentEntity,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onMove: () -> Unit,
    onExportDocx: () -> Unit,
    onExportPdf: () -> Unit,
    onShareDocx: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val dateStr = remember(entity.updatedAt) {
        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(entity.updatedAt))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("doc_card_${entity.id}"),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Miniature clean Word document icon badge
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = entity.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (entity.previewText.isNotBlank()) {
                    Text(
                        text = entity.previewText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "$dateStr  •  ${entity.wordCount}w",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                )
            }

            IconButton(onClick = onTogglePin) {
                Icon(
                    imageVector = if (entity.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (entity.isPinned) "Unpin" else "Pin",
                    tint = if (entity.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(19.dp),
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "Options")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { Icon(Icons.Outlined.Edit, null) }, onClick = { menuExpanded = false; onRename() })
                    DropdownMenuItem(text = { Text("Duplicate") }, leadingIcon = { Icon(Icons.Outlined.FileCopy, null) }, onClick = { menuExpanded = false; onDuplicate() })
                    DropdownMenuItem(text = { Text("Move") }, leadingIcon = { Icon(Icons.Outlined.DriveFileMove, null) }, onClick = { menuExpanded = false; onMove() })
                    DropdownMenuItem(text = { Text("Export .docx") }, leadingIcon = { Icon(Icons.Outlined.Description, null) }, onClick = { menuExpanded = false; onExportDocx() })
                    DropdownMenuItem(text = { Text("Export .pdf") }, leadingIcon = { Icon(Icons.Outlined.Description, null) }, onClick = { menuExpanded = false; onExportPdf() })
                    DropdownMenuItem(text = { Text("Share") }, leadingIcon = { Icon(Icons.Outlined.Share, null) }, onClick = { menuExpanded = false; onShareDocx() })
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menuExpanded = false; onDelete() },
                    )
                }
            }
        }
    }
}
