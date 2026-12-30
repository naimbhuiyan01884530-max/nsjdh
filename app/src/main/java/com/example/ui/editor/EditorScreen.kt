package com.example.ui.editor

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Preview
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.io.PdfStudioEngine
import com.example.data.local.ExportFormat
import com.example.data.model.AppThemeMode
import com.example.data.model.CitationStyle
import com.example.data.model.DocBlock
import com.example.data.model.EditorToolMode
import com.example.data.model.EditorViewMode
import com.example.data.model.ListType
import com.example.data.model.PageNumberFormat
import com.example.data.model.PdfPageTransform
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalUiStrings
import com.example.ui.theme.LocalWordDocColors
import java.util.Locale

@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    themeMode: AppThemeMode,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val revisions by viewModel.revisions.collectAsStateWithLifecycle()
    val signatures by viewModel.signatures.collectAsStateWithLifecycle()
    val snippets by viewModel.snippets.collectAsStateWithLifecycle()
    val citations by viewModel.citations.collectAsStateWithLifecycle()
    val allDocuments by viewModel.allDocuments.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val extraColors = LocalWordDocColors.current
    val s = LocalUiStrings.current
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showTablePicker by remember { mutableStateOf(false) }
    var showDrawing by remember { mutableStateOf(false) }
    var showShapes by remember { mutableStateOf(false) }
    var showSignatures by remember { mutableStateOf(false) }
    var showChartEditor by remember { mutableStateOf<DocBlock.Chart?>(null) }
    var showNewChart by remember { mutableStateOf(false) }
    var showDiagramEditor by remember { mutableStateOf<DocBlock.Diagram?>(null) }
    var showNewDiagram by remember { mutableStateOf(false) }
    var showEquationEditor by remember { mutableStateOf<DocBlock.Equation?>(null) }
    var showNewEquation by remember { mutableStateOf(false) }
    var showQr by remember { mutableStateOf(false) }
    var showCoverEditor by remember { mutableStateOf<DocBlock.CoverPage?>(null) }
    var showNewCover by remember { mutableStateOf(false) }
    var showCitations by remember { mutableStateOf(false) }
    var showFootnotes by remember { mutableStateOf(false) }
    var showSnippets by remember { mutableStateOf(false) }
    var showClipboard by remember { mutableStateOf(false) }
    var showLink by remember { mutableStateOf(false) }
    var showSymbols by remember { mutableStateOf(false) }
    var showHeaderFooter by remember { mutableStateOf(false) }
    var showCustomLayout by remember { mutableStateOf(false) }
    var showStats by remember { mutableStateOf(false) }
    var showComments by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showDiff by remember { mutableStateOf(false) }
    var showOutline by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var showCommands by remember { mutableStateOf(false) }
    var showPinLock by remember { mutableStateOf(false) }
    var showLayers by remember { mutableStateOf(false) }
    var showInsertStudio by remember { mutableStateOf(false) }
    var showThemes by remember { mutableStateOf(false) }
    var showWatermark by remember { mutableStateOf(false) }
    var showDocProperties by remember { mutableStateOf(false) }
    var showGoTo by remember { mutableStateOf(false) }
    var showParaTools by remember { mutableStateOf(false) }
    var showInspect by remember { mutableStateOf(false) }
    var showReviewingPane by remember { mutableStateOf(false) }
    var showCombineDocs by remember { mutableStateOf(false) }
    var showMailMerge by remember { mutableStateOf(false) }
    var showEnvelopes by remember { mutableStateOf(false) }
    var showImmersiveReader by remember { mutableStateOf(false) }
    var cropOverlayTarget by remember { mutableStateOf<com.example.data.model.PageOverlayItem?>(null) }
    var cropBlockTarget by remember { mutableStateOf<DocBlock.Image?>(null) }
    var designEditPageIndex by remember { mutableStateOf<Int?>(null) }
    var showThumbnailStrip by remember { mutableStateOf(false) }
    var showPageManager by remember { mutableStateOf(false) }
    val pageScrollState = rememberScrollState()
    val pageHScrollState = rememberScrollState()
    val pageOffsetsY = remember { mutableStateMapOf<Int, Int>() }

    var pendingExportFormat by remember { mutableStateOf<ExportFormat?>(null) }
    var pendingSplitIndices by remember { mutableStateOf<List<Int>?>(null) }

    // Zero-permission Photo Picker
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.insertImageFromUri(uri)
    }

    // SAF CSV import for Tables
    val csvPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importCsvTableFromUri(uri)
    }

    // Typed SAF Export launchers (exact MIME type prevents "Untitled.pdf (4)" Android renaming bug!)
    val pdfExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.PDF.mimeType)) { uri ->
        val split = pendingSplitIndices
        if (uri != null) {
            if (split != null) viewModel.exportPdfSubset(split, uri)
            else viewModel.exportToUri(ExportFormat.PDF, uri)
        }
        pendingExportFormat = null; pendingSplitIndices = null
    }
    val docxExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.DOCX.mimeType)) { uri ->
        if (uri != null) viewModel.exportToUri(ExportFormat.DOCX, uri)
        pendingExportFormat = null
    }
    val htmlExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.HTML.mimeType)) { uri ->
        if (uri != null) viewModel.exportToUri(ExportFormat.HTML, uri)
        pendingExportFormat = null
    }
    val mdExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.MARKDOWN.mimeType)) { uri ->
        if (uri != null) viewModel.exportToUri(ExportFormat.MARKDOWN, uri)
        pendingExportFormat = null
    }
    val txtExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.TXT.mimeType)) { uri ->
        if (uri != null) viewModel.exportToUri(ExportFormat.TXT, uri)
        pendingExportFormat = null
    }
    val pngExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.PNG.mimeType)) { uri ->
        if (uri != null) viewModel.exportToUri(ExportFormat.PNG, uri)
        pendingExportFormat = null
    }
    val csvExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.CSV.mimeType)) { uri ->
        if (uri != null) viewModel.exportToUri(ExportFormat.CSV, uri)
        pendingExportFormat = null
    }
    val rtfExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.RTF.mimeType)) { uri ->
        if (uri != null) viewModel.exportToUri(ExportFormat.RTF, uri)
        pendingExportFormat = null
    }
    val odtExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.ODT.mimeType)) { uri ->
        if (uri != null) viewModel.exportToUri(ExportFormat.ODT, uri)
        pendingExportFormat = null
    }
    val jpgExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.JPG.mimeType)) { uri ->
        if (uri != null) viewModel.exportToUri(ExportFormat.JPG, uri)
        pendingExportFormat = null
    }

    // Offline / system Voice Dictation
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) viewModel.insertRawText(spoken + " ")
        }
    }

    fun startDictation() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (s.lang == AppLanguage.BN) "bn-BD" else Locale.getDefault().toLanguageTag())
        }
        runCatching { voiceLauncher.launch(intent) }
    }

    fun launchExport(format: ExportFormat) {
        pendingSplitIndices = null
        pendingExportFormat = format
        val fileName = format.buildFileName(state.document.title)
        when (format) {
            ExportFormat.PDF -> pdfExportLauncher.launch(fileName)
            ExportFormat.DOCX -> docxExportLauncher.launch(fileName)
            ExportFormat.RTF -> rtfExportLauncher.launch(fileName)
            ExportFormat.ODT -> odtExportLauncher.launch(fileName)
            ExportFormat.HTML -> htmlExportLauncher.launch(fileName)
            ExportFormat.MARKDOWN -> mdExportLauncher.launch(fileName)
            ExportFormat.TXT -> txtExportLauncher.launch(fileName)
            ExportFormat.PNG -> pngExportLauncher.launch(fileName)
            ExportFormat.JPG -> jpgExportLauncher.launch(fileName)
            ExportFormat.CSV -> csvExportLauncher.launch(fileName)
        }
    }

    // Full-screen Live PDF Preview or PDF Page Organizer
    if (state.showPreviewScreen) {
        LivePdfPreviewScreen(
            document = state.document,
            onBack = { viewModel.setShowPreviewScreen(false) },
            onSavePdf = { launchExport(ExportFormat.PDF) },
            onPrint = { viewModel.printCurrentDocument(context) },
            onSharePdf = {
                viewModel.shareDocument(ExportFormat.PDF) { intent -> context.startActivity(Intent.createChooser(intent, null)) }
            },
        )
        return
    }

    if (state.showOrganizerScreen && state.document.sourcePdfFile != null) {
        PdfPageOrganizerScreen(
            document = state.document,
            onBack = { viewModel.setShowOrganizerScreen(false) },
            onSaveTransforms = viewModel::updatePdfTransforms,
            onExtractSelected = { indices ->
                pendingSplitIndices = indices
                pdfExportLauncher.launch(ExportFormat.PDF.buildFileName(state.document.title, "_split"))
            },
        )
        return
    }

    BackHandler {
        when {
            state.toolMode == EditorToolMode.INK -> viewModel.setToolMode(EditorToolMode.TEXT)
            state.ribbonExpanded -> viewModel.setRibbonExpanded(false)
            state.findBarVisible -> viewModel.setFindBarVisible(false)
            else -> { viewModel.saveNow(); onBack() }
        }
    }

    val setup = state.document.pageSetup
    val pageSlices = remember(state.document.blocks, setup, state.document.footnotes.size, context) {
        paginateBlocks(state.document.blocks, setup, state.document.footnotes.size, context)
    }
    val unifiedTotalPages = pageSlices.size.coerceAtLeast(1)
    val clampedActivePageIdx = state.activePdfPageIndex.coerceIn(0, unifiedTotalPages - 1)

    LaunchedEffect(state.scrollToPageEvent) {
        val event = state.scrollToPageEvent ?: return@LaunchedEffect
        val targetIdx = event.second.coerceIn(0, unifiedTotalPages - 1)
        if (state.viewMode == EditorViewMode.PRINT) {
            val y = pageOffsetsY[targetIdx]
            if (y != null) {
                pageScrollState.animateScrollTo(y.coerceIn(0, pageScrollState.maxValue))
            } else {
                val frac = (targetIdx.toFloat() / (unifiedTotalPages - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
                pageScrollState.animateScrollTo((frac * pageScrollState.maxValue).toInt())
            }
        } else {
            val bIdx = pageSlices.getOrNull(targetIdx)?.blockIndices?.firstOrNull() ?: 0
            listState.animateScrollToItem(bIdx.coerceIn(0, (state.document.blocks.size - 1).coerceAtLeast(0)))
        }
        viewModel.consumeScrollToPageEvent()
    }

    LaunchedEffect(state.scrollToBlockEvent) {
        val event = state.scrollToBlockEvent
        if (event != null) {
            if (state.viewMode == EditorViewMode.MOBILE) {
                listState.animateScrollToItem(event.second.coerceAtLeast(0))
            } else {
                val pageIdx = pageSlices.indexOfFirst { event.second in it.blockIndices }.takeIf { it >= 0 } ?: 0
                val y = pageOffsetsY[pageIdx]
                if (y != null) pageScrollState.animateScrollTo(y.coerceIn(0, pageScrollState.maxValue))
                else {
                    val frac = (event.second.toFloat() / state.document.blocks.size.coerceAtLeast(1)).coerceIn(0f, 1f)
                    pageScrollState.animateScrollTo((frac * pageScrollState.maxValue).toInt())
                }
            }
            viewModel.consumeScrollEvent()
        }
    }

    // Auto-scroll gently to active cursor block when ribbon expands/collapses
    LaunchedEffect(state.ribbonExpanded) {
        if (state.ribbonExpanded && state.activeBlockId != null) {
            val idx = state.document.blocks.indexOfFirst { it.id == state.activeBlockId }
            if (idx >= 0) {
                if (state.viewMode == EditorViewMode.MOBILE) {
                    listState.animateScrollToItem(idx)
                }
            }
        }
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    LaunchedEffect(state.diffLines) {
        if (state.diffLines.isNotEmpty()) showDiff = true
    }

    // Immediately release text focus & IME when an overlay is inserted/selected so OverlayActionMiniBar stays open!
    LaunchedEffect(state.selectedOverlayId) {
        if (state.selectedOverlayId != null) {
            focusManager.clearFocus(force = true)
        }
    }

    val pagePaper = setup.pageColorArgb?.let { Color(it) } ?: extraColors.pagePaper
    val paperIsDark = pagePaper.luminance() < 0.35f
    val inkColor = if (paperIsDark) Color(0xFFE3E7EE) else Color(0xFF1F242D)
    val mutedInk = if (paperIsDark) Color(0xFF9AA4B4) else Color(0xFF5A6472)
    val pageMarginDp = when (state.viewMode) {
        EditorViewMode.PRINT -> (setup.effLeftPt() * 0.35f).coerceIn(14f, 38f).dp
        EditorViewMode.MOBILE -> 14.dp
        EditorViewMode.READING -> 20.dp
    }

    // Precompute list counters & line numbers
    val (listNumbers, lineNumbers) = remember(state.document.blocks) {
        val arr = IntArray(state.document.blocks.size)
        val lines = IntArray(state.document.blocks.size)
        var counter = 0
        var line = 1
        state.document.blocks.forEachIndexed { idx, block ->
            lines[idx] = line
            if (block is DocBlock.Paragraph) {
                line += block.text.count { it == '\n' } + 1
                if (block.listType == ListType.NUMBERED) { counter++; arr[idx] = counter } else counter = 0
            } else {
                counter = 0
            }
        }
        arr to lines
    }

    val activeMatch = state.findMatches.getOrNull(state.activeMatchIndex)
    val isPdfMode = state.document.sourcePdfFile != null
    val sourcePdfFile = remember(state.document.sourcePdfFile) {
        state.document.sourcePdfFile?.let { PdfStudioEngine.getPdfFile(context, it) }
    }

    val commands = remember(s, isPdfMode, state.toolMode) {
        buildList {
            add(CommandEntry(s.preview, s.tabView) { viewModel.setShowPreviewScreen(true) })
            add(CommandEntry(s.inkMode, s.tabDraw) { viewModel.setToolMode(if (state.toolMode == EditorToolMode.INK) EditorToolMode.TEXT else EditorToolMode.INK) })
            if (isPdfMode) add(CommandEntry(s.pageOrganizer, s.tabView) { viewModel.setShowOrganizerScreen(true) })
            add(CommandEntry("Insert Studio", s.tabInsert) { showInsertStudio = true })
            add(CommandEntry("Themes & Styles", s.tabLayout) { showThemes = true })
            add(CommandEntry("Watermark Gallery", s.tabLayout) { showWatermark = true })
            add(CommandEntry("Document Properties", s.tabReview) { showDocProperties = true })
            add(CommandEntry("Go To (Page / Heading / Table)", s.tabHome) { showGoTo = true })
            add(CommandEntry("Paragraph & Text Effects", s.tabHome) { showParaTools = true })
            add(CommandEntry("Toggle Formatting Marks (¶)", s.tabHome) { viewModel.toggleFormattingMarks() })
            add(CommandEntry("Inspect Document (Privacy)", s.tabReview) { showInspect = true })
            add(CommandEntry("Reviewing & Accessibility Pane", s.tabReview) { viewModel.runProofingCheck(); showReviewingPane = true })
            add(CommandEntry(if (state.document.markedAsFinal) "Unlock Final Mode" else "Mark as Final", s.tabReview) { viewModel.setMarkedAsFinal(!state.document.markedAsFinal) })
            add(CommandEntry("Combine Document", s.tabReview) { showCombineDocs = true })
            add(CommandEntry("Mail Merge Lite (CSV)", s.tabLayout) { showMailMerge = true })
            add(CommandEntry("Envelopes & Labels", s.tabLayout) { showEnvelopes = true })
            add(CommandEntry("Immersive Reader", s.tabView) { showImmersiveReader = true })
            add(CommandEntry("Export All Pages to Gallery (PNG)", s.share) { viewModel.exportPagesToGallery(asJpg = false) })
            add(CommandEntry("Export All Pages to Gallery (JPG)", s.share) { viewModel.exportPagesToGallery(asJpg = true) })
            add(CommandEntry(s.table, s.tabInsert) { showTablePicker = true })
            add(CommandEntry(s.picture, s.tabInsert) { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })
            add(CommandEntry(s.drawPad, s.tabInsert) { showDrawing = true })
            add(CommandEntry(s.shape, s.tabInsert) { showShapes = true })
            add(CommandEntry(s.signature, s.tabInsert) { showSignatures = true })
            add(CommandEntry(s.chart, s.tabInsert) { showNewChart = true })
            add(CommandEntry(s.diagram, s.tabInsert) { showNewDiagram = true })
            add(CommandEntry(s.equation, s.tabInsert) { showNewEquation = true })
            add(CommandEntry(s.qrBarcode, s.tabInsert) { showQr = true })
            add(CommandEntry(s.coverPage, s.tabInsert) { showNewCover = true })
            add(CommandEntry(s.toc, s.tabInsert) { viewModel.insertToc() })
            add(CommandEntry(s.listFigures, s.tabInsert) { viewModel.insertListOfFigures() })
            add(CommandEntry(s.footnote, s.tabInsert) { showFootnotes = true })
            add(CommandEntry(s.citation, s.tabInsert) { showCitations = true })
            add(CommandEntry(s.bibliography, s.tabInsert) { viewModel.insertBibliography(CitationStyle.APA) })
            add(CommandEntry(s.snippets, s.tabHome) { showSnippets = true })
            add(CommandEntry(s.clipboard, s.tabHome) { showClipboard = true })
            add(CommandEntry(s.pageBreak, s.tabInsert) { viewModel.insertPageBreak() })
            add(CommandEntry(s.divider, s.tabInsert) { viewModel.insertDivider() })
            add(CommandEntry(s.quote, s.tabInsert) { viewModel.insertQuote() })
            add(CommandEntry(s.callout, s.tabInsert) { viewModel.insertCallout() })
            add(CommandEntry(s.link, s.tabInsert) { showLink = true })
            add(CommandEntry(s.symbol, s.tabInsert) { showSymbols = true })
            add(CommandEntry(s.date, s.tabInsert) { viewModel.insertDateStamp() })
            add(CommandEntry(s.time, s.tabInsert) { viewModel.insertTimeStamp() })
            add(CommandEntry("${s.margins} / ${s.pageBorder}", s.tabLayout) { showCustomLayout = true })
            add(CommandEntry(s.headerFooter, s.tabLayout) { showHeaderFooter = true })
            add(CommandEntry(s.findReplace, s.tabReview) { viewModel.setFindBarVisible(true) })
            add(CommandEntry(s.wordCount, s.tabReview) { viewModel.runProofingCheck(); showStats = true })
            add(CommandEntry(s.readAloud, s.tabReview) { viewModel.toggleReadAloud() })
            add(CommandEntry(s.dictate, s.tabReview) { startDictation() })
            add(CommandEntry(s.comments, s.tabReview) { showComments = true })
            add(CommandEntry(s.history, s.tabReview) { showHistory = true })
            add(CommandEntry(s.outline, s.tabView) { showOutline = true })
            add(CommandEntry(s.focusMode, s.tabView) { viewModel.toggleFocusMode() })
            add(CommandEntry(s.timer, s.tabReview) { viewModel.togglePomodoro() })
            add(CommandEntry(s.lock, s.settings) { showPinLock = true })
            add(CommandEntry(s.export, s.share) { showExport = true })
            add(CommandEntry(s.print, s.share) { viewModel.printCurrentDocument(context) })
            add(CommandEntry("EN / বাংলা", s.language) { viewModel.setLanguage(if (s.lang == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN) })
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(extraColors.deskBackground)
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.isCtrlPressed) {
                    when (ev.key) {
                        Key.B -> { viewModel.toggleBold(); true }
                        Key.I -> { viewModel.toggleItalic(); true }
                        Key.U -> { viewModel.toggleUnderline(); true }
                        Key.Z -> { viewModel.undo(); true }
                        Key.Y -> { viewModel.redo(); true }
                        Key.S -> { viewModel.saveNow(); true }
                        Key.F -> { viewModel.setFindBarVisible(true); true }
                        Key.A -> { viewModel.selectAllInActiveParagraph(); true }
                        Key.P -> { viewModel.printCurrentDocument(context); true }
                        Key.G -> { showGoTo = true; true }
                        else -> false
                    }
                } else false
            },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Editor Chrome
            Surface(
                color = extraColors.chromeSurface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars),
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { viewModel.saveNow(); onBack() }, modifier = Modifier.testTag("editor_back_button")) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            BasicTextField(
                                value = state.document.title,
                                onValueChange = viewModel::renameTitle,
                                singleLine = true,
                                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth().testTag("editor_title_input"),
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "${setup.pageSize.label} • ${state.stats.words}w • p.${clampedActivePageIdx + 1}/$unifiedTotalPages • ${if (state.isSaving) "…" else state.lastSavedLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (state.pomodoroRunning) {
                                    Text(
                                        text = "%02d:%02d".format(state.pomodoroSecondsLeft / 60, state.pomodoroSecondsLeft % 60),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { viewModel.setToolMode(if (state.toolMode == EditorToolMode.INK) EditorToolMode.TEXT else EditorToolMode.INK) },
                            modifier = Modifier.testTag("editor_ink_toggle"),
                        ) {
                            Icon(
                                Icons.Outlined.Draw,
                                contentDescription = s.inkMode,
                                tint = if (state.toolMode == EditorToolMode.INK) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(onClick = { viewModel.setShowPreviewScreen(true) }, modifier = Modifier.testTag("editor_preview_button")) {
                            Icon(Icons.Outlined.Preview, contentDescription = s.preview)
                        }
                        IconButton(onClick = { showCommands = true }, modifier = Modifier.testTag("editor_commands_button")) {
                            Icon(Icons.Outlined.Search, contentDescription = s.commands)
                        }
                        IconButton(onClick = { showExport = true }, modifier = Modifier.testTag("editor_export_button")) {
                            Icon(Icons.Outlined.Share, contentDescription = s.export)
                        }
                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) { Icon(Icons.Outlined.MoreVert, "More") }
                            DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
                                if (!isPdfMode && state.viewMode == EditorViewMode.PRINT) {
                                    DropdownMenuItem(
                                        text = { Text(if (showThumbnailStrip) "Hide Pages Strip" else "Pages Strip") },
                                        leadingIcon = { Icon(Icons.Outlined.ViewCarousel, null) },
                                        onClick = { showOverflowMenu = false; showThumbnailStrip = !showThumbnailStrip },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Manage Pages ($unifiedTotalPages)") },
                                        leadingIcon = { Icon(Icons.Outlined.Layers, null) },
                                        onClick = { showOverflowMenu = false; showPageManager = true },
                                    )
                                }
                                DropdownMenuItem(text = { Text(s.save) }, leadingIcon = { Icon(Icons.Outlined.Save, null) }, onClick = { showOverflowMenu = false; viewModel.saveNow() })
                                DropdownMenuItem(text = { Text(s.undo) }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Undo, null) }, enabled = state.canUndo, onClick = { showOverflowMenu = false; viewModel.undo() })
                                DropdownMenuItem(text = { Text(s.redo) }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Redo, null) }, enabled = state.canRedo, onClick = { showOverflowMenu = false; viewModel.redo() })
                                DropdownMenuItem(text = { Text(s.findReplace) }, leadingIcon = { Icon(Icons.Outlined.Search, null) }, onClick = { showOverflowMenu = false; viewModel.setFindBarVisible(true) })
                                DropdownMenuItem(text = { Text(s.dictate) }, leadingIcon = { Icon(Icons.Outlined.Mic, null) }, onClick = { showOverflowMenu = false; startDictation() })
                                DropdownMenuItem(text = { Text(if (state.isSpeaking) s.stopAudio else s.readAloud) }, leadingIcon = { Icon(if (state.isSpeaking) Icons.Outlined.Stop else Icons.Outlined.VolumeUp, null) }, onClick = { showOverflowMenu = false; viewModel.toggleReadAloud() })
                                if (isPdfMode) DropdownMenuItem(text = { Text(s.pageOrganizer) }, leadingIcon = { Icon(Icons.Outlined.ViewColumn, null) }, onClick = { showOverflowMenu = false; viewModel.setShowOrganizerScreen(true) })
                                DropdownMenuItem(text = { Text(s.lock) }, leadingIcon = { Icon(Icons.Outlined.Lock, null) }, onClick = { showOverflowMenu = false; showPinLock = true })
                                DropdownMenuItem(text = { Text(s.print) }, onClick = { showOverflowMenu = false; viewModel.printCurrentDocument(context) })
                            }
                        }
                    }

                    // Word goal progress strip
                    if (state.document.wordGoal > 0) {
                        val prog = (state.stats.words.toFloat() / state.document.wordGoal).coerceIn(0f, 1f)
                        LinearProgressIndicator(progress = { prog }, modifier = Modifier.fillMaxWidth().height(2.5.dp))
                    }

                    state.autoRecoverDraft?.let { draft ->
                        AutoRecoverBanner(
                            draftTitle = draft.title.ifBlank { "Untitled" },
                            onRestore = viewModel::restoreAutoRecoverDraft,
                            onDiscard = viewModel::discardAutoRecoverDraft,
                        )
                    }
                    if (state.document.markedAsFinal) {
                        MarkAsFinalBanner(onUnlock = { viewModel.setMarkedAsFinal(false) })
                    }

                    AnimatedVisibility(visible = setup.showRuler && !isPdfMode) {
                        HorizontalRuler(modifier = Modifier.fillMaxWidth().height(18.dp))
                    }

                    AnimatedVisibility(visible = state.findBarVisible) {
                        FindReplaceBar(
                            findQuery = state.findQuery,
                            replaceQuery = state.replaceQuery,
                            regex = state.findRegex,
                            matchCase = state.findMatchCase,
                            wholeWord = state.findWholeWord,
                            matchLabel = if (state.findMatches.isEmpty()) "0" else "${state.activeMatchIndex + 1}/${state.findMatches.size}",
                            onFindChange = viewModel::setFindQuery,
                            onReplaceChange = viewModel::setReplaceQuery,
                            onToggleRegex = viewModel::toggleFindRegex,
                            onToggleCase = viewModel::toggleFindMatchCase,
                            onToggleWhole = viewModel::toggleFindWholeWord,
                            onPrev = viewModel::prevFindMatch,
                            onNext = viewModel::nextFindMatch,
                            onReplaceOne = viewModel::replaceActiveMatch,
                            onReplaceAll = viewModel::replaceAllMatches,
                            onClose = { viewModel.setFindBarVisible(false) },
                        )
                    }

                    AnimatedVisibility(visible = state.isSpeaking) {
                        Row(
                            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.VolumeUp, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Reading", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.weight(1f))
                            listOf(0.8f, 1.0f, 1.3f).forEach { sp ->
                                TextButton(onClick = { viewModel.setTtsSpeed(sp) }) { Text("${sp}x", fontWeight = if (kotlin.math.abs(state.ttsSpeed - sp) < 0.05f) FontWeight.Bold else FontWeight.Normal) }
                            }
                            IconButton(onClick = viewModel::stopReadAloud) { Icon(Icons.Outlined.Stop, "Stop") }
                        }
                    }

                    HorizontalDivider(thickness = 0.75.dp, color = extraColors.subtleDivider)

                    if (!isPdfMode && state.viewMode == EditorViewMode.PRINT) {
                        PageThumbnailStrip(
                            visible = showThumbnailStrip,
                            pageSlices = pageSlices,
                            blocks = state.document.blocks,
                            setup = setup,
                            activePageIndex = clampedActivePageIdx,
                            defaultPaperColor = pagePaper,
                            onJumpToPage = { idx -> viewModel.jumpToPageNumber(idx + 1, pageSlices) },
                            onAddBlankPage = { viewModel.addBlankPageAfter(pageSlices.lastIndex, pageSlices) },
                            onOpenPageManager = { showPageManager = true },
                        )
                    }
                }
            }

            // Document Canvas
            if (state.isLoading) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.5.dp)
                }
            } else if (isPdfMode && sourcePdfFile != null) {
                // External PDF Annotate Canvas (renders real PDF pages + Ink & Overlay layer on every page!)
                val transforms = state.document.pdfPageTransforms.ifEmpty {
                    List(PdfStudioEngine.getPageCount(sourcePdfFile)) { PdfPageTransform(it) }
                }
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pinchZoomOnly(enabled = state.toolMode != EditorToolMode.INK) { factor ->
                            viewModel.setZoom((state.zoomPercent * factor).coerceIn(0.5f, 2.0f))
                        },
                ) {
                    itemsIndexed(transforms) { pageIdx, tx ->
                        val initCached = remember(sourcePdfFile, tx.sourcePageIndex, tx.rotationDeg, tx.isBlank) {
                            if (tx.isBlank) null else PdfStudioEngine.getCachedPdfPageBitmap(sourcePdfFile, tx.sourcePageIndex, 1080, tx.rotationDeg)
                        }
                        var pageBmp by remember(sourcePdfFile, tx.sourcePageIndex, tx.rotationDeg, tx.isBlank) { mutableStateOf<Bitmap?>(initCached) }
                        var knownAspect by remember(sourcePdfFile, tx.sourcePageIndex, tx.rotationDeg, tx.isBlank) { mutableStateOf(0.707f) }
                        LaunchedEffect(sourcePdfFile, tx.sourcePageIndex, tx.rotationDeg, tx.isBlank) {
                            if (!tx.isBlank) {
                                val rawRatio = PdfStudioEngine.getPageAspectRatio(sourcePdfFile, tx.sourcePageIndex)
                                knownAspect = if (tx.rotationDeg % 180 != 0) (1f / rawRatio.coerceAtLeast(0.2f)) else rawRatio
                                if (pageBmp == null) {
                                    pageBmp = PdfStudioEngine.renderPdfPageBitmap(sourcePdfFile, tx.sourcePageIndex, 1080, tx.rotationDeg)
                                }
                            }
                        }
                        val aspect = pageBmp?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: knownAspect
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth().aspectRatio(aspect).shadow(2.dp, RoundedCornerShape(6.dp))
                                .clickable { viewModel.setActivePdfPageIndex(pageIdx) },
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                pageBmp?.let { b ->
                                    Image(bitmap = b.asImageBitmap(), contentDescription = "PDF Page ${pageIdx + 1}", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                                }
                                PageInkAndOverlayLayer(
                                    pageIndex = pageIdx,
                                    toolMode = state.toolMode,
                                    inkStrokes = state.document.inkStrokes,
                                    overlays = state.document.overlays,
                                    selectedOverlayId = state.selectedOverlayId,
                                    snapEnabled = setup.snapEnabled,
                                    activeInkTool = state.activeInkTool,
                                    activeInkColor = state.activeInkColor,
                                    activeInkWidth = state.activeInkWidth,
                                    activeInkOpacity = state.activeInkOpacity,
                                    onAddStroke = viewModel::addInkStroke,
                                    onEraseAt = { pt -> viewModel.eraseStrokeAt(pageIdx, pt) },
                                    onSelectOverlay = { id -> viewModel.setActivePdfPageIndex(pageIdx); viewModel.selectOverlay(id) },
                                    onUpdateOverlay = viewModel::updateOverlay,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            } else {
                // True 1:1 WYSIWYG Fixed-Ratio Page Canvas (Matches PDF Preview!)
                if (state.viewMode == EditorViewMode.PRINT) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(extraColors.deskBackground)
                            .pinchZoomOnly(enabled = state.toolMode != EditorToolMode.INK) { factor ->
                                viewModel.setZoom((state.zoomPercent * factor).coerceIn(0.5f, 2.0f))
                            },
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        val baseWidthDp = (maxWidth - 20.dp).coerceIn(220.dp, 720.dp)
                        val pageWidthDp = (baseWidthDp * state.zoomPercent).coerceIn(180.dp, 1440.dp)
                        val effW = setup.effWidthPt().toFloat().coerceAtLeast(100f)
                        val effH = setup.effHeightPt().toFloat().coerceAtLeast(100f)
                        val pageHeightDp = pageWidthDp * (effH / effW)
                        val ptScale = pageWidthDp.value / effW

                        val mTopDp = (setup.effTopPt() * ptScale).dp
                        val mBottomDp = (setup.effBottomPt() * ptScale).dp
                        val mLeftDp = (setup.effLeftPt() * ptScale).dp
                        val mRightDp = (setup.effRightPt() * ptScale).dp
                        val mLeftFrac = (setup.effLeftPt() / effW).coerceIn(0.02f, 0.3f)
                        val mRightFrac = ((effW - setup.effRightPt()) / effW).coerceIn(0.7f, 0.98f)

                        val totalPagesCount = unifiedTotalPages

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(pageScrollState, enabled = state.toolMode != EditorToolMode.INK)
                                .let { mod ->
                                    if (pageWidthDp > maxWidth) mod.horizontalScroll(pageHScrollState, enabled = state.toolMode != EditorToolMode.INK)
                                    else mod
                                }
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                pageSlices.forEach { slice ->
                                    val pIdx = slice.pageIndex
                                    val pNum = pIdx + 1
                                    val pSetup = remember(setup, pIdx) { setup.effectiveForPage(pIdx) }
                                    val pPaper = pSetup.pageColorArgb?.let { Color(it) } ?: pagePaper
                                    val pIsDark = pSetup.pageColorArgb?.let {
                                        val r = android.graphics.Color.red(it)
                                        val g = android.graphics.Color.green(it)
                                        val b = android.graphics.Color.blue(it)
                                        (0.299 * r + 0.587 * g + 0.114 * b) < 128
                                    } ?: paperIsDark
                                    val pInk = if (pIsDark) Color(0xFFE3E7EE) else Color(0xFF1F242D)
                                    val pMuted = if (pIsDark) Color(0xFF9AA4B4) else Color(0xFF5A6472)
                                    val isLastPage = pIdx == pageSlices.lastIndex
                                    val hideHf = pSetup.differentFirstPage && pNum == 1
                                    val hasCustomDesign = setup.pageDesignOverrides.containsKey(pIdx)

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.onGloballyPositioned { coords ->
                                            pageOffsetsY[pIdx] = coords.positionInParent().y.toInt()
                                        },
                                    ) {
                                        // Subtle per-page label & design customization trigger
                                        Row(
                                            modifier = Modifier
                                                .width(pageWidthDp)
                                                .padding(bottom = 4.dp, start = 2.dp, end = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "Page $pNum / $totalPagesCount" + if (hasCustomDesign) " • Custom" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (clampedActivePageIdx == pIdx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { showPageManager = true }
                                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (hasCustomDesign) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                                modifier = Modifier
                                                    .clickable {
                                                        viewModel.setActivePdfPageIndex(pIdx)
                                                        designEditPageIndex = pIdx
                                                    },
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Icon(
                                                        Icons.Outlined.Palette,
                                                        contentDescription = "Page $pNum design",
                                                        modifier = Modifier.size(13.dp),
                                                        tint = if (hasCustomDesign) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                    Text(
                                                        text = "Design",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (hasCustomDesign) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }

                                        // STRICT FIXED-HEIGHT PAGE SHEET (no stretching past physical A4/Letter/Legal/A5 height!)
                                        Surface(
                                            color = pPaper,
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier
                                                .width(pageWidthDp)
                                                .height(pageHeightDp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .shadow(4.dp, RoundedCornerShape(4.dp))
                                                .clickable { viewModel.setActivePdfPageIndex(pIdx) },
                                        ) {
                                            Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
                                                // Per-page decorations (inherits Page 1 by default, customizable per page!)
                                                StationeryAndBorderBackground(
                                                    stationery = pSetup.stationery,
                                                    borderStyle = pSetup.pageBorderStyle,
                                                    borderColor = Color(pSetup.pageBorderColorArgb),
                                                    borderWidthDp = pSetup.pageBorderWidthPt,
                                                    showGridlines = pSetup.showGridlines,
                                                    isDarkPaper = pIsDark,
                                                    modifier = Modifier.matchParentSize(),
                                                )

                                                // Rotated Watermark matching PDF Export (custom color + scale)
                                                if (pSetup.watermarkText.isNotBlank()) {
                                                    val wmBase = if (pIsDark && pSetup.watermarkColorArgb == 0xFF2B579A.toInt()) Color.White else Color(pSetup.watermarkColorArgb)
                                                    val wmColor = wmBase.copy(alpha = pSetup.watermarkOpacity.coerceIn(0.03f, 0.55f))
                                                    Box(modifier = Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = pSetup.watermarkText.uppercase(),
                                                            fontSize = (36f * ptScale * pSetup.watermarkScale.coerceIn(0.5f, 2f)).coerceIn(12f, 96f).sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = wmColor,
                                                            letterSpacing = 4.sp,
                                                            modifier = Modifier.graphicsLayer { rotationZ = pSetup.watermarkAngleDeg },
                                                        )
                                                    }
                                                }

                                                // Proportional-Margin Fixed-Height Content Column (supports Mirror Margins & Odd/Even Headers)
                                                val pLeftDp = (pSetup.effLeftPtForPage(pIdx) * ptScale).dp
                                                val pRightDp = (pSetup.effRightPtForPage(pIdx) * ptScale).dp
                                                val pHdrText = pSetup.headerForPage(pIdx)
                                                val pFtrText = pSetup.footerForPage(pIdx)
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(start = pLeftDp, end = pRightDp, top = mTopDp, bottom = mBottomDp),
                                                ) {
                                                    if (!hideHf && pHdrText.isNotBlank()) {
                                                        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                                                            Text(pHdrText, fontSize = (9.5f * ptScale).coerceIn(7f, 16f).sp, color = pMuted.copy(alpha = 0.8f))
                                                            Spacer(Modifier.height(3.dp))
                                                            HorizontalDivider(thickness = 0.5.dp, color = pMuted.copy(alpha = 0.28f))
                                                        }
                                                    }

                                                    Column(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .fillMaxWidth()
                                                            .clipToBounds(),
                                                    ) {
                                                        slice.fragments.forEach { frag ->
                                                            when (frag) {
                                                                is PageFragment.ParagraphSlice -> {
                                                                    val idx = frag.blockIndex
                                                                    val block = state.document.blocks.getOrNull(idx) as? DocBlock.Paragraph
                                                                    if (block != null) {
                                                                        val isAct = state.activeBlockId == block.id
                                                                        val targetSlice = state.focusSliceTarget
                                                                        val shouldFocusSlice = targetSlice != null &&
                                                                            targetSlice.blockId == block.id &&
                                                                            targetSlice.globalCursorOffset >= frag.startChar &&
                                                                            (targetSlice.globalCursorOffset < frag.endChar || frag.isLastSlice)
                                                                        ParagraphSliceItem(
                                                                            block = block,
                                                                            slice = frag,
                                                                            numberIndex = listNumbers[idx],
                                                                            lineNumber = lineNumbers[idx],
                                                                            showLineNumbers = setup.showLineNumbers,
                                                                            dimmed = state.focusMode && !isAct,
                                                                            inkColor = pInk,
                                                                            mutedInkColor = pMuted,
                                                                            zoomScale = ptScale,
                                                                            matches = state.findMatches,
                                                                            activeMatch = activeMatch,
                                                                            requestFocus = shouldFocusSlice,
                                                                            requestedGlobalCursor = if (shouldFocusSlice) targetSlice?.globalCursorOffset else null,
                                                                            isFirstBlock = idx == 0,
                                                                            onFocusConsumed = viewModel::consumeFocusSliceTarget,
                                                                            onFocused = { sel ->
                                                                                viewModel.setActivePdfPageIndex(pIdx)
                                                                                viewModel.onBlockFocused(block.id, sel)
                                                                            },
                                                                            onSliceTextChange = { text, localSel ->
                                                                                viewModel.onParagraphSliceTextChange(block.id, frag.startChar, frag.endChar, text, localSel)
                                                                            },
                                                                            onMergeWithPrevious = { viewModel.mergeWithPrevious(block.id) },
                                                                            onToggleChecklist = { viewModel.toggleChecklistItem(block.id) },
                                                                            isActive = isAct,
                                                                        )
                                                                    }
                                                                }
                                                                is PageFragment.WholeBlock -> {
                                                                    val idx = frag.blockIndex
                                                                    val block = state.document.blocks.getOrNull(idx)
                                                                    if (block != null) {
                                                                        val isAct = state.activeBlockId == block.id
                                                                        val selectBlk = {
                                                                            viewModel.setActivePdfPageIndex(pIdx)
                                                                            viewModel.onBlockFocused(block.id, TextRange.Zero)
                                                                        }
                                                                        when (block) {
                                                                            is DocBlock.Paragraph -> ParagraphBlockItem(
                                                                                block = block,
                                                                                numberIndex = listNumbers[idx],
                                                                                lineNumber = lineNumbers[idx],
                                                                                showLineNumbers = setup.showLineNumbers,
                                                                                dimmed = state.focusMode && !isAct,
                                                                                inkColor = pInk,
                                                                                mutedInkColor = pMuted,
                                                                                zoomScale = ptScale,
                                                                                matches = state.findMatches,
                                                                                activeMatch = activeMatch,
                                                                                requestFocus = state.focusBlockId == block.id,
                                                                                isFirstBlock = idx == 0,
                                                                                onFocusConsumed = viewModel::consumeFocusRequest,
                                                                                onFocused = { sel ->
                                                                                    viewModel.setActivePdfPageIndex(pIdx)
                                                                                    viewModel.onBlockFocused(block.id, sel)
                                                                                },
                                                                                onTextChange = { text, sel -> viewModel.onParagraphTextChange(block.id, text, sel) },
                                                                                onMergeWithPrevious = { viewModel.mergeWithPrevious(block.id) },
                                                                                onToggleChecklist = { viewModel.toggleChecklistItem(block.id) },
                                                                                isActive = isAct,
                                                                                showFormattingMarks = setup.showFormattingMarks,
                                                                                readOnlyDoc = state.document.markedAsFinal,
                                                                            )
                                                                            is DocBlock.Table -> TableBlockItem(
                                                                                block = block, isActive = isAct, inkColor = pInk, zoomScale = ptScale.coerceIn(0.6f, 1.5f),
                                                                                onSelect = selectBlk,
                                                                                onCellChange = { r, c, t -> viewModel.updateTableCell(block.id, r, c, t) },
                                                                                onAddRow = { viewModel.addTableRow(block.id) },
                                                                                onDuplicateRow = { viewModel.duplicateLastTableRow(block.id) },
                                                                                onAddCol = { viewModel.addTableColumn(block.id) },
                                                                                onRemoveRow = { viewModel.removeTableRow(block.id) },
                                                                                onRemoveCol = { viewModel.removeTableColumn(block.id) },
                                                                                onSortCol = { col, asc -> viewModel.sortTable(block.id, col, asc) },
                                                                                onAddAutoSum = { viewModel.addAutoSumRow(block.id) },
                                                                                onCycleStyle = { viewModel.cycleTableStyle(block.id) },
                                                                                onMoveUp = { viewModel.moveBlockUp(block.id) },
                                                                                onMoveDown = { viewModel.moveBlockDown(block.id) },
                                                                                onDelete = { viewModel.deleteBlock(block.id) },
                                                                                onCycleBorderStyle = { viewModel.cycleTableBorderStyle(block.id) },
                                                                                onSetCellAlign = { r, c, al -> viewModel.setTableCellAlign(block.id, r, c, al) },
                                                                                onCycleCellTint = { r, c -> viewModel.cycleTableCellTint(block.id, r, c) },
                                                                            )
                                                                            is DocBlock.Image -> ImageBlockItem(
                                                                                block = block, isActive = isAct, mutedInkColor = pMuted, onSelect = selectBlk,
                                                                                onWidthChange = { viewModel.updateImageWidth(block.id, it) },
                                                                                onCaptionChange = { viewModel.updateImageCaption(block.id, it) },
                                                                                onAlignChange = { viewModel.updateImageAlign(block.id, it) },
                                                                                onFilterChange = { viewModel.updateImageFilter(block.id, it) },
                                                                                onRotate90 = { viewModel.rotateImage90(block.id) },
                                                                                onToggleBorder = { viewModel.toggleImageBorder(block.id) },
                                                                                onFloatAsOverlay = { viewModel.convertImageBlockToOverlay(block.id) },
                                                                                onDelete = { viewModel.deleteBlock(block.id) },
                                                                                onCrop = { cropBlockTarget = block },
                                                                                figureNumber = state.document.blocks.take(idx + 1).count { it is DocBlock.Image }.coerceAtLeast(1),
                                                                                onFrameStyleChange = { fs -> viewModel.setImageFrameStyle(block.id, fs) },
                                                                                onToggleAutoFigure = { viewModel.toggleImageAutoFigure(block.id) },
                                                                            )
                                                                            is DocBlock.Divider -> DividerBlockItem(block, isAct, pMuted, selectBlk) { viewModel.deleteBlock(block.id) }
                                                                            is DocBlock.PageBreak -> PageBreakBlockItem(isAct, pMuted, selectBlk) { viewModel.deleteBlock(block.id) }
                                                                            is DocBlock.Chart -> ChartBlockItem(block, isAct, pInk, pMuted, selectBlk, { showChartEditor = block }) { viewModel.deleteBlock(block.id) }
                                                                            is DocBlock.Diagram -> DiagramBlockItem(block, isAct, pInk, pMuted, selectBlk, { showDiagramEditor = block }) { viewModel.deleteBlock(block.id) }
                                                                            is DocBlock.Equation -> EquationBlockItem(block, isAct, pInk, pMuted, selectBlk, { showEquationEditor = block }) { viewModel.deleteBlock(block.id) }
                                                                            is DocBlock.CodeBlockQr -> QrBarcodeBlockItem(block, isAct, pMuted, selectBlk) { viewModel.deleteBlock(block.id) }
                                                                            is DocBlock.CoverPage -> CoverPageBlockItem(block, isAct, pInk, pMuted, selectBlk, { showCoverEditor = block }) { viewModel.deleteBlock(block.id) }
                                                                            is DocBlock.TableOfContents -> TocBlockItem(block, state.document.blocks, isAct, pInk, pMuted, viewModel::jumpToBlock, selectBlk) { viewModel.deleteBlock(block.id) }
                                                                            is DocBlock.ListOfFigures -> ListOfFiguresBlockItem(block, state.document.blocks, isAct, pInk, pMuted, viewModel::jumpToBlock, selectBlk) { viewModel.deleteBlock(block.id) }
                                                                            is DocBlock.Bibliography -> BibliographyBlockItem(block, citations, isAct, pInk, pMuted, selectBlk) { viewModel.deleteBlock(block.id) }
                                                                            is DocBlock.SectionBreak -> SectionBreakBlockItem(block, isAct, pMuted, selectBlk) { viewModel.deleteBlock(block.id) }
                                                                            is DocBlock.WordArt -> WordArtBlockItem(block, isAct, ptScale.coerceIn(0.6f, 1.5f), selectBlk, { t -> viewModel.updateWordArtText(block.id, t) }) { viewModel.deleteBlock(block.id) }
                                                                            is DocBlock.FormField -> FormFieldBlockItem(block, isAct, pInk, pMuted, selectBlk, { v -> viewModel.updateFormFieldValue(block.id, v) }) { viewModel.deleteBlock(block.id) }
                                                                            is DocBlock.McqGroup -> McqGroupBlockItem(block, isAct, pInk, pMuted, ptScale.coerceIn(0.6f, 1.5f), selectBlk, { q -> viewModel.updateMcqQuestion(block.id, q) }) { viewModel.deleteBlock(block.id) }
                                                                            is DocBlock.IndexBlock -> IndexBlockItem(block, state.document.blocks, isAct, pInk, pMuted, selectBlk) { viewModel.deleteBlock(block.id) }
                                                                            is DocBlock.CrossRef -> CrossRefBlockItem(block, isAct, viewModel::jumpToBlock, selectBlk) { viewModel.deleteBlock(block.id) }
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }

                                                    if (isLastPage && state.document.footnotes.isNotEmpty()) {
                                                        Column(modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
                                                            HorizontalDivider(thickness = 0.6.dp, color = pMuted.copy(alpha = 0.4f), modifier = Modifier.fillMaxWidth(0.45f))
                                                            Spacer(Modifier.height(4.dp))
                                                            state.document.footnotes.forEach { fn ->
                                                                Text(
                                                                    text = "${if (fn.isEndnote) "[e${fn.index}]" else "[${fn.index}]"} ${fn.text}",
                                                                    fontSize = (9.5f * ptScale).coerceIn(7.5f, 15f).sp,
                                                                    color = pMuted,
                                                                    modifier = Modifier.padding(vertical = 1.dp),
                                                                )
                                                            }
                                                        }
                                                    }

                                                    if (!hideHf && (pFtrText.isNotBlank() || pSetup.showPageNumbers)) {
                                                        val pgLabel = when (pSetup.pageNumberFormat) {
                                                            PageNumberFormat.SIMPLE -> "$pNum"
                                                            PageNumberFormat.PAGE_OF_N -> "$pNum / $totalPagesCount"
                                                            PageNumberFormat.ROMAN -> romanPageLabel(pNum)
                                                        }
                                                        Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                                                            HorizontalDivider(thickness = 0.5.dp, color = pMuted.copy(alpha = 0.28f))
                                                            Spacer(Modifier.height(3.dp))
                                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                                Text(pFtrText, fontSize = (9.5f * ptScale).coerceIn(7f, 15f).sp, color = pMuted.copy(alpha = 0.8f))
                                                                if (pSetup.showPageNumbers) Text(pgLabel, fontSize = (9.5f * ptScale).coerceIn(7f, 15f).sp, color = pMuted.copy(alpha = 0.8f))
                                                            }
                                                        }
                                                    }
                                                }

                                                // Floating Overlays & Direct On-Page Ink Layer — PINNED TO THIS EXACT PAGE!
                                                PageInkAndOverlayLayer(
                                                    pageIndex = pIdx,
                                                    toolMode = state.toolMode,
                                                    inkStrokes = state.document.inkStrokes,
                                                    overlays = state.document.overlays,
                                                    selectedOverlayId = state.selectedOverlayId,
                                                    snapEnabled = setup.snapEnabled,
                                                    marginLeftFrac = mLeftFrac,
                                                    marginRightFrac = mRightFrac,
                                                    activeInkTool = state.activeInkTool,
                                                    activeInkColor = state.activeInkColor,
                                                    activeInkWidth = state.activeInkWidth,
                                                    activeInkOpacity = state.activeInkOpacity,
                                                    onAddStroke = viewModel::addInkStroke,
                                                    onEraseAt = { pt -> viewModel.eraseStrokeAt(pIdx, pt) },
                                                    onSelectOverlay = { id ->
                                                        viewModel.setActivePdfPageIndex(pIdx)
                                                        viewModel.selectOverlay(id)
                                                    },
                                                    onUpdateOverlay = viewModel::updateOverlay,
                                                    modifier = Modifier.matchParentSize(),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Mobile Reflow / Reading Mode (Fast LazyColumn for huge documents)
                    Box(modifier = Modifier.weight(1f).fillMaxWidth().background(pagePaper)) {
                        LazyColumn(
                            state = listState,
                            userScrollEnabled = state.toolMode != EditorToolMode.INK,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                            modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).align(Alignment.TopCenter),
                        ) {
                            itemsIndexed(items = state.document.blocks, key = { _, b -> b.id }) { idx, block ->
                                val isAct = state.activeBlockId == block.id
                                val selectBlk = { viewModel.onBlockFocused(block.id, TextRange.Zero) }
                                when (block) {
                                    is DocBlock.Paragraph -> ParagraphBlockItem(
                                        block = block,
                                        numberIndex = listNumbers[idx],
                                        lineNumber = lineNumbers[idx],
                                        showLineNumbers = setup.showLineNumbers,
                                        dimmed = state.focusMode && !isAct,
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
                                        isActive = isAct,
                                        showFormattingMarks = setup.showFormattingMarks,
                                        readOnlyDoc = state.document.markedAsFinal,
                                    )
                                    is DocBlock.Table -> TableBlockItem(
                                        block = block, isActive = isAct, inkColor = inkColor, zoomScale = state.zoomPercent,
                                        onSelect = selectBlk,
                                        onCellChange = { r, c, t -> viewModel.updateTableCell(block.id, r, c, t) },
                                        onAddRow = { viewModel.addTableRow(block.id) },
                                        onDuplicateRow = { viewModel.duplicateLastTableRow(block.id) },
                                        onAddCol = { viewModel.addTableColumn(block.id) },
                                        onRemoveRow = { viewModel.removeTableRow(block.id) },
                                        onRemoveCol = { viewModel.removeTableColumn(block.id) },
                                        onSortCol = { col, asc -> viewModel.sortTable(block.id, col, asc) },
                                        onAddAutoSum = { viewModel.addAutoSumRow(block.id) },
                                        onCycleStyle = { viewModel.cycleTableStyle(block.id) },
                                        onMoveUp = { viewModel.moveBlockUp(block.id) },
                                        onMoveDown = { viewModel.moveBlockDown(block.id) },
                                        onDelete = { viewModel.deleteBlock(block.id) },
                                        onCycleBorderStyle = { viewModel.cycleTableBorderStyle(block.id) },
                                        onSetCellAlign = { r, c, al -> viewModel.setTableCellAlign(block.id, r, c, al) },
                                        onCycleCellTint = { r, c -> viewModel.cycleTableCellTint(block.id, r, c) },
                                    )
                                    is DocBlock.Image -> ImageBlockItem(
                                        block = block, isActive = isAct, mutedInkColor = mutedInk, onSelect = selectBlk,
                                        onWidthChange = { viewModel.updateImageWidth(block.id, it) },
                                        onCaptionChange = { viewModel.updateImageCaption(block.id, it) },
                                        onAlignChange = { viewModel.updateImageAlign(block.id, it) },
                                        onFilterChange = { viewModel.updateImageFilter(block.id, it) },
                                        onRotate90 = { viewModel.rotateImage90(block.id) },
                                        onToggleBorder = { viewModel.toggleImageBorder(block.id) },
                                        onFloatAsOverlay = { viewModel.convertImageBlockToOverlay(block.id) },
                                        onDelete = { viewModel.deleteBlock(block.id) },
                                        onCrop = { cropBlockTarget = block },
                                        figureNumber = state.document.blocks.take(idx + 1).count { it is DocBlock.Image }.coerceAtLeast(1),
                                        onFrameStyleChange = { fs -> viewModel.setImageFrameStyle(block.id, fs) },
                                        onToggleAutoFigure = { viewModel.toggleImageAutoFigure(block.id) },
                                    )
                                    is DocBlock.Divider -> DividerBlockItem(block, isAct, mutedInk, selectBlk) { viewModel.deleteBlock(block.id) }
                                    is DocBlock.PageBreak -> PageBreakBlockItem(isAct, mutedInk, selectBlk) { viewModel.deleteBlock(block.id) }
                                    is DocBlock.Chart -> ChartBlockItem(block, isAct, inkColor, mutedInk, selectBlk, { showChartEditor = block }) { viewModel.deleteBlock(block.id) }
                                    is DocBlock.Diagram -> DiagramBlockItem(block, isAct, inkColor, mutedInk, selectBlk, { showDiagramEditor = block }) { viewModel.deleteBlock(block.id) }
                                    is DocBlock.Equation -> EquationBlockItem(block, isAct, inkColor, mutedInk, selectBlk, { showEquationEditor = block }) { viewModel.deleteBlock(block.id) }
                                    is DocBlock.CodeBlockQr -> QrBarcodeBlockItem(block, isAct, mutedInk, selectBlk) { viewModel.deleteBlock(block.id) }
                                    is DocBlock.CoverPage -> CoverPageBlockItem(block, isAct, inkColor, mutedInk, selectBlk, { showCoverEditor = block }) { viewModel.deleteBlock(block.id) }
                                    is DocBlock.TableOfContents -> TocBlockItem(block, state.document.blocks, isAct, inkColor, mutedInk, viewModel::jumpToBlock, selectBlk) { viewModel.deleteBlock(block.id) }
                                    is DocBlock.ListOfFigures -> ListOfFiguresBlockItem(block, state.document.blocks, isAct, inkColor, mutedInk, viewModel::jumpToBlock, selectBlk) { viewModel.deleteBlock(block.id) }
                                    is DocBlock.Bibliography -> BibliographyBlockItem(block, citations, isAct, inkColor, mutedInk, selectBlk) { viewModel.deleteBlock(block.id) }
                                    is DocBlock.SectionBreak -> SectionBreakBlockItem(block, isAct, mutedInk, selectBlk) { viewModel.deleteBlock(block.id) }
                                    is DocBlock.WordArt -> WordArtBlockItem(block, isAct, state.zoomPercent, selectBlk, { t -> viewModel.updateWordArtText(block.id, t) }) { viewModel.deleteBlock(block.id) }
                                    is DocBlock.FormField -> FormFieldBlockItem(block, isAct, inkColor, mutedInk, selectBlk, { v -> viewModel.updateFormFieldValue(block.id, v) }) { viewModel.deleteBlock(block.id) }
                                    is DocBlock.McqGroup -> McqGroupBlockItem(block, isAct, inkColor, mutedInk, state.zoomPercent, selectBlk, { q -> viewModel.updateMcqQuestion(block.id, q) }) { viewModel.deleteBlock(block.id) }
                                    is DocBlock.IndexBlock -> IndexBlockItem(block, state.document.blocks, isAct, inkColor, mutedInk, selectBlk) { viewModel.deleteBlock(block.id) }
                                    is DocBlock.CrossRef -> CrossRefBlockItem(block, isAct, viewModel::jumpToBlock, selectBlk) { viewModel.deleteBlock(block.id) }
                                }
                            }
                        }
                    }
                }
            }

            // Isolated Zero-Glitch Bottom Dock (imePadding + navigationBars applied ONCE here!)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .windowInsetsPadding(WindowInsets.navigationBars),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Floating Contextual Mini-Bar for Selected Overlay
                val selectedOverlay = remember(state.document.overlays, state.selectedOverlayId) {
                    state.document.overlays.firstOrNull { it.id == state.selectedOverlayId }
                }
                if (selectedOverlay != null && state.viewMode != EditorViewMode.READING) {
                    OverlayActionMiniBar(
                        item = selectedOverlay,
                        onUpdate = viewModel::updateOverlay,
                        onDuplicate = { viewModel.duplicateOverlay(selectedOverlay.id) },
                        onBringForward = { viewModel.bringOverlayForward(selectedOverlay.id) },
                        onSendBack = { viewModel.sendOverlayBack(selectedOverlay.id) },
                        onCenter = { viewModel.centerOverlay(selectedOverlay.id) },
                        onNudge = { dx, dy -> viewModel.nudgeOverlay(selectedOverlay.id, dx, dy) },
                        onDelete = { viewModel.deleteOverlay(selectedOverlay.id) },
                        onClose = { viewModel.selectOverlay(null) },
                        onCrop = if (selectedOverlay.kind == com.example.data.model.OverlayKind.IMAGE && selectedOverlay.fileName != null) {
                            { cropOverlayTarget = selectedOverlay }
                        } else null,
                        modifier = Modifier.testTag("overlay_action_mini_bar"),
                    )
                }

                // Quick Undo / Redo / Page-Jump / Zoom Floating Pill (unified real page count!)
                if (!state.ribbonExpanded && selectedOverlay == null && state.viewMode != EditorViewMode.READING) {
                    val totalPages = unifiedTotalPages
                    val curPage = (clampedActivePageIdx + 1).coerceIn(1, totalPages)
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        tonalElevation = 3.dp,
                        shadowElevation = 2.dp,
                        modifier = Modifier.padding(bottom = 4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        ) {
                            IconButton(onClick = viewModel::undo, enabled = state.canUndo) {
                                Icon(Icons.AutoMirrored.Outlined.Undo, s.undo, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = viewModel::redo, enabled = state.canRedo) {
                                Icon(Icons.AutoMirrored.Outlined.Redo, s.redo, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { viewModel.jumpToPageNumber((curPage - 1).coerceAtLeast(1), pageSlices) },
                                enabled = curPage > 1,
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Prev page", modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = "$curPage/$totalPages",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (showThumbnailStrip) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (!isPdfMode && state.viewMode == EditorViewMode.PRINT) {
                                            showThumbnailStrip = !showThumbnailStrip
                                        }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("floating_page_counter"),
                            )
                            IconButton(
                                onClick = { viewModel.jumpToPageNumber((curPage + 1).coerceAtMost(totalPages), pageSlices) },
                                enabled = curPage < totalPages,
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Next page", modifier = Modifier.size(18.dp))
                            }
                            TextButton(onClick = { viewModel.setZoom(if (state.zoomPercent != 1f) 1f else 1.25f) }) {
                                Text("${(state.zoomPercent * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Bottom Quick Bar & Elastic 6-Tab Ribbon
                if (state.viewMode != EditorViewMode.READING) {
                    WordRibbonContainer(
                        state = state,
                        themeMode = themeMode,
                        viewModel = viewModel,
                        onPickImage = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onOpenTablePicker = { showTablePicker = true },
                        onOpenDrawing = { showDrawing = true },
                        onOpenShapes = { showShapes = true },
                        onOpenSignatures = { showSignatures = true },
                        onOpenChart = { showNewChart = true },
                        onOpenDiagram = { showNewDiagram = true },
                        onOpenEquation = { showNewEquation = true },
                        onOpenQr = { showQr = true },
                        onOpenCover = { showNewCover = true },
                        onOpenCitations = { showCitations = true },
                        onOpenFootnotes = { showFootnotes = true },
                        onOpenSnippets = { showSnippets = true },
                        onOpenClipboard = { showClipboard = true },
                        onOpenLink = { showLink = true },
                        onOpenSymbols = { showSymbols = true },
                        onOpenHeaderFooter = { showHeaderFooter = true },
                        onOpenCustomLayout = { showCustomLayout = true },
                        onOpenStats = { showStats = true },
                        onOpenComments = { showComments = true },
                        onOpenHistory = { showHistory = true },
                        onOpenOutline = { showOutline = true },
                        onOpenLayers = { showLayers = true },
                        onStartDictation = ::startDictation,
                        onOpenInsertStudio = { showInsertStudio = true },
                        onOpenThemes = { showThemes = true },
                        onOpenWatermark = { showWatermark = true },
                        onOpenDocProperties = { showDocProperties = true },
                        onOpenGoTo = { showGoTo = true },
                        onOpenParaTools = { showParaTools = true },
                        onOpenInspect = { showInspect = true },
                        onOpenReviewingPane = { showReviewingPane = true },
                        onOpenCombineDocs = { showCombineDocs = true },
                        onOpenMailMerge = { showMailMerge = true },
                        onOpenEnvelopes = { showEnvelopes = true },
                        onOpenImmersiveReader = { showImmersiveReader = true },
                        onExportGalleryBatch = { viewModel.exportPagesToGallery(asJpg = false) },
                    )
                } else {
                    Surface(color = extraColors.chromeSurface, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${state.stats.words} words • ${state.stats.readingMinutes} min", style = MaterialTheme.typography.labelMedium)
                            TextButton(onClick = { viewModel.setViewMode(EditorViewMode.PRINT) }) { Text(s.edit) }
                        }
                    }
                }
            }
        }

        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 110.dp))
    }

    if (showLayers) {
        OverlayLayersDialog(
            overlays = state.document.overlays,
            selectedId = state.selectedOverlayId,
            onSelect = { id -> viewModel.selectOverlay(id) },
            onToggleLock = { o -> viewModel.updateOverlay(o.copy(locked = !o.locked)) },
            onBringForward = viewModel::bringOverlayForward,
            onDelete = viewModel::deleteOverlay,
            onDismiss = { showLayers = false },
        )
    }

    cropOverlayTarget?.let { ov ->
        ov.fileName?.let { fn ->
            ImageCropDialog(
                fileName = fn,
                initialRotationDeg = 0f,
                onDismiss = { cropOverlayTarget = null },
                onCropped = { newFile, ratio ->
                    viewModel.updateOverlayCroppedImage(ov.id, newFile, ratio)
                    cropOverlayTarget = null
                },
            )
        }
    }
    cropBlockTarget?.let { img ->
        ImageCropDialog(
            fileName = img.fileName,
            initialRotationDeg = img.rotationDeg.toFloat(),
            onDismiss = { cropBlockTarget = null },
            onCropped = { newFile, _ ->
                viewModel.updateImageBlockCropped(img.id, newFile)
                cropBlockTarget = null
            },
        )
    }
    designEditPageIndex?.let { pgIdx ->
        PageDesignDialog(
            pageIndex = pgIdx,
            totalPages = unifiedTotalPages,
            baseSetup = setup,
            onDismiss = { designEditPageIndex = null },
            onApplyThisPage = { ov -> viewModel.updatePageDesignOverride(pgIdx, ov) },
            onApplyToTargets = { targets, ov -> viewModel.applyPageDesignToTargets(targets, ov) },
            onApplyAllPages = { newBase -> viewModel.applyPageDesignToAll(newBase) },
            onResetToDefault = { viewModel.resetPageDesignOverride(pgIdx) },
        )
    }
    if (showPageManager) {
        PageManagerDialog(
            pageSlices = pageSlices,
            blocks = state.document.blocks,
            setup = setup,
            activePageIndex = clampedActivePageIdx,
            onJumpToPage = { idx -> viewModel.jumpToPageNumber(idx + 1, pageSlices) },
            onAddBlankAfter = { idx -> viewModel.addBlankPageAfter(idx, pageSlices) },
            onDuplicatePage = { idx -> viewModel.duplicatePage(idx, pageSlices) },
            onMovePage = { from, to -> viewModel.movePage(from, to, pageSlices) },
            onDeletePage = { idx -> viewModel.deletePage(idx, pageSlices) },
            onEditPageDesign = { idx -> designEditPageIndex = idx },
            onDismiss = { showPageManager = false },
        )
    }

    // Standard & Pro Dialogs
    if (showTablePicker) TablePickerDialog({ showTablePicker = false }, viewModel::insertTable) { csvPicker.launch(arrayOf("text/csv", "text/comma-separated-values", "*/*")) }
    if (showDrawing) DrawingCanvasDialog({ showDrawing = false }) { bmp, asOverlay -> viewModel.insertDrawingBitmap(bmp, asOverlay) }
    if (showShapes) ShapesAndStampsDialog({ showShapes = false }) { k, t, st, fl -> viewModel.addOverlay(k, t, st, fl) }
    if (showSignatures) SignaturesDialog(signatures, viewModel::insertSavedSignature, viewModel::deleteSignature, viewModel::saveAndInsertSignature) { showSignatures = false }
    if (showNewChart) ChartEditorDialog(null, { showNewChart = false }, viewModel::insertChart)
    showChartEditor?.let { ch -> ChartEditorDialog(ch, { showChartEditor = null }) { t, ti, l, v, leg -> viewModel.updateChart(ch.id, t, ti, l, v, leg) } }
    if (showNewDiagram) DiagramEditorDialog(null, { showNewDiagram = false }, viewModel::insertDiagram)
    showDiagramEditor?.let { dg -> DiagramEditorDialog(dg, { showDiagramEditor = null }) { t, ti, n -> viewModel.updateDiagram(dg.id, t, ti, n) } }
    if (showNewEquation) EquationBuilderDialog(null, { showNewEquation = false }, viewModel::insertEquation)
    showEquationEditor?.let { eq -> EquationBuilderDialog(eq, { showEquationEditor = null }) { f, l -> viewModel.updateEquation(eq.id, f, l) } }
    if (showQr) QrBarcodeDialog({ showQr = false }, viewModel::insertQrBarcode)
    if (showNewCover) CoverPageDialog(null, { showNewCover = false }, viewModel::insertCoverPage)
    showCoverEditor?.let { cv -> CoverPageDialog(cv, { showCoverEditor = null }) { st, ti, sub, au, d -> viewModel.updateCoverPage(cv.id, st, ti, sub, au, d) } }
    if (showCitations) CitationsDialog(citations, viewModel::saveCitation, viewModel::deleteCitation, viewModel::insertInlineCitation, viewModel::insertBibliography) { showCitations = false }
    if (showFootnotes) FootnotesBookmarksDialog(state.document.footnotes, state.document.bookmarks, viewModel::addFootnote, viewModel::deleteFootnote, viewModel::addBookmark, viewModel::deleteBookmark, viewModel::jumpToBlock) { showFootnotes = false }
    if (showSnippets) SnippetsDialog(snippets, viewModel::saveSnippet, viewModel::deleteSnippet, viewModel::insertRawText) { showSnippets = false }
    if (showClipboard) ClipboardHistoryDialog(state.clipboardHistory, viewModel::insertRawText, viewModel::clearClipboardHistory) { showClipboard = false }
    if (showLink) LinkDialog({ showLink = false }, viewModel::setLink)
    if (showSymbols) SymbolsDialog({ showSymbols = false }, viewModel::insertSymbol)
    if (showHeaderFooter) EnhancedHeaderFooterDialog(
        pageSetup = setup,
        docTitle = state.document.title,
        authorName = state.document.metadata.author,
        onDismiss = { showHeaderFooter = false },
    ) { h, f, w, n, diffOddEven, evenH, evenF, mirror ->
        viewModel.updatePageSetup {
            it.copy(
                headerText = h,
                footerText = f,
                watermarkText = w,
                showPageNumbers = n,
                differentOddEvenHeaders = diffOddEven,
                evenHeaderText = evenH,
                evenFooterText = evenF,
                mirrorMargins = mirror,
            )
        }
    }
    if (showInsertStudio) WordInsertStudioDialog(
        docBlocks = state.document.blocks,
        onAddBlankPage = { viewModel.addBlankPageAfter(clampedActivePageIdx, pageSlices) },
        onInsertPageBreak = viewModel::insertPageBreak,
        onInsertSectionBreak = viewModel::insertSectionBreak,
        onInsertWordArtInline = viewModel::insertWordArtInline,
        onInsertWordArtOverlay = viewModel::insertWordArtOverlay,
        onInsertCalloutCard = viewModel::insertCalloutCard,
        onInsertStickerOverlay = viewModel::insertStickerOverlay,
        onInsertReadyBlock = viewModel::insertReadyBlock,
        onInsertFormField = viewModel::insertFormField,
        onInsertMcq = viewModel::insertMcq,
        onInsertCrossRef = viewModel::insertCrossRef,
        onInsertIndexBlock = viewModel::insertIndexBlock,
        onInsertAutoField = viewModel::insertAutoField,
        onDismiss = { showInsertStudio = false },
    )
    if (showThemes) DocumentThemesDialog(
        activeThemeId = setup.themeId,
        onApplyTheme = viewModel::applyDocumentTheme,
        onDismiss = { showThemes = false },
    )
    if (showWatermark) WatermarkGalleryDialog(
        pageSetup = setup,
        onApply = viewModel::updateWatermark,
        onDismiss = { showWatermark = false },
    )
    if (showDocProperties) DocumentPropertiesDialog(
        title = state.document.title,
        metadata = state.document.metadata,
        wordCount = state.stats.words,
        pageCount = unifiedTotalPages,
        onSave = viewModel::updateDocumentMetadata,
        onDismiss = { showDocProperties = false },
    )
    if (showCustomLayout) CustomMarginsBorderDialog(setup, { next -> viewModel.updatePageSetup { next } }) { showCustomLayout = false }
    if (showStats) StatsReviewDialog(state.stats, state.document.wordGoal, state.proofIssues, viewModel::setWordGoal, viewModel::jumpToBlock) { showStats = false }
    if (showComments) CommentsDialog(state.document.comments, viewModel::addComment, viewModel::toggleCommentResolved, viewModel::deleteComment, viewModel::jumpToBlock) { showComments = false }
    if (showHistory) RevisionHistoryDialog(revisions, { viewModel.saveNow(createSnapshotLabel = it) }, viewModel::restoreRevision, viewModel::compareWithRevision) { showHistory = false }
    if (showDiff) DiffCompareDialog(state.diffLines) { showDiff = false }
    if (showOutline) OutlinePaneDialog(state.document.blocks, viewModel::jumpToBlock) { showOutline = false }
    if (showCommands) CommandPaletteDialog(commands) { showCommands = false }
    if (showPinLock) PinLockDialog(
        title = s.lock,
        isRemovingAllowed = !state.document.pinHash.isNullOrBlank(),
        onSubmit = { pin -> viewModel.setDocumentPin(pin); showPinLock = false },
        onRemove = { viewModel.setDocumentPin(null) },
        onDismiss = { showPinLock = false },
    )
    if (showExport) ExportShareDialog(
        onSaveAs = ::launchExport,
        onShare = { fmt -> viewModel.shareDocument(fmt) { intent -> context.startActivity(Intent.createChooser(intent, null)) } },
        onPrint = { viewModel.printCurrentDocument(context) },
        onDismiss = { showExport = false },
    )
    if (showGoTo) GoToDialog(
        doc = state.document,
        totalPages = unifiedTotalPages,
        onGoToPage = { pgIdx -> viewModel.scrollToPage(pgIdx) },
        onGoToBlock = viewModel::jumpToBlock,
        onDismiss = { showGoTo = false },
    )
    if (showParaTools) ParagraphToolsDialog(
        activeBlock = state.activeParagraph,
        showFormattingMarks = setup.showFormattingMarks,
        onToggleFormattingMarks = { viewModel.toggleFormattingMarks(it) },
        onUpdateParagraph = { fn -> viewModel.updateActiveParagraphProps(fn) },
        onToggleDoubleStrike = viewModel::toggleDoubleStrike,
        onToggleCase = viewModel::toggleActiveCase,
        onSortParagraphs = viewModel::sortConsecutiveParagraphs,
        onDuplicateActiveBlock = viewModel::duplicateActiveBlock,
        onPastePlainText = viewModel::pastePlainTextFromClipboard,
        onDismiss = { showParaTools = false },
    )
    if (showInspect) InspectDocumentDialog(
        doc = state.document,
        onClean = viewModel::inspectAndCleanDocument,
        onDismiss = { showInspect = false },
    )
    if (showReviewingPane) ReviewingAndAccessibilityDialog(
        doc = state.document,
        stats = state.stats,
        proofIssues = state.proofIssues,
        onJumpToBlock = viewModel::jumpToBlock,
        onDeleteComment = viewModel::deleteComment,
        onToggleResolveComment = viewModel::toggleCommentResolved,
        onDismiss = { showReviewingPane = false },
    )
    if (showCombineDocs) CombineDocumentsDialog(
        currentDocId = state.document.id,
        documents = allDocuments,
        onCombine = viewModel::combineWithDocument,
        onDismiss = { showCombineDocs = false },
    )
    if (showMailMerge) MailMergeLiteDialog(
        doc = state.document,
        onInsertToken = { token -> viewModel.insertRawText(token) },
        onExportMergedPdf = viewModel::exportMailMergedPdf,
        onDismiss = { showMailMerge = false },
    )
    if (showEnvelopes) EnvelopesAndLabelsDialog(
        onApplyEnvelope = viewModel::applyEnvelopeLayout,
        onInsertLabelSheet = viewModel::insertLabelGrid,
        onDismiss = { showEnvelopes = false },
    )
    if (showImmersiveReader) ImmersiveReaderDialog(
        doc = state.document,
        onDismiss = { showImmersiveReader = false },
    )
}

@Composable
private fun FindReplaceBar(
    findQuery: String,
    replaceQuery: String,
    regex: Boolean,
    matchCase: Boolean,
    wholeWord: Boolean,
    matchLabel: String,
    onFindChange: (String) -> Unit,
    onReplaceChange: (String) -> Unit,
    onToggleRegex: () -> Unit,
    onToggleCase: () -> Unit,
    onToggleWhole: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onReplaceOne: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(value = findQuery, onValueChange = onFindChange, placeholder = { Text("Find", fontSize = 13.sp) }, singleLine = true, modifier = Modifier.weight(1f))
            Text(matchLabel, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 4.dp))
            IconButton(onClick = onPrev) { Icon(Icons.Outlined.KeyboardArrowUp, "Prev") }
            IconButton(onClick = onNext) { Icon(Icons.Outlined.KeyboardArrowDown, "Next") }
            IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, "Close") }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(value = replaceQuery, onValueChange = onReplaceChange, placeholder = { Text("Replace", fontSize = 13.sp) }, singleLine = true, modifier = Modifier.weight(1f))
            TextButton(onClick = onReplaceOne) { Text("1") }
            TextButton(onClick = onReplaceAll) { Text("All") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = regex, onClick = onToggleRegex, label = { Text("Regex", fontSize = 11.sp) })
            FilterChip(selected = matchCase, onClick = onToggleCase, label = { Text("Aa", fontSize = 11.sp) })
            FilterChip(selected = wholeWord, onClick = onToggleWhole, label = { Text("Word", fontSize = 11.sp) })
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
            val h = if (i % 5 == 0) size.height * 0.72f else size.height * 0.36f
            drawLine(tickColor, Offset(x, size.height), Offset(x, size.height - h), 1f)
        }
    }
}

private fun romanPageLabel(n: Int): String {
    val map = listOf(1000 to "m", 900 to "cm", 500 to "d", 400 to "cd", 100 to "c", 90 to "xc", 50 to "l", 40 to "xl", 10 to "x", 9 to "ix", 5 to "v", 4 to "iv", 1 to "i")
    var num = n.coerceAtLeast(1)
    val sb = StringBuilder()
    for ((v, s) in map) {
        while (num >= v) { sb.append(s); num -= v }
    }
    return sb.toString()
}
