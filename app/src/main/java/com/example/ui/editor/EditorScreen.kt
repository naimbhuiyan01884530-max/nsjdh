package com.example.ui.editor

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ExportFormat
import com.example.data.model.AppThemeMode
import com.example.data.model.DocBlock
import com.example.data.model.EditorViewMode
import com.example.data.model.ListType
import com.example.ui.theme.LocalWordDocColors

@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    themeMode: AppThemeMode,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val revisions by viewModel.revisions.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val extraColors = LocalWordDocColors.current
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showTablePicker by remember { mutableStateOf(false) }
    var showDrawing by remember { mutableStateOf(false) }
    var showLink by remember { mutableStateOf(false) }
    var showSymbols by remember { mutableStateOf(false) }
    var showHeaderFooter by remember { mutableStateOf(false) }
    var showStats by remember { mutableStateOf(false) }
    var showComments by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showOutline by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var pendingExportFormat by remember { mutableStateOf<ExportFormat?>(null) }

    // Zero-permission Photo Picker for inserting images
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.insertImageFromUri(uri)
    }

    // Storage Access Framework CreateDocument launcher for exporting DOCX/PDF/HTML/MD/TXT
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val fmt = pendingExportFormat
        if (uri != null && fmt != null) {
            viewModel.exportToUri(fmt, uri)
        }
        pendingExportFormat = null
    }

    fun launchExport(format: ExportFormat) {
        pendingExportFormat = format
        val base = state.document.title.ifBlank { "Document" }
        exportLauncher.launch("$base.${format.extension}")
    }

    BackHandler {
        if (state.ribbonExpanded) {
            viewModel.setRibbonExpanded(false)
        } else if (state.findBarVisible) {
            viewModel.setFindBarVisible(false)
        } else {
            viewModel.saveNow()
            onBack()
        }
    }

    LaunchedEffect(state.scrollToBlockEvent) {
        val event = state.scrollToBlockEvent
        if (event != null) {
            listState.animateScrollToItem(event.second.coerceAtLeast(0))
            viewModel.consumeScrollEvent()
        }
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val pagePaper = state.document.pageSetup.pageColorArgb?.let { Color(it) } ?: extraColors.pagePaper
    val paperIsDark = pagePaper.luminance() < 0.35f
    val inkColor = if (paperIsDark) Color(0xFFE3E7EE) else Color(0xFF1F242D)
    val mutedInk = if (paperIsDark) Color(0xFF9AA4B4) else Color(0xFF5A6472)

    val setup = state.document.pageSetup
    val pageMarginDp = when (state.viewMode) {
        EditorViewMode.PRINT -> (setup.margins.pt * 0.38f).coerceIn(14f, 34f).dp
        EditorViewMode.MOBILE -> 16.dp
        EditorViewMode.READING -> 20.dp
    }

    // Precompute numbered list indices efficiently
    val listNumbers = remember(state.document.blocks) {
        val arr = IntArray(state.document.blocks.size)
        var counter = 0
        state.document.blocks.forEachIndexed { idx, block ->
            if (block is DocBlock.Paragraph && block.listType == ListType.NUMBERED) {
                counter++
                arr[idx] = counter
            } else {
                counter = 0
            }
        }
        arr
    }

    val activeMatch = state.findMatches.getOrNull(state.activeMatchIndex)

    Box(modifier = Modifier.fillMaxSize().background(extraColors.deskBackground)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Editor Chrome
            Surface(
                color = extraColors.chromeSurface,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                viewModel.saveNow()
                                onBack()
                            },
                            modifier = Modifier.testTag("editor_back_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            BasicTextField(
                                value = state.document.title,
                                onValueChange = viewModel::renameTitle,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_title_input"),
                            )
                            Text(
                                text = "${state.stats.words}w  •  p.${state.stats.estimatedPages}  •  ${if (state.isSaving) "…" else state.lastSavedLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        IconButton(onClick = viewModel::undo, enabled = state.canUndo) {
                            Icon(
                                Icons.AutoMirrored.Outlined.Undo,
                                contentDescription = "Undo",
                                tint = if (state.canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                            )
                        }
                        IconButton(onClick = viewModel::redo, enabled = state.canRedo) {
                            Icon(
                                Icons.AutoMirrored.Outlined.Redo,
                                contentDescription = "Redo",
                                tint = if (state.canRedo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                            )
                        }
                        IconButton(onClick = { showExport = true }, modifier = Modifier.testTag("editor_export_button")) {
                            Icon(Icons.Outlined.Share, contentDescription = "Export and share")
                        }
                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "More")
                            }
                            DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Save") },
                                    leadingIcon = { Icon(Icons.Outlined.Save, null) },
                                    onClick = { showOverflowMenu = false; viewModel.saveNow() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Find & Replace") },
                                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                                    onClick = { showOverflowMenu = false; viewModel.setFindBarVisible(true) },
                                )
                                DropdownMenuItem(
                                    text = { Text(if (state.isSpeaking) "Stop Audio" else "Read Aloud") },
                                    leadingIcon = { Icon(if (state.isSpeaking) Icons.Outlined.Stop else Icons.Outlined.VolumeUp, null) },
                                    onClick = { showOverflowMenu = false; viewModel.toggleReadAloud() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Word Count") },
                                    onClick = { showOverflowMenu = false; viewModel.runProofingCheck(); showStats = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("Outline") },
                                    onClick = { showOverflowMenu = false; showOutline = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("History") },
                                    onClick = { showOverflowMenu = false; showHistory = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("Print") },
                                    onClick = { showOverflowMenu = false; viewModel.printCurrentDocument(context) },
                                )
                            }
                        }
                    }

                    // Optional Horizontal Ruler (authentic Word feel)
                    AnimatedVisibility(visible = setup.showRuler) {
                        HorizontalRuler(modifier = Modifier.fillMaxWidth().height(18.dp))
                    }

                    // Find & Replace Bar
                    AnimatedVisibility(visible = state.findBarVisible) {
                        FindReplaceBar(
                            findQuery = state.findQuery,
                            replaceQuery = state.replaceQuery,
                            matchLabel = if (state.findMatches.isEmpty()) "0" else "${state.activeMatchIndex + 1}/${state.findMatches.size}",
                            onFindChange = viewModel::setFindQuery,
                            onReplaceChange = viewModel::setReplaceQuery,
                            onPrev = viewModel::prevFindMatch,
                            onNext = viewModel::nextFindMatch,
                            onReplaceOne = viewModel::replaceActiveMatch,
                            onReplaceAll = viewModel::replaceAllMatches,
                            onClose = { viewModel.setFindBarVisible(false) },
                        )
                    }

                    // Active Read Aloud bar
                    AnimatedVisibility(visible = state.isSpeaking) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.VolumeUp, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Reading", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.weight(1f))
                            listOf(0.8f, 1.0f, 1.3f).forEach { sp ->
                                TextButton(onClick = { viewModel.setTtsSpeed(sp) }) {
                                    Text("${sp}x", fontWeight = if (kotlin.math.abs(state.ttsSpeed - sp) < 0.05f) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                            IconButton(onClick = viewModel::stopReadAloud) {
                                Icon(Icons.Outlined.Stop, contentDescription = "Stop reading")
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.75.dp, color = extraColors.subtleDivider)
                }
            }

            // Document Canvas (Virtualized LazyColumn for zero lag on huge documents!)
            if (state.isLoading) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.5.dp)
                }
            } else {
                val outerPadding = if (state.viewMode == EditorViewMode.PRINT) 12.dp else 0.dp
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = outerPadding),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Surface(
                        color = pagePaper,
                        shape = RoundedCornerShape(if (state.viewMode == EditorViewMode.PRINT) 6.dp else 0.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                            .padding(vertical = if (state.viewMode == EditorViewMode.PRINT) 10.dp else 0.dp)
                            .let {
                                if (state.viewMode == EditorViewMode.PRINT) it.shadow(2.dp, RoundedCornerShape(6.dp))
                                else it
                            },
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            // Subtle Watermark Canvas
                            if (setup.watermarkText.isNotBlank()) {
                                val wmColor = inkColor.copy(alpha = 0.055f)
                                val text = setup.watermarkText.uppercase()
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    rotate(-32f, pivot = Offset(size.width / 2f, size.height / 2f)) {
                                        // Pure decorative diagonal band guide
                                        drawLine(
                                            color = wmColor,
                                            start = Offset(0f, size.height / 2f),
                                            end = Offset(size.width, size.height / 2f),
                                            strokeWidth = 1f,
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = text,
                                        fontSize = 38.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = wmColor,
                                        letterSpacing = 6.sp,
                                    )
                                }
                            }

                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(
                                    start = pageMarginDp,
                                    end = pageMarginDp,
                                    top = 18.dp,
                                    bottom = 96.dp,
                                ),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                // Header strip
                                if (setup.headerText.isNotBlank() && state.viewMode == EditorViewMode.PRINT) {
                                    item(key = "__header__") {
                                        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                                            Text(
                                                text = setup.headerText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = mutedInk.copy(alpha = 0.75f),
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            HorizontalDivider(thickness = 0.5.dp, color = mutedInk.copy(alpha = 0.25f))
                                        }
                                    }
                                }

                                itemsIndexed(
                                    items = state.document.blocks,
                                    key = { _, block -> block.id },
                                    contentType = { _, block -> block::class.simpleName },
                                ) { idx, block ->
                                    when (block) {
                                        is DocBlock.Paragraph -> ParagraphBlockItem(
                                            block = block,
                                            numberIndex = listNumbers[idx],
                                            inkColor = inkColor,
                                            mutedInkColor = mutedInk,
                                            zoomScale = state.zoomPercent,
                                            matches = state.findMatches,
                                            activeMatch = activeMatch,
                                            requestFocus = state.focusBlockId == block.id,
                                            isFirstBlock = idx == 0,
                                            onFocusConsumed = viewModel::consumeFocusRequest,
                                            onFocused = { sel -> viewModel.onBlockFocused(block.id, sel) },
                                            onTextChange = { text, sel -> viewModel.onParagraphTextChange(block.id, text, sel) },
                                            onMergeWithPrevious = { viewModel.mergeWithPrevious(block.id) },
                                            onToggleChecklist = { viewModel.toggleChecklistItem(block.id) },
                                        )

                                        is DocBlock.Table -> TableBlockItem(
                                            block = block,
                                            isActive = state.activeBlockId == block.id,
                                            inkColor = inkColor,
                                            zoomScale = state.zoomPercent,
                                            onSelect = { viewModel.onBlockFocused(block.id, androidx.compose.ui.text.TextRange.Zero) },
                                            onCellChange = { r, c, t -> viewModel.updateTableCell(block.id, r, c, t) },
                                            onAddRow = { viewModel.addTableRow(block.id) },
                                            onAddCol = { viewModel.addTableColumn(block.id) },
                                            onRemoveRow = { viewModel.removeTableRow(block.id) },
                                            onRemoveCol = { viewModel.removeTableColumn(block.id) },
                                            onCycleStyle = { viewModel.cycleTableStyle(block.id) },
                                            onDelete = { viewModel.deleteBlock(block.id) },
                                        )

                                        is DocBlock.Image -> ImageBlockItem(
                                            block = block,
                                            isActive = state.activeBlockId == block.id,
                                            mutedInkColor = mutedInk,
                                            onSelect = { viewModel.onBlockFocused(block.id, androidx.compose.ui.text.TextRange.Zero) },
                                            onWidthChange = { viewModel.updateImageWidth(block.id, it) },
                                            onCaptionChange = { viewModel.updateImageCaption(block.id, it) },
                                            onAlignChange = { viewModel.updateImageAlign(block.id, it) },
                                            onDelete = { viewModel.deleteBlock(block.id) },
                                        )

                                        is DocBlock.Divider -> DividerBlockItem(
                                            block = block,
                                            isActive = state.activeBlockId == block.id,
                                            mutedInkColor = mutedInk,
                                            onSelect = { viewModel.onBlockFocused(block.id, androidx.compose.ui.text.TextRange.Zero) },
                                            onDelete = { viewModel.deleteBlock(block.id) },
                                        )

                                        is DocBlock.PageBreak -> PageBreakBlockItem(
                                            isActive = state.activeBlockId == block.id,
                                            mutedInkColor = mutedInk,
                                            onSelect = { viewModel.onBlockFocused(block.id, androidx.compose.ui.text.TextRange.Zero) },
                                            onDelete = { viewModel.deleteBlock(block.id) },
                                        )
                                    }
                                }

                                // Footer strip
                                if ((setup.footerText.isNotBlank() || setup.showPageNumbers) && state.viewMode == EditorViewMode.PRINT) {
                                    item(key = "__footer__") {
                                        Column(modifier = Modifier.fillMaxWidth().padding(top = 24.dp)) {
                                            HorizontalDivider(thickness = 0.5.dp, color = mutedInk.copy(alpha = 0.25f))
                                            Spacer(Modifier.height(6.dp))
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(setup.footerText, style = MaterialTheme.typography.labelSmall, color = mutedInk.copy(alpha = 0.75f))
                                                if (setup.showPageNumbers) {
                                                    Text("${state.stats.estimatedPages}", style = MaterialTheme.typography.labelSmall, color = mutedInk.copy(alpha = 0.75f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Quick Formatting Bar & Collapsible Word Ribbon
            if (state.viewMode != EditorViewMode.READING) {
                WordRibbonContainer(
                    state = state,
                    themeMode = themeMode,
                    viewModel = viewModel,
                    onPickImage = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onOpenTablePicker = { showTablePicker = true },
                    onOpenDrawing = { showDrawing = true },
                    onOpenLink = { showLink = true },
                    onOpenSymbols = { showSymbols = true },
                    onOpenHeaderFooter = { showHeaderFooter = true },
                    onOpenStats = { showStats = true },
                    onOpenComments = { showComments = true },
                    onOpenHistory = { showHistory = true },
                    onOpenOutline = { showOutline = true },
                )
            } else {
                // Minimal exit bar in Reading mode
                Surface(color = extraColors.chromeSurface, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${state.stats.words} words  •  ${state.stats.readingMinutes} min", style = MaterialTheme.typography.labelMedium)
                        TextButton(onClick = { viewModel.setViewMode(EditorViewMode.PRINT) }) {
                            Text("Edit")
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 64.dp),
        )
    }

    // Modal Sheets & Dialogs
    if (showTablePicker) {
        TablePickerDialog(
            onDismiss = { showTablePicker = false },
            onInsert = { r, c, p -> viewModel.insertTable(r, c, p) },
        )
    }
    if (showDrawing) {
        DrawingCanvasDialog(
            onDismiss = { showDrawing = false },
            onSave = viewModel::insertDrawingBitmap,
        )
    }
    if (showLink) {
        LinkDialog(
            onDismiss = { showLink = false },
            onInsert = viewModel::setLink,
        )
    }
    if (showSymbols) {
        SymbolsDialog(
            onDismiss = { showSymbols = false },
            onSelect = viewModel::insertSymbol,
        )
    }
    if (showHeaderFooter) {
        HeaderFooterDialog(
            pageSetup = state.document.pageSetup,
            onDismiss = { showHeaderFooter = false },
            onSave = { h, f, w, n ->
                viewModel.updatePageSetup { it.copy(headerText = h, footerText = f, watermarkText = w, showPageNumbers = n) }
            },
        )
    }
    if (showStats) {
        StatsReviewDialog(
            stats = state.stats,
            proofIssues = state.proofIssues,
            onJumpToBlock = viewModel::jumpToBlock,
            onDismiss = { showStats = false },
        )
    }
    if (showComments) {
        CommentsDialog(
            comments = state.document.comments,
            onAdd = viewModel::addComment,
            onToggleResolve = viewModel::toggleCommentResolved,
            onDelete = viewModel::deleteComment,
            onJump = viewModel::jumpToBlock,
            onDismiss = { showComments = false },
        )
    }
    if (showHistory) {
        RevisionHistoryDialog(
            revisions = revisions,
            onSaveSnapshot = { viewModel.saveNow(createSnapshotLabel = it) },
            onRestore = viewModel::restoreRevision,
            onDismiss = { showHistory = false },
        )
    }
    if (showOutline) {
        OutlinePaneDialog(
            blocks = state.document.blocks,
            onJump = viewModel::jumpToBlock,
            onDismiss = { showOutline = false },
        )
    }
    if (showExport) {
        ExportShareDialog(
            onSaveAs = ::launchExport,
            onShare = { fmt ->
                viewModel.shareDocument(fmt) { intent ->
                    context.startActivity(Intent.createChooser(intent, null))
                }
            },
            onPrint = { viewModel.printCurrentDocument(context) },
            onDismiss = { showExport = false },
        )
    }
}

@Composable
private fun FindReplaceBar(
    findQuery: String,
    replaceQuery: String,
    matchLabel: String,
    onFindChange: (String) -> Unit,
    onReplaceChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onReplaceOne: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(
                value = findQuery,
                onValueChange = onFindChange,
                placeholder = { Text("Find", fontSize = 13.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Text(matchLabel, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 4.dp))
            IconButton(onClick = onPrev) { Icon(Icons.Outlined.KeyboardArrowUp, "Previous match") }
            IconButton(onClick = onNext) { Icon(Icons.Outlined.KeyboardArrowDown, "Next match") }
            IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, "Close find") }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = replaceQuery,
                onValueChange = onReplaceChange,
                placeholder = { Text("Replace", fontSize = 13.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onReplaceOne) { Text("Replace") }
            TextButton(onClick = onReplaceAll) { Text("All") }
        }
    }
}

@Composable
private fun HorizontalRuler(modifier: Modifier = Modifier) {
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val bgColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    Canvas(modifier = modifier.background(bgColor)) {
        val ticks = 40
        val step = size.width / ticks
        for (i in 0..ticks) {
            val x = i * step
            val h = when {
                i % 5 == 0 -> size.height * 0.72f
                else -> size.height * 0.36f
            }
            drawLine(
                color = tickColor,
                start = Offset(x, size.height),
                end = Offset(x, size.height - h),
                strokeWidth = 1f,
            )
        }
    }
}
