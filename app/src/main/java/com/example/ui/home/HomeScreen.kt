package com.example.ui.home

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.ui.editor.PdfImportChoiceDialog
import com.example.ui.editor.PinLockDialog
import com.example.ui.i18n.LocalUiStrings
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
    val s = LocalUiStrings.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showTemplates by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showNewFolder by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var moveTarget by remember { mutableStateOf<DocumentEntity?>(null) }
    var pendingExportDoc by remember { mutableStateOf<Pair<String, ExportFormat>?>(null) }
    var pendingPdfChoice by remember { mutableStateOf<Pair<Uri, String>?>(null) }
    var pinGateDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var pinError by remember { mutableStateOf<String?>(null) }

    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            if (viewModel.isPdfUri(context, uri)) {
                pendingPdfChoice = uri to viewModel.resolveDisplayName(uri)
            } else {
                viewModel.importFromUri(uri, onOpenDocument)
            }
        }
    }

    val mergePdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.size >= 2) viewModel.mergePdfs(uris, onOpenDocument)
    }

    val backupExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) viewModel.exportFullBackup(context, uri)
    }

    val backupImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.restoreFullBackup(context, uri)
    }

    val pdfExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.PDF.mimeType)) { uri ->
        val pair = pendingExportDoc
        if (uri != null && pair != null) viewModel.exportDocument(pair.first, pair.second, uri)
        pendingExportDoc = null
    }
    val docxExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.DOCX.mimeType)) { uri ->
        val pair = pendingExportDoc
        if (uri != null && pair != null) viewModel.exportDocument(pair.first, pair.second, uri)
        pendingExportDoc = null
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        containerColor = extraColors.deskBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showTemplates = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars).testTag("new_document_fab"),
            ) { Icon(Icons.Outlined.Add, s.newDoc) }
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Surface(color = extraColors.chromeSurface, modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)) {
                Column(modifier = Modifier.padding(bottom = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(58.dp).padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) { Text("W", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                        Spacer(Modifier.width(10.dp))
                        Text("WordDoc", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                        IconButton(
                            onClick = { mergePdfLauncher.launch(arrayOf("application/pdf")) },
                            modifier = Modifier.testTag("merge_pdf_button"),
                        ) { Icon(Icons.Outlined.MergeType, s.mergePdf) }
                        IconButton(
                            onClick = {
                                openLauncher.launch(
                                    arrayOf(
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                        "application/pdf",
                                        "application/rtf",
                                        "text/rtf",
                                        "text/csv",
                                        "text/plain",
                                        "text/markdown",
                                        "text/html",
                                        "*/*",
                                    )
                                )
                            },
                            modifier = Modifier.testTag("open_storage_button"),
                        ) { Icon(Icons.Outlined.FolderOpen, s.openFile) }
                        Box {
                            IconButton(onClick = { showSortMenu = true }) { Icon(Icons.Outlined.Sort, s.sort) }
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                SortMode.entries.forEach { mode ->
                                    DropdownMenuItem(
                                        text = { Text(mode.label, fontWeight = if (state.sortMode == mode) FontWeight.SemiBold else FontWeight.Normal) },
                                        onClick = { viewModel.setSort(mode); showSortMenu = false },
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { showSettings = true }, modifier = Modifier.testTag("settings_button")) {
                            Icon(Icons.Outlined.Settings, s.settings)
                        }
                    }

                    if (state.isImporting) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = state.importLabel.ifBlank { "Importing…" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "${(state.importProgress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { state.importProgress.coerceIn(0.02f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(3.dp),
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(44.dp),
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(8.dp))
                            BasicTextField(
                                value = state.searchQuery,
                                onValueChange = viewModel::setSearch,
                                singleLine = true,
                                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.weight(1f).testTag("search_documents_input"),
                                decorationBox = { inner ->
                                    if (state.searchQuery.isEmpty()) Text(s.search, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                                    inner()
                                },
                            )
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setSearch("") }) { Icon(Icons.Outlined.Close, s.clear, modifier = Modifier.size(17.dp)) }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HomeTab.entries.forEach { tab ->
                            val lbl = when (tab) { HomeTab.RECENT -> s.recent; HomeTab.PINNED -> s.pinned; HomeTab.FOLDERS -> s.folders }
                            FilterChip(
                                selected = state.tab == tab,
                                onClick = { viewModel.setTab(tab) },
                                label = { Text(lbl) },
                                modifier = Modifier.testTag("home_tab_${tab.name.lowercase()}"),
                            )
                        }
                        if (state.tab == HomeTab.FOLDERS) {
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { showNewFolder = true }) {
                                Icon(Icons.Outlined.CreateNewFolder, s.newFolder, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    if (state.tab == HomeTab.FOLDERS && state.folders.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(selected = state.selectedFolderId == null, onClick = { viewModel.selectFolder(null) }, label = { Text(s.all) })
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

            if (state.documents.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Description, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f), modifier = Modifier.size(56.dp))
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    items(state.documents, key = { it.id }) { doc ->
                        DocumentCard(
                            entity = doc,
                            onClick = {
                                if (doc.isLocked) { pinError = null; pinGateDoc = doc }
                                else onOpenDocument(doc.id)
                            },
                            onTogglePin = { viewModel.togglePinned(doc) },
                            onRename = { renameTarget = doc },
                            onDuplicate = { viewModel.duplicateDocument(doc.id) },
                            onMove = { moveTarget = doc },
                            onExportDocx = { pendingExportDoc = doc.id to ExportFormat.DOCX; docxExportLauncher.launch(ExportFormat.DOCX.buildFileName(doc.title)) },
                            onExportPdf = { pendingExportDoc = doc.id to ExportFormat.PDF; pdfExportLauncher.launch(ExportFormat.PDF.buildFileName(doc.title)) },
                            onShareDocx = { viewModel.shareDocument(doc.id, ExportFormat.DOCX) { intent -> context.startActivity(Intent.createChooser(intent, null)) } },
                            onDelete = { viewModel.deleteDocument(doc.id) },
                        )
                    }
                }
            }
        }
    }

    if (showTemplates) TemplatesDialog(
        defaultPageSize = state.preferences.defaultPageSize,
        onSelect = { kind, setup -> viewModel.createFromTemplate(kind, setup, onOpenDocument) },
        onDismiss = { showTemplates = false },
    )
    if (showSettings) SettingsDialog(
        prefs = state.preferences,
        onThemeChange = viewModel::setThemeMode,
        onLanguageChange = viewModel::setLanguage,
        onFontChange = viewModel::setDefaultFont,
        onPageSizeChange = viewModel::setDefaultPageSize,
        onViewModeChange = viewModel::setDefaultViewMode,
        onAutoSaveChange = viewModel::setAutoSave,
        onBackup = { backupExportLauncher.launch("WordDoc_Backup.wdocbak") },
        onRestoreBackup = { backupImportLauncher.launch(arrayOf("*/*")) },
        onDismiss = { showSettings = false },
    )
    if (showNewFolder) RenameDialog("", s.newFolder, viewModel::createFolder) { showNewFolder = false }
    renameTarget?.let { target -> RenameDialog(target.title, s.rename, { viewModel.renameDocument(target.id, it) }) { renameTarget = null } }
    moveTarget?.let { target -> MoveToFolderDialog(state.folders, target.folderId, { viewModel.moveToFolder(target.id, it) }) { moveTarget = null } }
    pendingPdfChoice?.let { (uri, name) ->
        PdfImportChoiceDialog(
            fileName = name,
            onAnnotate = { viewModel.importPdfAnnotate(uri, name, onOpenDocument) },
            onExtractText = { viewModel.importPdfExtract(uri, name, onOpenDocument) },
            onDismiss = { pendingPdfChoice = null },
        )
    }
    pinGateDoc?.let { doc ->
        PinLockDialog(
            title = s.unlock,
            errorText = pinError,
            onSubmit = { pin ->
                viewModel.verifyPinAndOpen(doc.id, pin) { ok ->
                    if (ok) { pinGateDoc = null; onOpenDocument(doc.id) }
                    else pinError = "Wrong PIN"
                }
            },
            onDismiss = { pinGateDoc = null; pinError = null },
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
    val s = LocalUiStrings.current
    var menuExpanded by remember { mutableStateOf(false) }
    val dateStr = remember(entity.updatedAt) { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(entity.updatedAt)) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).testTag("doc_card_${entity.id}"),
    ) {
        Row(modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.width(42.dp).height(52.dp).clip(RoundedCornerShape(7.dp))
                    .background(if (entity.isPdfMode) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (entity.isPdfMode) Icons.Outlined.PictureAsPdf else Icons.Outlined.Description,
                    contentDescription = null,
                    tint = if (entity.isPdfMode) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(entity.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (entity.isLocked) Icon(Icons.Outlined.Lock, "Locked", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                }
                if (entity.previewText.isNotBlank()) {
                    Text(entity.previewText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("$dateStr  •  ${if (entity.isPdfMode) "PDF" else "${entity.wordCount}w"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f))
            }
            IconButton(onClick = onTogglePin) {
                Icon(
                    if (entity.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                    if (entity.isPinned) "Unpin" else "Pin",
                    tint = if (entity.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(19.dp),
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) { Icon(Icons.Outlined.MoreVert, "Options") }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(text = { Text(s.rename) }, leadingIcon = { Icon(Icons.Outlined.Edit, null) }, onClick = { menuExpanded = false; onRename() })
                    DropdownMenuItem(text = { Text(s.duplicate) }, leadingIcon = { Icon(Icons.Outlined.FileCopy, null) }, onClick = { menuExpanded = false; onDuplicate() })
                    DropdownMenuItem(text = { Text(s.move) }, leadingIcon = { Icon(Icons.Outlined.DriveFileMove, null) }, onClick = { menuExpanded = false; onMove() })
                    DropdownMenuItem(text = { Text("Export .docx") }, leadingIcon = { Icon(Icons.Outlined.Description, null) }, onClick = { menuExpanded = false; onExportDocx() })
                    DropdownMenuItem(text = { Text("Export .pdf") }, leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, null) }, onClick = { menuExpanded = false; onExportPdf() })
                    DropdownMenuItem(text = { Text(s.share) }, leadingIcon = { Icon(Icons.Outlined.Share, null) }, onClick = { menuExpanded = false; onShareDocx() })
                    DropdownMenuItem(text = { Text(s.delete, color = MaterialTheme.colorScheme.error) }, leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) }, onClick = { menuExpanded = false; onDelete() })
                }
            }
        }
    }
}
