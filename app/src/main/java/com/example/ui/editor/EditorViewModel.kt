package com.example.ui.editor

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.ui.text.TextRange
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.WordDocApplication
import com.example.data.io.GalleryExportHelper
import com.example.data.io.PdfExportEngine
import com.example.data.local.AutoRecoverStore
import com.example.data.local.CitationEntity
import com.example.data.local.DocumentEntity
import com.example.data.local.DocumentRepository
import com.example.data.local.ExportFormat
import com.example.data.local.PreferencesManager
import com.example.data.local.RevisionEntity
import com.example.data.local.SignatureEntity
import com.example.data.local.SnippetEntity
import com.example.data.model.AppThemeMode
import com.example.data.model.BookmarkItem
import com.example.data.model.BulletGlyph
import com.example.data.model.ChartSeries
import com.example.data.model.ChartType
import com.example.data.model.CitationStyle
import com.example.data.model.CoverStyle
import com.example.data.model.DiagramType
import com.example.data.model.DiffLine
import com.example.data.model.DividerStyle
import com.example.data.model.DocAlign
import com.example.data.model.DocBlock
import com.example.data.model.DocComment
import com.example.data.model.DocumentStats
import com.example.data.model.EditorToolMode
import com.example.data.model.EditorViewMode
import com.example.data.model.FindMatch
import com.example.data.model.FootnoteItem
import com.example.data.model.ImageFilterMode
import com.example.data.model.InkStroke
import com.example.data.model.InkTool
import com.example.data.model.InlineStyle
import com.example.data.model.ListType
import com.example.data.model.NormalizedPoint
import com.example.data.model.NumberingStyle
import com.example.data.model.OverlayKind
import com.example.data.model.PageOverlayItem
import com.example.data.model.PageSetup
import com.example.data.model.ParagraphBorderStyle
import com.example.data.model.ParagraphKind
import com.example.data.model.PdfPageTransform
import com.example.data.model.ProofIssue
import com.example.data.model.RibbonTab
import com.example.data.model.TableCellData
import com.example.data.model.TableStylePreset
import com.example.data.model.WordDocument
import com.example.data.model.EquationAlign
import com.example.data.model.EquationBoxStyle
import com.example.data.model.OverlayMaskShape
import com.example.data.model.PageNumberAlign
import com.example.data.io.PdfStudioEngine
import com.example.data.local.DocumentSerializer
import org.json.JSONObject
import java.io.File
import com.example.data.util.DetectedMathMatch
import com.example.data.util.DiffAndReadability
import com.example.data.util.ImageHelper
import com.example.data.util.MathAutoDetector
import com.example.data.util.TextMathPart
import com.example.data.util.ProofingEngine
import com.example.data.util.SecurityUtil
import com.example.data.util.TableFormulaEngine
import com.example.ui.i18n.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.hypot

data class EditorUiState(
    val document: WordDocument = WordDocument(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val lastSavedLabel: String = "",
    val activeBlockId: String? = null,
    val activeSelection: TextRange = TextRange.Zero,
    val activeStyle: InlineStyle = InlineStyle(),
    val pendingTypingStyle: InlineStyle? = null,
    val activeParagraph: DocBlock.Paragraph? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val ribbonExpanded: Boolean = false,
    val activeRibbonTab: RibbonTab = RibbonTab.HOME,
    val viewMode: EditorViewMode = EditorViewMode.PRINT,
    val singlePageMode: Boolean = false,
    val zoomPercent: Float = 1f,
    // Dual-layer Ink & Floating Overlays
    val toolMode: EditorToolMode = EditorToolMode.TEXT,
    val activeInkTool: InkTool = InkTool.PEN,
    val activeInkColor: Int = 0xFF1F242D.toInt(),
    val activeInkWidth: Float = 5f,
    val activeInkOpacity: Float = 1f,
    val selectedOverlayId: String? = null,
    val activePdfPageIndex: Int = 0,
    val freeTextMode: Boolean = false,
    val recentFonts: List<String> = listOf("Inter", "Noto Sans Bengali", "Hind Siliguri", "Lora"),
    // Find & Replace Pro
    val findBarVisible: Boolean = false,
    val findQuery: String = "",
    val replaceQuery: String = "",
    val findRegex: Boolean = false,
    val findMatchCase: Boolean = false,
    val findWholeWord: Boolean = false,
    val findMatches: List<FindMatch> = emptyList(),
    val activeMatchIndex: Int = 0,
    // Productivity & Focus
    val formatPainterStyle: InlineStyle? = null,
    val formatPainterLocked: Boolean = false,
    val focusMode: Boolean = false,
    val clipboardHistory: List<String> = emptyList(),
    val pomodoroSecondsLeft: Int = 25 * 60,
    val pomodoroRunning: Boolean = false,
    // Review / Stats / Diff
    val stats: DocumentStats = DocumentStats(),
    val proofIssues: List<ProofIssue> = emptyList(),
    val diffLines: List<DiffLine> = emptyList(),
    val isSpeaking: Boolean = false,
    val ttsSpeed: Float = 1.0f,
    // Full-screen modes
    val showPreviewScreen: Boolean = false,
    val showOrganizerScreen: Boolean = false,
    // Events
    val scrollToBlockEvent: Pair<Long, Int>? = null,
    val focusBlockId: String? = null,
    val focusSliceTarget: FocusSliceTarget? = null,
    val scrollToPageEvent: Pair<Long, Int>? = null,
    val autoRecoverDraft: WordDocument? = null,
    val statusMessage: String? = null,
    // Equation Mode & Smart Auto-Detection
    val equationModeEnabled: Boolean = false,
    val detectedMathSuggestion: MathSuggestion? = null,
    // Studio Pro Tools (Ink snap, Overlay Format Painter, Pinned Formulas, Offline Backups)
    val straightLineSnap: Boolean = false,
    val copiedOverlayStyle: PageOverlayItem? = null,
    val pinnedFormulas: List<String> = emptyList(),
    val backupSnapshots: List<BackupSnapshotInfo> = emptyList(),
)

data class MathSuggestion(
    val blockId: String,
    val match: DetectedMathMatch,
    val sourceText: String,
    val isEmbeddedExtract: Boolean = false,
)

data class FocusSliceTarget(
    val blockId: String,
    val globalCursorOffset: Int,
    val nonce: Long = System.nanoTime(),
)

class EditorViewModel(
    application: Application,
    private val documentId: String,
    private val repository: DocumentRepository,
    private val preferences: PreferencesManager,
) : AndroidViewModel(application), TextToSpeech.OnInitListener {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    val revisions: StateFlow<List<RevisionEntity>> = repository.observeRevisions(documentId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val signatures: StateFlow<List<SignatureEntity>> = repository.signaturesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val snippets: StateFlow<List<SnippetEntity>> = repository.snippetsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val citations: StateFlow<List<CitationEntity>> = repository.citationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allDocuments: StateFlow<List<DocumentEntity>> = repository.documentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val undoStack = ArrayDeque<WordDocument>(40)
    private val redoStack = ArrayDeque<WordDocument>(40)
    private val pieceTables = LinkedHashMap<String, com.example.data.util.PieceTableBuffer>(16, 0.75f, true)
    private var autoSaveJob: Job? = null
    private var autoRecoverJob: Job? = null
    private var statsJob: Job? = null
    private var cursorPageJob: Job? = null
    private var pomodoroJob: Job? = null
    private var lastUndoPushMs = 0L
    private var lastOverlaySelectedAtMs = 0L
    private var autoSaveEnabled = true

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        viewModelScope.launch {
            val prefs = preferences.preferencesFlow.first()
            autoSaveEnabled = prefs.autoSaveEnabled
            val loaded = repository.loadDocument(documentId) ?: WordDocument(id = documentId)
            val recovery = withContext(Dispatchers.IO) {
                AutoRecoverStore.readNewerDraft(getApplication(), documentId, loaded.updatedAt)
            }
            val stats = withContext(Dispatchers.Default) { ProofingEngine.computeStats(loaded) }
            val firstP = loaded.blocks.firstOrNull { it is DocBlock.Paragraph } as? DocBlock.Paragraph
            _uiState.update {
                it.copy(
                    document = loaded,
                    isLoading = false,
                    viewMode = prefs.defaultViewMode,
                    activeBlockId = firstP?.id,
                    activeParagraph = firstP,
                    stats = stats,
                    autoRecoverDraft = recovery,
                    equationModeEnabled = prefs.equationModeEnabled,
                    lastSavedLabel = formatTime(loaded.updatedAt),
                )
            }
            // Pre-warm StaticLayout line-metrics & pagination cache off main thread for instant scrolling & typing
            viewModelScope.launch(Dispatchers.Default) {
                runCatching {
                    paginateBlocks(loaded.blocks, loaded.pageSetup, loaded.footnotes.size, getApplication())
                }
            }
        }
    }

    private fun estimateDocChars(doc: WordDocument): Int {
        var total = 0
        for (b in doc.blocks) {
            total += if (b is DocBlock.Paragraph) b.text.length else 80
            if (total > 220_000) return total
        }
        return total
    }

    private fun maxUndoFor(doc: WordDocument): Int {
        val chars = estimateDocChars(doc)
        return when {
            chars > 350_000 || doc.blocks.size > 2_500 -> 2
            chars > 200_000 || doc.blocks.size > 1_200 -> 3
            chars > 80_000 -> 8
            chars > 30_000 -> 15
            else -> 30
        }
    }

    private fun pushUndoSnapshot(doc: WordDocument, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastUndoPushMs < 550L) return
        lastUndoPushMs = now
        val cap = maxUndoFor(doc)
        while (undoStack.size >= cap && undoStack.isNotEmpty()) undoStack.removeFirst()
        undoStack.addLast(doc)
        redoStack.clear()
    }

    private fun updateDocument(
        recordUndo: Boolean = true,
        forceUndo: Boolean = false,
        transform: (WordDocument) -> WordDocument,
    ) {
        val current = _uiState.value.document
        if (recordUndo) pushUndoSnapshot(current, force = forceUndo)
        val updated = transform(current)
        val activeId = _uiState.value.activeBlockId
        val activeP = updated.blocks.firstOrNull { it.id == activeId } as? DocBlock.Paragraph
        _uiState.update {
            it.copy(
                document = updated,
                activeParagraph = activeP,
                activeStyle = if (activeP != null) {
                    RichTextHelper.effectiveStyleAt(activeP.spans, it.activeSelection)
                } else InlineStyle(),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
        scheduleBackgroundStatsAndSave(updated)
    }

    private fun scheduleBackgroundStatsAndSave(doc: WordDocument) {
        val docChars = estimateDocChars(doc)
        val isHuge = docChars > 60_000
        statsJob?.cancel()
        statsJob = viewModelScope.launch {
            delay(if (isHuge) 900L else 280L)
            val stats = withContext(Dispatchers.Default) { ProofingEngine.computeStats(doc) }
            _uiState.update { it.copy(stats = stats) }
            if (_uiState.value.findBarVisible && _uiState.value.findQuery.isNotEmpty()) {
                recomputeFindMatches()
            }
        }
        autoRecoverJob?.cancel()
        autoRecoverJob = viewModelScope.launch(Dispatchers.IO) {
            delay(if (isHuge) 2600L else 900L)
            AutoRecoverStore.writeDraft(getApplication(), doc.copy(updatedAt = System.currentTimeMillis()))
        }
        if (autoSaveEnabled) {
            autoSaveJob?.cancel()
            autoSaveJob = viewModelScope.launch {
                delay(if (isHuge) 2200L else 750L)
                saveNowInternal(doc)
            }
        }
    }

    fun saveNow(createSnapshotLabel: String? = null) {
        viewModelScope.launch {
            val doc = _uiState.value.document
            saveNowInternal(doc)
            if (createSnapshotLabel != null) {
                repository.createRevisionSnapshot(doc, createSnapshotLabel)
                emitStatus("Saved snapshot")
            } else {
                emitStatus("Saved")
            }
        }
    }

    private suspend fun saveNowInternal(doc: WordDocument) {
        _uiState.update { it.copy(isSaving = true) }
        val entity = repository.saveDocument(doc)
        withContext(Dispatchers.IO) { AutoRecoverStore.clearDraft(getApplication(), doc.id) }
        _uiState.update {
            it.copy(
                isSaving = false,
                lastSavedLabel = formatTime(entity.updatedAt),
            )
        }
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val current = _uiState.value.document
        redoStack.addLast(current)
        val prev = undoStack.removeLast()
        _uiState.update {
            val ap = prev.blocks.firstOrNull { b -> b.id == it.activeBlockId } as? DocBlock.Paragraph
            it.copy(
                document = prev,
                activeParagraph = ap,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
        scheduleBackgroundStatsAndSave(prev)
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val current = _uiState.value.document
        undoStack.addLast(current)
        val next = redoStack.removeLast()
        _uiState.update {
            val ap = next.blocks.firstOrNull { b -> b.id == it.activeBlockId } as? DocBlock.Paragraph
            it.copy(
                document = next,
                activeParagraph = ap,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
        scheduleBackgroundStatsAndSave(next)
    }

    fun renameTitle(newTitle: String) {
        updateDocument(recordUndo = false) { it.copy(title = newTitle) }
    }

    fun onBlockFocused(blockId: String, selection: TextRange) {
        val doc = _uiState.value.document
        val p = doc.blocks.firstOrNull { it.id == blockId } as? DocBlock.Paragraph
        val painter = _uiState.value.formatPainterStyle
        if (painter != null && p != null && selection.start != selection.end) {
            val newSpans = RichTextHelper.applySpanStyle(p.text.length, p.spans, selection) { painter }
            updateDocument(forceUndo = true) { d ->
                d.copy(blocks = d.blocks.map { if (it.id == p.id && it is DocBlock.Paragraph) it.copy(spans = newSpans) else it })
            }
            val updatedP = _uiState.value.document.blocks.firstOrNull { it.id == p.id } as? DocBlock.Paragraph
            _uiState.update {
                it.copy(
                    activeBlockId = blockId,
                    activeSelection = selection,
                    activeParagraph = updatedP,
                    activeStyle = painter,
                    pendingTypingStyle = null,
                    formatPainterStyle = if (it.formatPainterLocked) it.formatPainterStyle else null,
                )
            }
            return
        }
        val prevSel = _uiState.value.activeSelection
        val prevBlock = _uiState.value.activeBlockId
        val cursorMoved = blockId != prevBlock || selection != prevSel
        val protectOverlaySelection = _uiState.value.selectedOverlayId != null &&
            (System.currentTimeMillis() - lastOverlaySelectedAtMs) < 900L
        val sug = if (p != null) buildMathSuggestion(blockId, p.text) else null
        _uiState.update {
            it.copy(
                activeBlockId = blockId,
                activeSelection = selection,
                activeParagraph = p,
                selectedOverlayId = if (protectOverlaySelection) it.selectedOverlayId else null,
                activeStyle = if (p != null) {
                    val base = RichTextHelper.effectiveStyleAt(p.spans, selection)
                    if (!cursorMoved && it.pendingTypingStyle != null) it.pendingTypingStyle else base
                } else InlineStyle(),
                pendingTypingStyle = if (cursorMoved) null else it.pendingTypingStyle,
                detectedMathSuggestion = sug,
            )
        }
    }

    fun onParagraphTextChange(blockId: String, newText: String, newSelection: TextRange) {
        val existingIdx = _uiState.value.document.blocks.indexOfFirst { it.id == blockId }
        if (existingIdx == -1) return
        val existing = _uiState.value.document.blocks[existingIdx] as? DocBlock.Paragraph ?: return
        if (existing.locked) return

        if (newText.length == existing.text.length + 1) {
            val diffIdx = findSingleInsertIndex(existing.text, newText)
            if (diffIdx != -1 && newText[diffIdx] == '\n') {
                if (existing.text.isBlank() && existing.listType != ListType.NONE) {
                    updateDocument(forceUndo = true) { doc ->
                        doc.copy(
                            blocks = doc.blocks.map {
                                if (it.id == blockId && it is DocBlock.Paragraph) {
                                    it.copy(listType = ListType.NONE, indentLevel = 0)
                                } else it
                            }
                        )
                    }
                    return
                }
                // Enter auto-convert: strong LaTeX always converts; simple fractions/powers convert in Equation Mode
                val eqMode = _uiState.value.equationModeEnabled
                val autoMatch = if (existing.text.isNotBlank() && diffIdx >= existing.text.trimEnd().length) {
                    MathAutoDetector.detectEquation(existing.text, strictForAutoEnter = !eqMode)
                } else null
                if (autoMatch != null && (eqMode || autoMatch.isStrongLatex || autoMatch.confidence >= 0.84f) && validateLatexSyntax(autoMatch.formula) == null) {
                    convertParagraphToEquation(blockId, autoMatch, addBlankAfter = true, message = "Converted to equation • Undo to keep as text")
                    return
                }
                splitParagraph(blockId, diffIdx)
                return
            }
        }

        val pastedLen = newText.length - existing.text.length
        if (pastedLen >= 6) {
            val changed = MathAutoDetector.findChangedRange(existing.text, newText)
            if (changed != null && tryAutoExtractMathFromPaste(existing, newText, changed)) {
                return
            }
        }

        if (_uiState.value.equationModeEnabled) {
            val trimmed = newText.trim()
            val closedDisplay = (trimmed.startsWith("$$") && trimmed.endsWith("$$") && trimmed.length > 4) ||
                (trimmed.startsWith("\\[") && trimmed.endsWith("\\]") && trimmed.length > 4)
            if (closedDisplay) {
                val match = MathAutoDetector.detectEquation(trimmed, strictForAutoEnter = false)
                if (match != null && validateLatexSyntax(match.formula) == null) {
                    convertParagraphToEquation(blockId, match, addBlankAfter = true, message = "Equation created • Undo for raw text")
                    return
                }
            }
        }

        var adjustedSpans = RichTextHelper.adjustSpansForTextEdit(existing.text, newText, existing.spans)
        val pendingStyle = _uiState.value.pendingTypingStyle
        if (pendingStyle != null && newText.length > existing.text.length) {
            val addedRange = MathAutoDetector.findChangedRange(existing.text, newText)
            if (addedRange != null && addedRange.last >= addedRange.first) {
                val range = TextRange(
                    addedRange.first.coerceIn(0, newText.length),
                    (addedRange.last + 1).coerceIn(0, newText.length),
                )
                if (range.end > range.start) {
                    adjustedSpans = RichTextHelper.applySpanStyle(newText.length, adjustedSpans, range) { pendingStyle }
                }
            }
        }
        val currentDoc = _uiState.value.document
        pushUndoSnapshot(currentDoc, force = false)
        val updatedDoc = currentDoc.copy(
            blocks = currentDoc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.Paragraph) {
                    b.copy(text = newText, spans = adjustedSpans)
                } else b
            }
        )
        val activeP = updatedDoc.blocks.firstOrNull { it.id == blockId } as? DocBlock.Paragraph
        syncPieceTable(blockId, existing.text, newText)
        _uiState.update {
            it.copy(
                document = updatedDoc,
                activeBlockId = blockId,
                activeParagraph = activeP,
                activeSelection = newSelection,
                activeStyle = it.pendingTypingStyle ?: if (activeP != null) RichTextHelper.effectiveStyleAt(activeP.spans, newSelection) else InlineStyle(),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
        scheduleBackgroundCursorPageAndMath(
            doc = updatedDoc,
            blockId = blockId,
            text = newText,
            cursorOffset = newSelection.end,
            checkPageCross = newText.length > 220 && newText.length > existing.text.length,
        )
        scheduleBackgroundStatsAndSave(updatedDoc)
    }

    private fun splitParagraph(blockId: String, splitAt: Int) {
        val doc = _uiState.value.document
        val idx = doc.blocks.indexOfFirst { it.id == blockId }
        if (idx == -1) return
        val p = doc.blocks[idx] as? DocBlock.Paragraph ?: return
        val safePos = splitAt.coerceIn(0, p.text.length)
        val leftText = p.text.substring(0, safePos)
        val rightText = p.text.substring(safePos)
        val (leftSpans, rightSpans) = RichTextHelper.splitSpans(p.spans, safePos, p.text.length)

        val nextKind = when (p.kind) {
            ParagraphKind.TITLE, ParagraphKind.SUBTITLE,
            ParagraphKind.HEADING_1, ParagraphKind.HEADING_2, ParagraphKind.HEADING_3 -> ParagraphKind.NORMAL
            else -> p.kind
        }
        val newBlock = DocBlock.Paragraph(
            text = rightText,
            spans = rightSpans,
            kind = nextKind,
            align = p.align,
            listType = p.listType,
            bulletGlyph = p.bulletGlyph,
            numberingStyle = p.numberingStyle,
            isChecked = false,
            indentLevel = p.indentLevel,
            firstLineIndentDp = p.firstLineIndentDp,
            lineSpacingMultiplier = p.lineSpacingMultiplier,
            spaceBeforeDp = p.spaceBeforeDp,
            spaceAfterDp = p.spaceAfterDp,
            defaultFontFamily = p.defaultFontFamily,
            defaultFontSizeSp = if (nextKind == p.kind) p.defaultFontSizeSp else nextKind.defaultSizeSp,
        )

        updateDocument(forceUndo = true) { d ->
            val list = d.blocks.toMutableList()
            list[idx] = p.copy(text = leftText, spans = leftSpans)
            list.add(idx + 1, newBlock)
            d.copy(blocks = list)
        }
        _uiState.update {
            it.copy(
                activeBlockId = newBlock.id,
                focusBlockId = newBlock.id,
                activeSelection = TextRange.Zero,
                activeParagraph = newBlock,
            )
        }
    }

    fun mergeWithPrevious(blockId: String) {
        val doc = _uiState.value.document
        val idx = doc.blocks.indexOfFirst { it.id == blockId }
        if (idx <= 0) return
        val curr = doc.blocks[idx] as? DocBlock.Paragraph ?: return
        if (curr.listType != ListType.NONE) {
            updateParagraph { it.copy(listType = ListType.NONE, indentLevel = 0) }
            return
        }
        val prev = doc.blocks[idx - 1]
        if (prev !is DocBlock.Paragraph) {
            updateDocument(forceUndo = true) { d ->
                val list = d.blocks.toMutableList()
                list.removeAt(idx - 1)
                d.copy(blocks = list)
            }
            return
        }
        val offset = prev.text.length
        val shiftedSpans = curr.spans.map { it.copy(start = it.start + offset, end = it.end + offset) }
        val merged = prev.copy(text = prev.text + curr.text, spans = prev.spans + shiftedSpans)
        updateDocument(forceUndo = true) { d ->
            val list = d.blocks.toMutableList()
            list[idx - 1] = merged
            list.removeAt(idx)
            d.copy(blocks = list)
        }
        _uiState.update {
            it.copy(
                activeBlockId = merged.id,
                focusBlockId = merged.id,
                activeSelection = TextRange(offset),
                activeParagraph = merged,
            )
        }
    }

    fun onParagraphSliceTextChange(
        blockId: String,
        sliceStart: Int,
        sliceEnd: Int,
        newSliceText: String,
        localSelection: TextRange,
    ) {
        val doc = _uiState.value.document
        val existing = doc.blocks.firstOrNull { it.id == blockId } as? DocBlock.Paragraph ?: return
        if (existing.locked) return

        val s = sliceStart.coerceIn(0, existing.text.length)
        val e = sliceEnd.coerceIn(s, existing.text.length)
        val oldSlice = existing.text.substring(s, e)
        if (newSliceText == oldSlice) return

        val newFullText = existing.text.replaceRange(s, e, newSliceText)
        val globalCursor = (s + localSelection.end).coerceIn(0, newFullText.length)
        val globalSelection = TextRange(
            (s + localSelection.start).coerceIn(0, newFullText.length),
            globalCursor,
        )

        if (newSliceText.length == oldSlice.length + 1) {
            val diffLocal = findSingleInsertIndex(oldSlice, newSliceText)
            if (diffLocal != -1 && newSliceText[diffLocal] == '\n') {
                val globalSplit = s + diffLocal
                val lineStart = existing.text.lastIndexOf('\n', startIndex = (globalSplit - 1).coerceAtLeast(0)).let { if (it == -1) 0 else it + 1 }
                val lineText = existing.text.substring(lineStart, globalSplit)
                val eqMode = _uiState.value.equationModeEnabled
                val lineMatch = if (lineText.isNotBlank()) {
                    MathAutoDetector.detectEquation(lineText, strictForAutoEnter = !eqMode)
                } else null
                if (lineMatch != null && (eqMode || lineMatch.isStrongLatex || lineMatch.confidence >= 0.84f) && validateLatexSyntax(lineMatch.formula) == null) {
                    replaceRangeWithEquation(existing, lineStart, globalSplit, lineMatch, "Converted to equation • Undo to keep as text")
                    return
                }
                splitParagraph(blockId, globalSplit)
                return
            }
        }

        val pastedLen = newSliceText.length - oldSlice.length
        if (pastedLen >= 6) {
            val changed = MathAutoDetector.findChangedRange(existing.text, newFullText)
            if (changed != null && tryAutoExtractMathFromPaste(existing, newFullText, changed)) {
                return
            }
        }

        var adjustedSpans = RichTextHelper.adjustSpansForTextEdit(existing.text, newFullText, existing.spans)
        val pendingStyle = _uiState.value.pendingTypingStyle
        if (pendingStyle != null && newFullText.length > existing.text.length) {
            val addedRange = MathAutoDetector.findChangedRange(existing.text, newFullText)
            if (addedRange != null && addedRange.last >= addedRange.first) {
                val range = TextRange(
                    addedRange.first.coerceIn(0, newFullText.length),
                    (addedRange.last + 1).coerceIn(0, newFullText.length),
                )
                if (range.end > range.start) {
                    adjustedSpans = RichTextHelper.applySpanStyle(newFullText.length, adjustedSpans, range) { pendingStyle }
                }
            }
        }
        val updatedDoc = doc.copy(
            blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.Paragraph) {
                    b.copy(text = newFullText, spans = adjustedSpans)
                } else b
            }
        )
        pushUndoSnapshot(doc, force = false)
        val activeP = updatedDoc.blocks.firstOrNull { it.id == blockId } as? DocBlock.Paragraph
        syncPieceTable(blockId, existing.text, newFullText)
        _uiState.update {
            it.copy(
                document = updatedDoc,
                activeBlockId = blockId,
                activeParagraph = activeP,
                activeSelection = globalSelection,
                activeStyle = it.pendingTypingStyle ?: if (activeP != null) RichTextHelper.effectiveStyleAt(activeP.spans, globalSelection) else InlineStyle(),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
        scheduleBackgroundCursorPageAndMath(
            doc = updatedDoc,
            blockId = blockId,
            text = newFullText,
            cursorOffset = globalCursor,
            checkPageCross = true,
        )
        scheduleBackgroundStatsAndSave(updatedDoc)
    }

    private fun syncPieceTable(blockId: String, oldText: String, newText: String) {
        val buf = pieceTables.getOrPut(blockId) { com.example.data.util.PieceTableBuffer(oldText) }
        buf.replaceDiff(newText)
        if (pieceTables.size > 24) {
            val oldest = pieceTables.entries.iterator().next().key
            pieceTables.remove(oldest)
        }
    }

    private fun scheduleBackgroundCursorPageAndMath(
        doc: WordDocument,
        blockId: String,
        text: String,
        cursorOffset: Int,
        checkPageCross: Boolean,
    ) {
        cursorPageJob?.cancel()
        cursorPageJob = viewModelScope.launch {
            delay(85L)
            val appCtx = getApplication<android.app.Application>()
            val result = withContext(Dispatchers.Default) {
                val sug = buildMathSuggestion(blockId, text)
                val newPage = if (checkPageCross) {
                    val nextSlices = paginateBlocks(
                        blocks = doc.blocks,
                        setup = doc.pageSetup,
                        footnoteCount = doc.footnotes.size,
                        context = appCtx,
                    )
                    val bIdx = doc.blocks.indexOfFirst { it.id == blockId }
                    if (bIdx >= 0) findPageForParagraphCursor(nextSlices, blockId, bIdx, cursorOffset) else null
                } else null
                sug to newPage
            }
            val (sug, newCursorPage) = result
            val prevPage = _uiState.value.activePdfPageIndex
            val crossedPage = newCursorPage != null && newCursorPage != prevPage
            _uiState.update { st ->
                if (st.activeBlockId != blockId) st else st.copy(
                    detectedMathSuggestion = sug,
                    activePdfPageIndex = newCursorPage ?: st.activePdfPageIndex,
                    focusSliceTarget = if (crossedPage) FocusSliceTarget(blockId, cursorOffset) else st.focusSliceTarget,
                    scrollToPageEvent = if (crossedPage && newCursorPage != null) System.nanoTime() to newCursorPage else st.scrollToPageEvent,
                )
            }
        }
    }

    fun consumeFocusRequest() { _uiState.update { it.copy(focusBlockId = null) } }
    fun consumeFocusSliceTarget() { _uiState.update { it.copy(focusSliceTarget = null) } }
    fun consumeScrollEvent() { _uiState.update { it.copy(scrollToBlockEvent = null) } }
    fun consumeScrollToPageEvent() { _uiState.update { it.copy(scrollToPageEvent = null) } }

    fun scrollToPage(pageIndex: Int) {
        _uiState.update { it.copy(activePdfPageIndex = pageIndex, scrollToPageEvent = System.nanoTime() to pageIndex) }
    }

    // Inline formatting actions
    fun toggleBold() = toggleSpan({ it.bold }) { s, v -> s.copy(bold = v) }
    fun toggleItalic() = toggleSpan({ it.italic }) { s, v -> s.copy(italic = v) }
    fun toggleUnderline() = toggleSpan({ it.underline }) { s, v -> s.copy(underline = v) }
    fun toggleStrikethrough() = toggleSpan({ it.strikethrough }) { s, v -> s.copy(strikethrough = v) }
    fun toggleSuperscript() = toggleSpan({ it.superscript }) { s, v -> s.copy(superscript = v, subscript = false) }
    fun toggleSubscript() = toggleSpan({ it.subscript }) { s, v -> s.copy(subscript = v, superscript = false) }
    fun setTextColor(argb: Int?) = applySpanTransform { it.copy(colorArgb = argb) }
    fun setHighlightColor(argb: Int?) = applySpanTransform { it.copy(highlightArgb = if (argb == 0) null else argb) }
    fun setLetterSpacing(sp: Float?) = applySpanTransform { it.copy(letterSpacingSp = sp) }

    fun setLink(url: String) {
        val clean = url.trim().takeIf { it.isNotEmpty() } ?: return
        applySpanTransform { it.copy(linkUrl = clean, underline = true) }
    }

    fun setFontFamily(font: String) {
        val sel = _uiState.value.activeSelection
        if (sel.start != sel.end) {
            applySpanTransform { it.copy(fontFamily = font) }
        } else {
            updateParagraph { it.copy(defaultFontFamily = font) }
        }
        _uiState.update { st ->
            st.copy(recentFonts = (listOf(font) + st.recentFonts.filterNot { it == font }).take(8))
        }
    }

    fun setFontSize(sizeSp: Float) {
        val clamped = sizeSp.coerceIn(8f, 72f)
        val sel = _uiState.value.activeSelection
        if (sel.start != sel.end) {
            applySpanTransform { it.copy(fontSizeSp = clamped) }
        } else {
            updateParagraph { it.copy(defaultFontSizeSp = clamped) }
        }
    }

    fun changeFontSizeBy(delta: Float) {
        val p = activeParagraphOrFirst() ?: return
        val current = _uiState.value.activeStyle.fontSizeSp ?: p.defaultFontSizeSp
        setFontSize(current + delta)
    }

    fun clearFormatting() {
        val p = activeParagraphOrFirst() ?: return
        val sel = _uiState.value.activeSelection
        if (sel.start != sel.end) {
            val newSpans = RichTextHelper.applySpanStyle(p.text.length, p.spans, sel) { InlineStyle() }
            updateDocument(forceUndo = true) { doc ->
                doc.copy(blocks = doc.blocks.map { if (it.id == p.id && it is DocBlock.Paragraph) it.copy(spans = newSpans) else it })
            }
            _uiState.update { it.copy(activeStyle = InlineStyle(), pendingTypingStyle = null) }
            return
        }
        updateParagraph {
            it.copy(
                spans = emptyList(),
                kind = ParagraphKind.NORMAL,
                align = DocAlign.LEFT,
                listType = ListType.NONE,
                indentLevel = 0,
                firstLineIndentDp = 0f,
                defaultFontSizeSp = 14f,
                shadingColorArgb = null,
                borderStyle = ParagraphBorderStyle.NONE,
                dropCap = false,
            )
        }
        _uiState.update { it.copy(activeStyle = InlineStyle(), pendingTypingStyle = null) }
    }

    fun transformCase(mode: String) {
        val p = activeParagraphOrFirst() ?: return
        val sel = _uiState.value.activeSelection
        val start = minOf(sel.start, sel.end).coerceIn(0, p.text.length)
        val end = maxOf(sel.start, sel.end).coerceIn(start, p.text.length)
        val s = if (start == end) 0 else start
        val e = if (start == end) p.text.length else end
        if (e <= s) return
        val sub = p.text.substring(s, e)
        val converted = when (mode) {
            "UPPER" -> sub.uppercase(Locale.getDefault())
            "lower" -> sub.lowercase(Locale.getDefault())
            "Title" -> sub.split(' ').joinToString(" ") { w ->
                w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            }
            "Sentence" -> sub.lowercase(Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }
            else -> sub
        }
        val newText = p.text.replaceRange(s, e, converted)
        val adjustedSpans = RichTextHelper.adjustSpansForTextEdit(p.text, newText, p.spans)
        updateParagraph { it.copy(text = newText, spans = adjustedSpans) }
        val nextSel = if (start != end) TextRange(s, (s + converted.length).coerceAtMost(newText.length)) else TextRange(newText.length)
        _uiState.update { it.copy(activeSelection = nextSel) }
    }

    fun toggleFormatPainter(lock: Boolean = false) {
        val active = _uiState.value.formatPainterStyle
        if (active != null && _uiState.value.formatPainterLocked == lock) {
            _uiState.update { it.copy(formatPainterStyle = null, formatPainterLocked = false) }
        } else {
            _uiState.update { it.copy(formatPainterStyle = it.activeStyle, formatPainterLocked = lock) }
            emitStatus(if (lock) "Format painter locked" else "Select text to apply style")
        }
    }

    // Paragraph formatting actions
    fun setParagraphKind(kind: ParagraphKind) = updateParagraph {
        it.copy(
            kind = kind,
            defaultFontSizeSp = kind.defaultSizeSp,
            defaultFontFamily = if (kind == ParagraphKind.CODE) "JetBrains Mono" else it.defaultFontFamily,
        )
    }

    fun setAlignment(align: DocAlign) = updateParagraph { it.copy(align = align) }
    fun setListType(listType: ListType) = updateParagraph {
        it.copy(listType = if (it.listType == listType) ListType.NONE else listType)
    }
    fun setBulletGlyph(glyph: BulletGlyph) = updateParagraph {
        it.copy(listType = ListType.BULLET, bulletGlyph = glyph)
    }
    fun setNumberingStyle(style: NumberingStyle) = updateParagraph {
        it.copy(listType = ListType.NUMBERED, numberingStyle = style)
    }
    fun setParagraphBorder(style: ParagraphBorderStyle) = updateParagraph {
        it.copy(borderStyle = style)
    }
    fun toggleDropCap() = updateParagraph { it.copy(dropCap = !it.dropCap) }
    fun setFirstLineIndent(dp: Float) = updateParagraph { it.copy(firstLineIndentDp = dp.coerceIn(0f, 48f)) }
    fun setSpaceBefore(dp: Float) = updateParagraph { it.copy(spaceBeforeDp = dp.coerceIn(0f, 36f)) }
    fun setSpaceAfter(dp: Float) = updateParagraph { it.copy(spaceAfterDp = dp.coerceIn(0f, 36f)) }

    fun toggleChecklistItem(blockId: String) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(
                blocks = doc.blocks.map {
                    if (it.id == blockId && it is DocBlock.Paragraph) it.copy(isChecked = !it.isChecked) else it
                }
            )
        }
    }

    fun changeIndent(delta: Int) = updateParagraph {
        it.copy(indentLevel = (it.indentLevel + delta).coerceIn(0, 6))
    }

    fun setLineSpacing(multiplier: Float) = updateParagraph {
        it.copy(lineSpacingMultiplier = multiplier.coerceIn(1.0f, 2.5f))
    }

    fun setParagraphShading(argb: Int?) = updateParagraph {
        it.copy(shadingColorArgb = if (argb == 0) null else argb)
    }

    // Block ordering
    fun moveBlockUp(blockId: String) {
        updateDocument(forceUndo = true) { doc ->
            val idx = doc.blocks.indexOfFirst { it.id == blockId }
            if (idx <= 0) doc else {
                val list = doc.blocks.toMutableList()
                val item = list.removeAt(idx)
                list.add(idx - 1, item)
                doc.copy(blocks = list)
            }
        }
    }

    fun moveBlockDown(blockId: String) {
        updateDocument(forceUndo = true) { doc ->
            val idx = doc.blocks.indexOfFirst { it.id == blockId }
            if (idx == -1 || idx >= doc.blocks.lastIndex) doc else {
                val list = doc.blocks.toMutableList()
                val item = list.removeAt(idx)
                list.add(idx + 1, item)
                doc.copy(blocks = list)
            }
        }
    }

    fun duplicateBlock(blockId: String) {
        updateDocument(forceUndo = true) { doc ->
            val idx = doc.blocks.indexOfFirst { it.id == blockId }
            if (idx == -1) doc else {
                val b = doc.blocks[idx]
                val copy: DocBlock = when (b) {
                    is DocBlock.Paragraph -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.Table -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.Image -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.Divider -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.PageBreak -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.Chart -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.Diagram -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.Equation -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.CodeBlockQr -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.CoverPage -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.TableOfContents -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.ListOfFigures -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.Bibliography -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.SectionBreak -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.WordArt -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.FormField -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.McqGroup -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.IndexBlock -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.CrossRef -> b.copy(id = UUID.randomUUID().toString())
                }
                val list = doc.blocks.toMutableList()
                list.add(idx + 1, copy)
                doc.copy(blocks = list)
            }
        }
    }

    // Dual-layer: Direct Ink Mode
    fun setToolMode(mode: EditorToolMode) {
        _uiState.update { it.copy(toolMode = mode, freeTextMode = if (mode == EditorToolMode.INK) false else it.freeTextMode, selectedOverlayId = if (mode == EditorToolMode.INK) null else it.selectedOverlayId) }
    }

    fun toggleFreeTextMode() {
        _uiState.update { st ->
            val next = !st.freeTextMode
            st.copy(
                freeTextMode = next,
                toolMode = if (next) EditorToolMode.TEXT else st.toolMode,
                statusMessage = if (next) "Tap anywhere on a page to type" else null,
            )
        }
    }

    /**
     * MS Word-style Click-Anywhere-to-Type: drops a borderless transparent editable
     * Text Box right at the exact tapped coordinate (xFrac, yFrac) on the page.
     */
    fun addFreeTextBoxAt(pageIndex: Int, xFrac: Float, yFrac: Float) {
        val doc = _uiState.value.document
        val maxZ = doc.overlays.maxOfOrNull { it.zIndex } ?: 0
        val wFrac = 0.38f
        val hFrac = 0.085f
        val safeX = xFrac.coerceIn(0.03f, (1f - wFrac - 0.02f).coerceAtLeast(0.05f))
        val safeY = yFrac.coerceIn(0.03f, (1f - hFrac - 0.06f).coerceAtLeast(0.05f))
        val isDarkPaper = doc.pageSetup.effectiveForPage(pageIndex).pageColorArgb?.let {
            (0.299 * android.graphics.Color.red(it) + 0.587 * android.graphics.Color.green(it) + 0.114 * android.graphics.Color.blue(it)) < 128
        } ?: false
        val ink = if (isDarkPaper) 0xFFF1F5F9.toInt() else 0xFF1F242D.toInt()
        val item = PageOverlayItem(
            pageIndex = pageIndex,
            kind = OverlayKind.TEXT_BOX,
            xFrac = safeX,
            yFrac = safeY,
            wFrac = wFrac,
            hFrac = hFrac,
            text = "",
            strokeArgb = 0x00000000,
            fillArgb = 0x00000000,
            textColorArgb = ink,
            strokeWidthDp = 0f,
            zIndex = maxZ + 1,
            aspectLocked = false,
        )
        updateDocument(forceUndo = true) { it.copy(overlays = it.overlays + item) }
        lastOverlaySelectedAtMs = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                selectedOverlayId = item.id,
                activePdfPageIndex = pageIndex,
                freeTextMode = false,
                ribbonExpanded = false,
                focusBlockId = null,
                focusSliceTarget = null,
                statusMessage = "Type anywhere — drag to move",
            )
        }
    }
    fun setActiveInkTool(tool: InkTool) {
        val defaultWidth = when (tool) {
            InkTool.FINE_LINER -> 2.5f
            InkTool.PEN -> 5f
            InkTool.BRUSH -> 12f
            InkTool.HIGHLIGHTER -> 22f
            InkTool.ERASER -> 16f
        }
        _uiState.update { it.copy(activeInkTool = tool, activeInkWidth = defaultWidth, toolMode = EditorToolMode.INK) }
    }
    fun setActiveInkColor(argb: Int) { _uiState.update { it.copy(activeInkColor = argb) } }
    fun setActiveInkWidth(w: Float) { _uiState.update { it.copy(activeInkWidth = w.coerceIn(1.5f, 36f)) } }
    fun setActiveInkOpacity(a: Float) { _uiState.update { it.copy(activeInkOpacity = a.coerceIn(0.15f, 1f)) } }
    fun setActivePdfPageIndex(idx: Int) { _uiState.update { it.copy(activePdfPageIndex = idx.coerceAtLeast(0)) } }

    fun addInkStroke(stroke: InkStroke) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(inkStrokes = doc.inkStrokes + stroke)
        }
    }

    fun undoLastStroke() {
        updateDocument(forceUndo = true) { doc ->
            if (doc.inkStrokes.isEmpty()) doc else doc.copy(inkStrokes = doc.inkStrokes.dropLast(1))
        }
    }

    fun eraseStrokeAt(pageIndex: Int, pt: NormalizedPoint) {
        val threshold = 0.045f
        val curr = _uiState.value.document.inkStrokes
        val filtered = curr.filterNot { stroke ->
            stroke.pageIndex == pageIndex && stroke.points.any { p -> hypot(p.x - pt.x, p.y - pt.y) < threshold }
        }
        if (filtered.size != curr.size) {
            updateDocument(recordUndo = true, forceUndo = false) { it.copy(inkStrokes = filtered) }
        }
    }

    fun clearPageInk(pageIndex: Int) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(inkStrokes = doc.inkStrokes.filterNot { it.pageIndex == pageIndex })
        }
    }

    // Floating Overlays (Shapes, Text Box, Stamps, Signatures, Sticky Notes, Redactions, Images)
    fun addOverlay(
        kind: OverlayKind,
        text: String = "",
        strokeArgb: Int = 0xFF2B579A.toInt(),
        fillArgb: Int = 0x00000000,
        fileName: String? = null,
        pageIndex: Int = _uiState.value.activePdfPageIndex,
    ) {
        val doc = _uiState.value.document
        val maxZ = doc.overlays.maxOfOrNull { it.zIndex } ?: 0
        val setup = doc.pageSetup
        val pageAspect = (setup.effWidthPt().toFloat() / setup.effHeightPt().toFloat().coerceAtLeast(1f)).coerceIn(0.4f, 2.5f)
        val isMedia = kind == OverlayKind.IMAGE || kind == OverlayKind.SIGNATURE
        val imgAspect = if (isMedia && fileName != null) {
            ImageHelper.getImageAspectRatio(getApplication(), fileName)
        } else null

        var wFrac = when (kind) {
            OverlayKind.LINE, OverlayKind.ARROW -> 0.42f
            OverlayKind.STAMP -> 0.36f
            OverlayKind.SIGNATURE -> 0.38f
            OverlayKind.REDACTION -> 0.44f
            OverlayKind.IMAGE -> 0.42f
            else -> 0.34f
        }
        var hFrac = if (imgAspect != null) {
            (wFrac * pageAspect / imgAspect).coerceIn(0.06f, 0.72f)
        } else {
            when (kind) {
                OverlayKind.LINE -> 0.06f
                OverlayKind.ARROW -> 0.08f
                OverlayKind.STAMP -> 0.08f
                OverlayKind.REDACTION -> 0.06f
                OverlayKind.SIGNATURE -> 0.12f
                else -> 0.13f
            }
        }
        // If tall portrait image clamped height, narrow width to stay exact 1:1
        if (imgAspect != null && hFrac >= 0.72f) {
            wFrac = (hFrac * imgAspect / pageAspect).coerceIn(0.12f, 0.85f)
        }

        val item = PageOverlayItem(
            pageIndex = pageIndex,
            kind = kind,
            xFrac = ((1f - wFrac) / 2f).coerceIn(0.05f, 0.65f),
            yFrac = 0.16f,
            wFrac = wFrac,
            hFrac = hFrac,
            text = text,
            strokeArgb = strokeArgb,
            fillArgb = fillArgb,
            fileName = fileName,
            zIndex = maxZ + 1,
            aspectLocked = isMedia,
        )
        updateDocument(forceUndo = true) { it.copy(overlays = it.overlays + item) }
        lastOverlaySelectedAtMs = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                selectedOverlayId = item.id,
                activePdfPageIndex = pageIndex,
                toolMode = EditorToolMode.TEXT,
                ribbonExpanded = false,
                focusBlockId = null,
                focusSliceTarget = null,
            )
        }
    }

    fun updateOverlay(item: PageOverlayItem) {
        if (_uiState.value.selectedOverlayId == item.id) {
            lastOverlaySelectedAtMs = System.currentTimeMillis()
        }
        updateDocument(recordUndo = true, forceUndo = false) { doc ->
            doc.copy(overlays = doc.overlays.map { if (it.id == item.id) item else it })
        }
    }

    fun updateOverlayCroppedImage(id: String, newFileName: String, imgAspectRatio: Float) {
        val setup = _uiState.value.document.pageSetup
        val pageAspect = (setup.effWidthPt().toFloat() / setup.effHeightPt().toFloat().coerceAtLeast(1f)).coerceIn(0.4f, 2.5f)
        updateDocument(forceUndo = true) { doc ->
            doc.copy(overlays = doc.overlays.map { o ->
                if (o.id != id) o else {
                    val cx = o.xFrac + o.wFrac / 2f
                    val cy = o.yFrac + o.hFrac / 2f
                    var nw = o.wFrac
                    var nh = (nw * pageAspect / imgAspectRatio.coerceIn(0.15f, 8f)).coerceIn(0.05f, 0.88f)
                    if (nh >= 0.88f) nw = (nh * imgAspectRatio / pageAspect).coerceIn(0.08f, 0.9f)
                    o.copy(
                        fileName = newFileName,
                        wFrac = nw,
                        hFrac = nh,
                        xFrac = (cx - nw / 2f).coerceIn(0f, (1f - nw).coerceAtLeast(0f)),
                        yFrac = (cy - nh / 2f).coerceIn(0f, (1f - nh).coerceAtLeast(0f)),
                        aspectLocked = true,
                    )
                }
            })
        }
        emitStatus("Image cropped")
    }

    fun updateImageBlockCropped(blockId: String, newFileName: String) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.Image) b.copy(fileName = newFileName, rotationDeg = 0) else b
            })
        }
        emitStatus("Image cropped")
    }

    fun deleteOverlay(id: String) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(overlays = doc.overlays.filterNot { it.id == id })
        }
        _uiState.update { if (it.selectedOverlayId == id) it.copy(selectedOverlayId = null) else it }
    }

    fun selectOverlay(id: String?) {
        if (id != null) lastOverlaySelectedAtMs = System.currentTimeMillis()
        _uiState.update { it.copy(selectedOverlayId = id) }
    }

    fun clearActiveBlock() {
        _uiState.update { it.copy(activeBlockId = null, activeParagraph = null, focusBlockId = null, focusSliceTarget = null) }
    }

    fun bringOverlayForward(id: String) {
        val maxZ = _uiState.value.document.overlays.maxOfOrNull { it.zIndex } ?: 0
        updateDocument(forceUndo = true) { doc ->
            doc.copy(overlays = doc.overlays.map { if (it.id == id) it.copy(zIndex = maxZ + 1) else it })
        }
    }

    fun sendOverlayBack(id: String) {
        val minZ = _uiState.value.document.overlays.minOfOrNull { it.zIndex } ?: 0
        updateDocument(forceUndo = true) { doc ->
            doc.copy(overlays = doc.overlays.map { if (it.id == id) it.copy(zIndex = minZ - 1) else it })
        }
    }

    fun duplicateOverlay(id: String) {
        val src = _uiState.value.document.overlays.firstOrNull { it.id == id } ?: return
        val maxZ = _uiState.value.document.overlays.maxOfOrNull { it.zIndex } ?: 0
        val dup = src.copy(
            id = UUID.randomUUID().toString(),
            xFrac = (src.xFrac + 0.04f).coerceAtMost(0.75f),
            yFrac = (src.yFrac + 0.04f).coerceAtMost(0.8f),
            zIndex = maxZ + 1,
        )
        updateDocument(forceUndo = true) { it.copy(overlays = it.overlays + dup) }
        lastOverlaySelectedAtMs = System.currentTimeMillis()
        _uiState.update { it.copy(selectedOverlayId = dup.id, ribbonExpanded = false) }
    }

    fun nudgeOverlay(id: String, dx: Float, dy: Float) {
        val src = _uiState.value.document.overlays.firstOrNull { it.id == id } ?: return
        if (src.locked) return
        updateOverlay(
            src.copy(
                xFrac = (src.xFrac + dx).coerceIn(0f, (1f - src.wFrac).coerceAtLeast(0f)),
                yFrac = (src.yFrac + dy).coerceIn(0f, (1f - src.hFrac).coerceAtLeast(0f)),
            )
        )
    }

    fun centerOverlay(id: String, horizontal: Boolean = true, vertical: Boolean = true) {
        val src = _uiState.value.document.overlays.firstOrNull { it.id == id } ?: return
        if (src.locked) return
        updateOverlay(
            src.copy(
                xFrac = if (horizontal) ((1f - src.wFrac) / 2f).coerceIn(0f, 1f) else src.xFrac,
                yFrac = if (vertical) ((1f - src.hFrac) / 2f).coerceIn(0f, 1f) else src.yFrac,
            )
        )
    }

    fun toggleParagraphLock(blockId: String) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.Paragraph) b.copy(locked = !b.locked) else b
            })
        }
    }

    fun clearParagraphText(blockId: String) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.Paragraph && !b.locked) b.copy(text = "", spans = emptyList()) else b
            })
        }
    }

    fun jumpToPageNumber(pageNum1Based: Int, pageSlices: List<PageSlice> = emptyList()) {
        val targetPageIdx = (pageNum1Based - 1).coerceAtLeast(0)
        val blocks = _uiState.value.document.blocks
        if (blocks.isEmpty()) return
        val targetBlockIdx = pageSlices.getOrNull(targetPageIdx)?.blockIndices?.firstOrNull()
            ?: run {
                val breaks = blocks.mapIndexedNotNull { idx, b -> if (b is DocBlock.PageBreak) idx else null }
                when {
                    pageNum1Based <= 1 -> 0
                    breaks.isNotEmpty() -> ((breaks.getOrNull(pageNum1Based - 2) ?: breaks.last()) + 1).coerceAtMost(blocks.lastIndex)
                    else -> {
                        val totalPages = _uiState.value.stats.estimatedPages.coerceAtLeast(1)
                        (((pageNum1Based - 1).toFloat() / totalPages) * blocks.lastIndex).toInt().coerceIn(0, blocks.lastIndex)
                    }
                }
            }
        val safeIdx = targetBlockIdx.coerceIn(0, blocks.lastIndex)
        _uiState.update {
            it.copy(
                activePdfPageIndex = targetPageIdx,
                scrollToPageEvent = System.nanoTime() to targetPageIdx,
                scrollToBlockEvent = System.nanoTime() to safeIdx,
                activeBlockId = blocks[safeIdx].id,
            )
        }
    }

    // Multi-Page Management: Add Blank Page, Duplicate, Delete, Reorder
    fun addBlankPageAfter(afterPageIndex: Int, pageSlices: List<PageSlice>) {
        val doc = _uiState.value.document
        val insertAfterBlockIdx = pageSlices.getOrNull(afterPageIndex)?.blockIndices?.lastOrNull() ?: doc.blocks.lastIndex
        val insertPos = (insertAfterBlockIdx + 1).coerceIn(0, doc.blocks.size)
        val brk = DocBlock.PageBreak()
        val blankPara = DocBlock.Paragraph()
        val newPageIndex = (afterPageIndex + 1).coerceAtLeast(0)

        updateDocument(forceUndo = true) { d ->
            val list = d.blocks.toMutableList()
            val prevBlock = list.getOrNull(insertAfterBlockIdx)
            val addBreak = prevBlock != null && prevBlock !is DocBlock.PageBreak && prevBlock !is DocBlock.CoverPage
            if (addBreak) {
                list.add(insertPos, brk)
                list.add(insertPos + 1, blankPara)
            } else {
                list.add(insertPos, blankPara)
            }
            val shiftedOverrides = d.pageSetup.pageDesignOverrides.mapKeys { (k, _) ->
                if (k >= newPageIndex) k + 1 else k
            }
            val shiftedOverlays = d.overlays.map { o -> if (o.pageIndex >= newPageIndex) o.copy(pageIndex = o.pageIndex + 1) else o }
            val shiftedInk = d.inkStrokes.map { st -> if (st.pageIndex >= newPageIndex) st.copy(pageIndex = st.pageIndex + 1) else st }
            d.copy(
                blocks = list,
                pageSetup = d.pageSetup.copy(pageDesignOverrides = shiftedOverrides),
                overlays = shiftedOverlays,
                inkStrokes = shiftedInk,
            )
        }
        _uiState.update {
            it.copy(
                activePdfPageIndex = newPageIndex,
                activeBlockId = blankPara.id,
                focusBlockId = blankPara.id,
                scrollToPageEvent = System.nanoTime() to newPageIndex,
            )
        }
        emitStatus("Blank page added")
    }

    fun duplicatePage(pageIndex: Int, pageSlices: List<PageSlice>) {
        val slice = pageSlices.getOrNull(pageIndex) ?: return
        val doc = _uiState.value.document
        val indices = slice.blockIndices.filter { it in doc.blocks.indices }
        if (indices.isEmpty()) {
            addBlankPageAfter(pageIndex, pageSlices)
            return
        }
        val cloned = indices.mapNotNull { idx ->
            val b = doc.blocks[idx]
            if (b is DocBlock.PageBreak) null
            else cloneDocBlock(b)
        }
        if (cloned.isEmpty()) {
            addBlankPageAfter(pageIndex, pageSlices)
            return
        }
        val insertPos = (indices.last() + 1).coerceIn(0, doc.blocks.size)
        val newPageIndex = pageIndex + 1
        updateDocument(forceUndo = true) { d ->
            val list = d.blocks.toMutableList()
            val prevBlock = list.getOrNull(indices.last())
            val needsBreak = prevBlock != null && prevBlock !is DocBlock.PageBreak
            var cursor = insertPos
            if (needsBreak) {
                list.add(cursor++, DocBlock.PageBreak())
            }
            cloned.forEach { list.add(cursor++, it) }
            val shiftedOverrides = d.pageSetup.pageDesignOverrides.toMutableMap().apply {
                val moved = entries.filter { it.key >= newPageIndex }.associate { (it.key + 1) to it.value }
                keys.removeAll { it >= newPageIndex }
                putAll(moved)
                d.pageSetup.pageDesignOverrides[pageIndex]?.let { put(newPageIndex, it) }
            }
            val shiftedOverlays = d.overlays.map { o -> if (o.pageIndex >= newPageIndex) o.copy(pageIndex = o.pageIndex + 1) else o }
            val shiftedInk = d.inkStrokes.map { st -> if (st.pageIndex >= newPageIndex) st.copy(pageIndex = st.pageIndex + 1) else st }
            d.copy(
                blocks = list,
                pageSetup = d.pageSetup.copy(pageDesignOverrides = shiftedOverrides),
                overlays = shiftedOverlays,
                inkStrokes = shiftedInk,
            )
        }
        _uiState.update {
            it.copy(
                activePdfPageIndex = newPageIndex,
                scrollToPageEvent = System.nanoTime() to newPageIndex,
            )
        }
        emitStatus("Page ${pageIndex + 1} duplicated")
    }

    fun deletePage(pageIndex: Int, pageSlices: List<PageSlice>) {
        if (pageSlices.size <= 1) {
            emitStatus("Cannot delete the only page")
            return
        }
        val slice = pageSlices.getOrNull(pageIndex) ?: return
        val doc = _uiState.value.document

        // Handle deleting a page that contains slices of a long paragraph safely
        val sliceMap = slice.fragments.filterIsInstance<PageFragment.ParagraphSlice>()
        val wholeToRemove = slice.fragments.filterIsInstance<PageFragment.WholeBlock>().map { it.blockIndex }.toSet()

        updateDocument(forceUndo = true) { d ->
            val newBlocks = mutableListOf<DocBlock>()
            d.blocks.forEachIndexed { idx, block ->
                val pSlice = sliceMap.firstOrNull { it.blockIndex == idx }
                when {
                    idx in wholeToRemove -> { /* remove entire block */ }
                    pSlice != null && block is DocBlock.Paragraph -> {
                        val s = pSlice.startChar.coerceIn(0, block.text.length)
                        val e = pSlice.endChar.coerceIn(s, block.text.length)
                        val trimmed = block.text.removeRange(s, e)
                        val adjSpans = RichTextHelper.adjustSpansForTextEdit(block.text, trimmed, block.spans)
                        if (trimmed.isNotEmpty()) {
                            newBlocks.add(block.copy(text = trimmed, spans = adjSpans))
                        }
                    }
                    else -> newBlocks.add(block)
                }
            }
            val cleanedBlocks = if (newBlocks.isEmpty()) listOf(DocBlock.Paragraph()) else newBlocks
            val nextOverrides = d.pageSetup.pageDesignOverrides.entries
                .filter { it.key != pageIndex }
                .associate { (k, v) -> (if (k > pageIndex) k - 1 else k) to v }
            val nextOverlays = d.overlays
                .filterNot { it.pageIndex == pageIndex }
                .map { o -> if (o.pageIndex > pageIndex) o.copy(pageIndex = o.pageIndex - 1) else o }
            val nextInk = d.inkStrokes
                .filterNot { it.pageIndex == pageIndex }
                .map { st -> if (st.pageIndex > pageIndex) st.copy(pageIndex = st.pageIndex - 1) else st }
            d.copy(
                blocks = cleanedBlocks,
                pageSetup = d.pageSetup.copy(pageDesignOverrides = nextOverrides),
                overlays = nextOverlays,
                inkStrokes = nextInk,
            )
        }
        val nextActive = pageIndex.coerceAtMost((pageSlices.size - 2).coerceAtLeast(0))
        _uiState.update {
            it.copy(
                activePdfPageIndex = nextActive,
                scrollToPageEvent = System.nanoTime() to nextActive,
            )
        }
        emitStatus("Page ${pageIndex + 1} deleted")
    }

    fun movePage(fromPageIndex: Int, toPageIndex: Int, pageSlices: List<PageSlice>) {
        if (fromPageIndex == toPageIndex) return
        if (fromPageIndex !in pageSlices.indices || toPageIndex !in pageSlices.indices) return
        val doc = _uiState.value.document
        // Check if any page in the range shares a sliced paragraph; materialize clean per-page groups
        val hasSharedParagraph = pageSlices.any { ps ->
            ps.fragments.any { it is PageFragment.ParagraphSlice }
        }
        val perPageBlocks = pageSlices.map { slice ->
            if (hasSharedParagraph) {
                slice.fragments.mapNotNull { frag ->
                    when (frag) {
                        is PageFragment.WholeBlock -> doc.blocks.getOrNull(frag.blockIndex)
                        is PageFragment.ParagraphSlice -> {
                            val orig = doc.blocks.getOrNull(frag.blockIndex) as? DocBlock.Paragraph ?: return@mapNotNull null
                            val s = frag.startChar.coerceIn(0, orig.text.length)
                            val e = frag.endChar.coerceIn(s, orig.text.length)
                            val subText = orig.text.substring(s, e)
                            val subSpans = orig.spans.mapNotNull { sp ->
                                val ns = maxOf(sp.start, s) - s
                                val ne = minOf(sp.end, e) - s
                                if (ne > ns) sp.copy(start = ns, end = ne) else null
                            }
                            orig.copy(id = UUID.randomUUID().toString(), text = subText, spans = subSpans)
                        }
                    }
                }.filterNot { it is DocBlock.PageBreak }
            } else {
                slice.blockIndices.mapNotNull { doc.blocks.getOrNull(it) }.filterNot { it is DocBlock.PageBreak }
            }
        }.toMutableList()

        val moved = perPageBlocks.removeAt(fromPageIndex)
        perPageBlocks.add(toPageIndex, moved)

        // Rebuild block list separated by explicit page breaks
        val rebuilt = mutableListOf<DocBlock>()
        perPageBlocks.forEachIndexed { idx, group ->
            if (group.isEmpty()) rebuilt.add(DocBlock.Paragraph())
            else rebuilt.addAll(group)
            if (idx < perPageBlocks.lastIndex) {
                rebuilt.add(DocBlock.PageBreak())
            }
        }

        // Remap page indices for designs, overlays, and ink strokes
        val order = pageSlices.indices.toMutableList()
        val movedId = order.removeAt(fromPageIndex)
        order.add(toPageIndex, movedId)
        val oldToNew = order.withIndex().associate { (newIdx, oldIdx) -> oldIdx to newIdx }

        updateDocument(forceUndo = true) { d ->
            val nextOverrides = d.pageSetup.pageDesignOverrides.entries.associate { (k, v) ->
                (oldToNew[k] ?: k) to v
            }
            val nextOverlays = d.overlays.map { o ->
                val ni = oldToNew[o.pageIndex] ?: o.pageIndex
                o.copy(pageIndex = ni)
            }
            val nextInk = d.inkStrokes.map { st ->
                val ni = oldToNew[st.pageIndex] ?: st.pageIndex
                st.copy(pageIndex = ni)
            }
            d.copy(
                blocks = rebuilt,
                pageSetup = d.pageSetup.copy(pageDesignOverrides = nextOverrides),
                overlays = nextOverlays,
                inkStrokes = nextInk,
            )
        }
        _uiState.update {
            it.copy(
                activePdfPageIndex = toPageIndex,
                scrollToPageEvent = System.nanoTime() to toPageIndex,
            )
        }
        emitStatus("Moved page ${fromPageIndex + 1} → ${toPageIndex + 1}")
    }

    private fun cloneDocBlock(b: DocBlock): DocBlock = when (b) {
        is DocBlock.Paragraph -> b.copy(id = UUID.randomUUID().toString())
        is DocBlock.Table -> b.copy(id = UUID.randomUUID().toString())
        is DocBlock.Image -> b.copy(id = UUID.randomUUID().toString())
        is DocBlock.Divider -> b.copy(id = UUID.randomUUID().toString())
        is DocBlock.PageBreak -> b.copy(id = UUID.randomUUID().toString())
        is DocBlock.Chart -> b.copy(id = UUID.randomUUID().toString())
        is DocBlock.Diagram -> b.copy(id = UUID.randomUUID().toString())
        is DocBlock.Equation -> b.copy(id = UUID.randomUUID().toString())
        is DocBlock.CodeBlockQr -> b.copy(id = UUID.randomUUID().toString())
        is DocBlock.CoverPage -> b.copy(id = UUID.randomUUID().toString())
        is DocBlock.TableOfContents -> b.copy(id = UUID.randomUUID().toString())
        is DocBlock.ListOfFigures -> b.copy(id = UUID.randomUUID().toString())
        is DocBlock.Bibliography -> b.copy(id = UUID.randomUUID().toString())
        is DocBlock.SectionBreak -> b.copy(id = UUID.randomUUID().toString())
        is DocBlock.WordArt -> b.copy(id = UUID.randomUUID().toString())
        is DocBlock.FormField -> b.copy(id = UUID.randomUUID().toString())
        is DocBlock.McqGroup -> b.copy(id = UUID.randomUUID().toString())
        is DocBlock.IndexBlock -> b.copy(id = UUID.randomUUID().toString())
        is DocBlock.CrossRef -> b.copy(id = UUID.randomUUID().toString())
    }

    fun convertImageBlockToOverlay(blockId: String) {
        val img = _uiState.value.document.blocks.firstOrNull { it.id == blockId } as? DocBlock.Image ?: return
        val fileName = img.fileName
        val targetPage = _uiState.value.activePdfPageIndex
        deleteBlock(blockId)
        addOverlay(kind = OverlayKind.IMAGE, fileName = fileName, pageIndex = targetPage)
        emitStatus("Converted to overlay")
    }

    // Signatures, Snippets, Citations CRUD
    fun saveAndInsertSignature(label: String, bitmap: Bitmap, asOverlay: Boolean) {
        viewModelScope.launch {
            val fileName = ImageHelper.saveBitmapAsPng(getApplication(), bitmap, "sig")
            repository.saveSignature(label, fileName)
            if (asOverlay) addOverlay(kind = OverlayKind.SIGNATURE, fileName = fileName)
            else insertBlockAfterActive(DocBlock.Image(fileName = fileName, widthFraction = 0.5f, isDrawing = true))
        }
    }

    fun insertSavedSignature(sig: SignatureEntity, asOverlay: Boolean) {
        if (asOverlay) addOverlay(kind = OverlayKind.SIGNATURE, fileName = sig.fileName)
        else insertBlockAfterActive(DocBlock.Image(fileName = sig.fileName, widthFraction = 0.5f, isDrawing = true))
    }

    fun deleteSignature(id: String) { viewModelScope.launch { repository.deleteSignature(id) } }

    fun saveSnippet(title: String, content: String) { viewModelScope.launch { repository.saveSnippet(title, content) } }
    fun deleteSnippet(id: String) { viewModelScope.launch { repository.deleteSnippet(id) } }

    fun saveCitation(author: String, year: String, title: String, source: String, url: String) {
        viewModelScope.launch {
            repository.saveCitation(CitationEntity(UUID.randomUUID().toString(), author.trim(), year.trim(), title.trim(), source.trim(), url.trim()))
        }
    }
    fun deleteCitation(id: String) { viewModelScope.launch { repository.deleteCitation(id) } }
    fun insertInlineCitation(c: CitationEntity, style: CitationStyle) {
        val tag = when (style) {
            CitationStyle.APA -> "(${c.author.substringBefore(' ')}, ${c.year})"
            CitationStyle.MLA -> "(${c.author.substringBefore(' ')})"
            CitationStyle.IEEE -> "[${c.year}]"
        }
        insertTextAtCursor(tag)
    }

    // PDF Organizer transforms & split export
    fun updatePdfTransforms(transforms: List<PdfPageTransform>) {
        updateDocument(forceUndo = true) { it.copy(pdfPageTransforms = transforms) }
        emitStatus("Pages updated")
    }

    fun exportPdfSubset(pageIndices: List<Int>, targetUri: Uri) {
        viewModelScope.launch {
            val ok = repository.exportPdfSubset(_uiState.value.document, pageIndices, targetUri)
            emitStatus(if (ok) "Exported subset PDF" else "Export failed")
        }
    }

    // Insert standard & Pro blocks
    fun insertTable(rows: Int, cols: Int, preset: TableStylePreset = TableStylePreset.BLUE_HEADER) {
        val r = rows.coerceIn(1, 20)
        val c = cols.coerceIn(1, 10)
        val data = List(r) { ri ->
            List(c) { ci -> if (ri == 0) TableCellData("Column ${ci + 1}", bold = true) else TableCellData("") }
        }
        insertBlockAfterActive(DocBlock.Table(rows = data, stylePreset = preset))
    }

    fun importCsvTableFromUri(uri: Uri) {
        viewModelScope.launch {
            val table = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                        TableFormulaEngine.fromCsv(it.bufferedReader(Charsets.UTF_8).readText())
                    }
                }.getOrNull()
            }
            if (table != null) insertBlockAfterActive(table) else emitStatus("CSV failed")
        }
    }

    fun insertImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val fileName = ImageHelper.importImageFromUri(getApplication(), uri)
            if (fileName != null) insertBlockAfterActive(DocBlock.Image(fileName = fileName))
            else emitStatus("Failed to load image")
        }
    }

    fun insertDrawingBitmap(bitmap: Bitmap, asOverlay: Boolean = true) {
        val targetPage = _uiState.value.activePdfPageIndex.coerceAtLeast(0)
        viewModelScope.launch {
            val fileName = ImageHelper.saveBitmapAsPng(getApplication(), bitmap, "draw")
            if (asOverlay) {
                addOverlay(kind = OverlayKind.IMAGE, fileName = fileName, pageIndex = targetPage)
            } else {
                // Keep inline drawing compact so it stays on the current page instead of pushing to a new page
                insertBlockAfterActive(DocBlock.Image(fileName = fileName, widthFraction = 0.62f, isDrawing = true))
            }
        }
    }

    fun insertChart(type: ChartType, title: String, labels: List<String>, values: List<Float>, showLegend: Boolean) {
        insertBlockAfterActive(
            DocBlock.Chart(
                chartType = type,
                title = title.ifBlank { "Chart" },
                labels = labels,
                series = listOf(ChartSeries("Series 1", values, 0xFF2B579A.toInt())),
                showLegend = showLegend,
            )
        )
    }

    fun updateChart(blockId: String, type: ChartType, title: String, labels: List<String>, values: List<Float>, showLegend: Boolean) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.Chart) b.copy(
                    chartType = type,
                    title = title.ifBlank { "Chart" },
                    labels = labels,
                    series = listOf(ChartSeries("Series 1", values, b.series.firstOrNull()?.colorArgb ?: 0xFF2B579A.toInt())),
                    showLegend = showLegend,
                ) else b
            })
        }
    }

    fun insertDiagram(type: DiagramType, title: String, nodes: List<String>) {
        insertBlockAfterActive(DocBlock.Diagram(diagramType = type, title = title.ifBlank { "Diagram" }, nodes = nodes))
    }

    fun updateDiagram(blockId: String, type: DiagramType, title: String, nodes: List<String>) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.Diagram) b.copy(diagramType = type, title = title, nodes = nodes) else b
            })
        }
    }

    private val dismissedMathTexts = mutableMapOf<String, String>()

    fun toggleEquationMode() {
        val next = !_uiState.value.equationModeEnabled
        _uiState.update {
            it.copy(
                equationModeEnabled = next,
                statusMessage = if (next) "Equation Mode ON — math converts automatically" else "Equation Mode OFF",
            )
        }
        viewModelScope.launch { preferences.setEquationModeEnabled(next) }
    }

    private fun convertParagraphToEquation(
        blockId: String,
        match: DetectedMathMatch,
        addBlankAfter: Boolean,
        message: String,
    ) {
        val eqBlock = DocBlock.Equation(
            formula = match.formula,
            label = match.caption,
            boxStyle = EquationBoxStyle.NONE,
            align = EquationAlign.CENTER,
            scale = 1.0f,
            autoWrap = true,
        )
        val blankAfter = if (addBlankAfter) DocBlock.Paragraph(text = "") else null
        updateDocument(forceUndo = true) { doc ->
            val nextBlocks = mutableListOf<DocBlock>()
            for (b in doc.blocks) {
                if (b.id == blockId) {
                    nextBlocks.add(eqBlock)
                    if (blankAfter != null) nextBlocks.add(blankAfter)
                } else nextBlocks.add(b)
            }
            doc.copy(blocks = nextBlocks)
        }
        _uiState.update {
            it.copy(
                activeBlockId = blankAfter?.id ?: eqBlock.id,
                focusBlockId = blankAfter?.id,
                activeParagraph = blankAfter,
                detectedMathSuggestion = null,
                statusMessage = message,
            )
        }
    }

    private fun buildMathSuggestion(blockId: String, text: String): MathSuggestion? {
        if (text.length < 2 || text.length > 8_000) return null
        if (dismissedMathTexts[blockId] == text) return null
        val wholeMatch = if (text.length <= 1600) MathAutoDetector.detectEquation(text, strictForAutoEnter = false) else null
        if (wholeMatch != null) {
            return MathSuggestion(blockId, wholeMatch, text, isEmbeddedExtract = false)
        }
        if (text.contains('\\') || text.contains("$$")) {
            val parts = MathAutoDetector.splitEmbeddedLatexBlocks(text)
            val firstEq = parts.firstOrNull { it.isMath && validateLatexSyntax(it.text) == null }
            if (firstEq != null) {
                return MathSuggestion(
                    blockId = blockId,
                    match = DetectedMathMatch("", firstEq.text, isStrongLatex = true, confidence = 0.96f),
                    sourceText = text,
                    isEmbeddedExtract = true,
                )
            }
        }
        return null
    }

    private fun sliceParagraphKeepingSpans(
        src: DocBlock.Paragraph,
        start: Int,
        end: Int,
        newId: String = UUID.randomUUID().toString(),
    ): DocBlock.Paragraph {
        val safeStart = start.coerceIn(0, src.text.length)
        val safeEnd = end.coerceIn(safeStart, src.text.length)
        val subText = src.text.substring(safeStart, safeEnd)
        val subSpans = src.spans.mapNotNull { sp ->
            val s = maxOf(sp.start, safeStart) - safeStart
            val e = minOf(sp.end, safeEnd) - safeStart
            if (e > s) sp.copy(start = s, end = e) else null
        }
        return src.copy(id = newId, text = subText, spans = subSpans)
    }

    private fun trimBoundaryNewlinesKeepingSpans(p: DocBlock.Paragraph): DocBlock.Paragraph {
        var s = 0
        var e = p.text.length
        while (s < e && (p.text[s] == '\n' || p.text[s] == '\r')) s++
        while (e > s && (p.text[e - 1] == '\n' || p.text[e - 1] == '\r')) e--
        return if (s == 0 && e == p.text.length) p else sliceParagraphKeepingSpans(p, s, e, newId = p.id)
    }

    private fun replaceRangeWithEquation(
        existing: DocBlock.Paragraph,
        rangeStart: Int,
        rangeEnd: Int,
        match: DetectedMathMatch,
        message: String,
    ) {
        val s = rangeStart.coerceIn(0, existing.text.length)
        val e = rangeEnd.coerceIn(s, existing.text.length)
        val eqBlock = DocBlock.Equation(
            formula = match.formula,
            label = match.caption,
            boxStyle = EquationBoxStyle.NONE,
            align = EquationAlign.CENTER,
            scale = 1.0f,
            autoWrap = true,
        )
        val beforeP = trimBoundaryNewlinesKeepingSpans(sliceParagraphKeepingSpans(existing, 0, s, newId = existing.id))
        val afterP = trimBoundaryNewlinesKeepingSpans(sliceParagraphKeepingSpans(existing, e, existing.text.length))
        val replacement = mutableListOf<DocBlock>()
        if (beforeP.text.isNotBlank()) replacement.add(beforeP)
        replacement.add(eqBlock)
        val focusTarget = if (afterP.text.isNotBlank()) afterP else DocBlock.Paragraph(text = "")
        replacement.add(focusTarget)

        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.flatMap { if (it.id == existing.id) replacement else listOf(it) })
        }
        _uiState.update {
            it.copy(
                activeBlockId = focusTarget.id,
                focusBlockId = focusTarget.id,
                activeParagraph = focusTarget,
                activeSelection = TextRange.Zero,
                detectedMathSuggestion = null,
                statusMessage = message,
            )
        }
    }

    private fun tryAutoExtractMathFromPaste(
        existing: DocBlock.Paragraph,
        newFullText: String,
        changedRange: IntRange,
    ): Boolean {
        val pastedStart = changedRange.first.coerceIn(0, newFullText.length)
        val pastedEnd = (changedRange.last + 1).coerceIn(pastedStart, newFullText.length)
        val rawPasted = newFullText.substring(pastedStart, pastedEnd)
        if (rawPasted.length < 6 || rawPasted.length > 30_000) return false

        val normalized = com.example.data.util.AiMathNormalizer.normalizeAiMathText(rawPasted)
        val pasted = normalized.text
        val docDefaultVar = _uiState.value.document.defaultEquationVariant

        val wholePaste = MathAutoDetector.isStrongLatexPaste(pasted)
        val parts = if (wholePaste != null && validateLatexSyntax(wholePaste.formula) == null &&
            com.example.data.util.AiMathNormalizer.isDisplayWorthyMath(wholePaste.formula, pasted.trim().startsWith("$$") || pasted.trim().startsWith("\\["))
        ) {
            listOf(TextMathPart(isMath = true, startIndex = 0, endIndex = pasted.length, text = wholePaste.formula, caption = wholePaste.caption))
        } else {
            val split = MathAutoDetector.splitEmbeddedLatexBlocks(pasted)
            val validMathCount = split.count { it.isMath && validateLatexSyntax(it.text) == null }
            if (validMathCount == 0 && normalized.healedBreaks == 0) return false
            if (validMathCount == 0) return false
            split.map { part ->
                if (part.isMath && validateLatexSyntax(part.text) != null) part.copy(isMath = false) else part
            }
        }

        val beforeRaw = newFullText.substring(0, pastedStart)
        val afterRaw = newFullText.substring(pastedEnd)
        val replacement = mutableListOf<DocBlock>()
        val inlineBuf = StringBuilder(beforeRaw)
        var eqCount = 0
        var inlineCount = 0
        var reusedOrigId = false

        fun flushParagraphBuf() {
            val txt = inlineBuf.toString().trim('\n', '\r')
            inlineBuf.clear()
            if (txt.isNotBlank()) {
                val id = if (!reusedOrigId) { reusedOrigId = true; existing.id } else UUID.randomUUID().toString()
                replacement.add(existing.copy(id = id, text = txt, spans = emptyList()))
            }
        }

        for (part in parts) {
            if (!part.isMath) {
                inlineBuf.append(part.text)
            } else {
                val rawPart = part.text
                val wasExplicitDisplay = part.isExplicitDisplay || rawPart.contains("\\begin{")
                val keepInline = part.isExplicitInline && !wasExplicitDisplay
                val (lead, cleanF, trail) = com.example.data.util.AiMathNormalizer.trimProseFromFormula(rawPart)
                val targetF = cleanF.ifBlank { rawPart.trim() }
                if (!keepInline && com.example.data.util.AiMathNormalizer.isDisplayWorthyMath(targetF, wasExplicitDisplay)) {
                    if (lead.isNotBlank()) inlineBuf.append(lead)
                    flushParagraphBuf()
                    eqCount++
                    replacement.add(
                        DocBlock.Equation(
                            formula = targetF,
                            label = part.caption,
                            boxStyle = EquationBoxStyle.NONE,
                            align = EquationAlign.CENTER,
                            scale = 1.0f,
                            autoWrap = true,
                            variant = docDefaultVar,
                        )
                    )
                    if (trail.isNotBlank()) inlineBuf.append(trail)
                } else {
                    // Keep short/inline math flowing cleanly inside the sentence (ZERO stray '$'!)
                    inlineBuf.append(lead).append('$').append(targetF).append('$').append(trail)
                    inlineCount++
                }
            }
        }

        if (eqCount == 0 && inlineCount == 0) return false
        inlineBuf.append(afterRaw)
        val tailId = if (!reusedOrigId) { reusedOrigId = true; existing.id } else UUID.randomUUID().toString()
        val tailTxt = inlineBuf.toString().trim('\n', '\r')
        val focusTarget = if (tailTxt.isNotBlank()) existing.copy(id = tailId, text = tailTxt, spans = emptyList()) else DocBlock.Paragraph(id = tailId, text = "")
        replacement.add(focusTarget)

        val docBefore = _uiState.value.document
        pushUndoSnapshot(docBefore, force = true)
        val updatedDoc = docBefore.copy(
            blocks = docBefore.blocks.flatMap { b ->
                if (b.id == existing.id) replacement else listOf(b)
            }
        )
        val statusMsg = buildString {
            append("AI Paste healed: ")
            if (inlineCount > 0) append("$inlineCount inline ")
            if (eqCount > 0) append("$eqCount display ")
            if (normalized.healedBreaks > 0) append("(${normalized.healedBreaks} breaks fixed)")
        }.trim()

        _uiState.update {
            it.copy(
                document = updatedDoc,
                activeBlockId = focusTarget.id,
                focusBlockId = focusTarget.id,
                activeParagraph = focusTarget,
                activeSelection = TextRange(focusTarget.text.length),
                detectedMathSuggestion = null,
                statusMessage = statusMsg,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
        scheduleBackgroundStatsAndSave(updatedDoc)
        return true
    }

    private fun extractEmbeddedLatexFromParagraph(blockId: String): Int {
        val doc = _uiState.value.document
        val p = doc.blocks.firstOrNull { it.id == blockId } as? DocBlock.Paragraph ?: return 0
        if (p.locked || p.text.isBlank()) return 0
        val parts = MathAutoDetector.splitEmbeddedLatexBlocks(p.text)
        val validCount = parts.count { it.isMath && validateLatexSyntax(it.text) == null }
        if (validCount == 0) return 0

        val replacement = mutableListOf<DocBlock>()
        var firstCreated = true
        for (part in parts) {
            if (part.isMath && validateLatexSyntax(part.text) == null) {
                replacement.add(
                    DocBlock.Equation(
                        formula = part.text,
                        label = part.caption,
                        boxStyle = EquationBoxStyle.NONE,
                        align = EquationAlign.CENTER,
                        scale = 1.0f,
                        autoWrap = true,
                    )
                )
            } else {
                val id = if (firstCreated) p.id else UUID.randomUUID().toString()
                val sliced = trimBoundaryNewlinesKeepingSpans(sliceParagraphKeepingSpans(p, part.startIndex, part.endIndex, newId = id))
                if (sliced.text.isNotBlank()) {
                    replacement.add(sliced)
                    firstCreated = false
                }
            }
        }
        if (replacement.isEmpty()) return 0
        val focusP = replacement.filterIsInstance<DocBlock.Paragraph>().lastOrNull()
        updateDocument(forceUndo = true) { d ->
            d.copy(blocks = d.blocks.flatMap { if (it.id == blockId) replacement else listOf(it) })
        }
        _uiState.update {
            it.copy(
                activeBlockId = focusP?.id ?: replacement.last().id,
                activeParagraph = focusP,
                activeSelection = TextRange.Zero,
                detectedMathSuggestion = null,
                statusMessage = "Extracted $validCount clean equation(s)",
            )
        }
        return validCount
    }

    fun acceptDetectedMathSuggestion() {
        val sug = _uiState.value.detectedMathSuggestion ?: return
        if (sug.isEmbeddedExtract) {
            extractEmbeddedLatexFromParagraph(sug.blockId)
        } else {
            convertParagraphToEquation(sug.blockId, sug.match, addBlankAfter = true, message = "Converted to clean equation")
        }
    }

    fun dismissDetectedMathSuggestion() {
        val sug = _uiState.value.detectedMathSuggestion ?: return
        dismissedMathTexts[sug.blockId] = sug.sourceText
        _uiState.update { it.copy(detectedMathSuggestion = null) }
    }

    fun convertAllLatexInDocument() {
        val docSnapshot = _uiState.value.document
        viewModelScope.launch {
            emitStatus("Scanning equations…")
            val result = withContext(Dispatchers.Default) {
                com.example.data.util.AiMathNormalizer.repairDocumentAiMath(
                    blocks = docSnapshot.blocks,
                    defaultVariant = docSnapshot.defaultEquationVariant,
                    validateLatex = { validateLatexSyntax(it) },
                )
            }
            if (result.totalFixes > 0) {
                updateDocument(forceUndo = true) { doc ->
                    doc.copy(blocks = result.blocks)
                }
            }
            _uiState.update {
                it.copy(
                    detectedMathSuggestion = null,
                    statusMessage = if (result.totalFixes > 0) {
                        "Cleaned: ${result.inlineWrapped} inline, ${result.displayExtracted} display, ${result.joinedSplits} rejoined"
                    } else "No broken or raw LaTeX found",
                )
            }
        }
    }

    /**
     * Manual AI Text Cleaner: repairs split lines, broken spaces, prose leaks, and inline/display
     * equations in existing documents off the main thread (ANR-safe).
     */
    fun repairAiMathInDocument() {
        convertAllLatexInDocument()
    }

    /**
     * Applies an equation's typography variant and box preset across every equation block and
     * floating equation overlay in the document in one background atomic update.
     */
    fun applyEquationStyleToAll(
        variant: com.example.data.model.EquationVariant,
        boxStyle: EquationBoxStyle,
    ) {
        val docSnapshot = _uiState.value.document
        viewModelScope.launch {
            val (newBlocks, newOverlays, count) = withContext(Dispatchers.Default) {
                var c = 0
                val nb = docSnapshot.blocks.map { b ->
                    if (b is DocBlock.Equation) {
                        c++
                        b.copy(
                            variant = variant,
                            boxStyle = boxStyle,
                            inkColorArgb = if (boxStyle == EquationBoxStyle.DARK_NOTE || variant.isDarkDefault || boxStyle == EquationBoxStyle.SEPIA_BOOK) null else b.inkColorArgb,
                        )
                    } else b
                }
                val ovFill = when (boxStyle) {
                    EquationBoxStyle.DARK_NOTE -> 0xFF101319.toInt()
                    EquationBoxStyle.SEPIA_BOOK -> 0xFFF8F1E1.toInt()
                    EquationBoxStyle.SOFT_CARD -> 0x102B579A
                    EquationBoxStyle.HIGHLIGHT_TINT -> 0x1C2B579A
                    else -> if (variant.isDarkDefault) 0xFF101319.toInt() else 0x00000000
                }
                val ovInk = com.example.ui.editor.resolveEquationInkColor(boxStyle, variant, null)
                val no = docSnapshot.overlays.map { o ->
                    if (o.kind == OverlayKind.EQUATION) {
                        c++
                        o.copy(equationVariant = variant, fillArgb = ovFill, textColorArgb = ovInk)
                    } else o
                }
                Triple(nb, no, c)
            }
            updateDocument(forceUndo = true) { doc ->
                doc.copy(blocks = newBlocks, overlays = newOverlays, defaultEquationVariant = variant)
            }
            emitStatus("Applied ${variant.label} + ${boxStyle.label} to $count equation(s)")
        }
    }

    fun insertEquation(formula: String, label: String) {
        insertEquationBlock(DocBlock.Equation(formula = formula.ifBlank { "E = mc^2" }, label = label))
    }

    fun insertEquationBlock(block: DocBlock.Equation) {
        val withSafe = block.copy(formula = block.formula.ifBlank { "E = mc^2" })
        insertBlockAfterActive(withSafe)
    }

    fun updateEquation(blockId: String, formula: String, label: String) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.Equation) b.copy(formula = formula, label = label) else b
            })
        }
    }

    fun updateEquationBlock(updated: DocBlock.Equation) {
        updateDocument(recordUndo = true, forceUndo = false) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == updated.id && b is DocBlock.Equation) updated else b
            })
        }
    }

    fun duplicateEquation(blockId: String) {
        val src = _uiState.value.document.blocks.firstOrNull { it.id == blockId } as? DocBlock.Equation ?: return
        insertBlockAfterActive(src.copy(id = UUID.randomUUID().toString()))
    }

    fun insertFloatingEquation(
        formula: String,
        inkArgb: Int? = null,
        boxStyle: EquationBoxStyle = EquationBoxStyle.NONE,
    ) {
        val pageIdx = _uiState.value.activePdfPageIndex.coerceAtLeast(0)
        val defVar = _uiState.value.document.defaultEquationVariant
        val fill = when (boxStyle) {
            EquationBoxStyle.DARK_NOTE -> 0xFF101319.toInt()
            EquationBoxStyle.SEPIA_BOOK -> 0xFFF8F1E1.toInt()
            EquationBoxStyle.SOFT_CARD -> 0x102B579A
            EquationBoxStyle.HIGHLIGHT_TINT -> 0x1C2B579A
            else -> if (defVar.isDarkDefault) 0xFF101319.toInt() else 0x00000000
        }
        val strokeW = when (boxStyle) {
            EquationBoxStyle.THIN_BORDER, EquationBoxStyle.HIGHLIGHT_TINT, EquationBoxStyle.DARK_NOTE, EquationBoxStyle.SEPIA_BOOK -> 1f
            else -> 0f
        }
        val item = PageOverlayItem(
            pageIndex = pageIdx,
            kind = OverlayKind.EQUATION,
            xFrac = 0.16f,
            yFrac = 0.24f,
            wFrac = 0.68f,
            hFrac = 0.12f,
            text = formula.ifBlank { "E = mc^2" },
            fillArgb = fill,
            strokeArgb = if (boxStyle == EquationBoxStyle.DARK_NOTE) 0xFF2B3240.toInt() else if (boxStyle == EquationBoxStyle.SEPIA_BOOK) 0xFFD9C7A8.toInt() else 0x802B579A.toInt(),
            strokeWidthDp = strokeW,
            textColorArgb = com.example.ui.editor.resolveEquationInkColor(boxStyle, defVar, inkArgb),
            equationVariant = defVar,
            zIndex = (_uiState.value.document.overlays.maxOfOrNull { it.zIndex } ?: 0) + 1,
        )
        updateDocument(forceUndo = true) { doc -> doc.copy(overlays = doc.overlays + item) }
        _uiState.update { it.copy(activeBlockId = null, selectedOverlayId = item.id, statusMessage = "Drag, resize, or rotate equation on page") }
    }

    fun floatEquationBlock(blockId: String) {
        val src = _uiState.value.document.blocks.firstOrNull { it.id == blockId } as? DocBlock.Equation ?: return
        val fullFormula = if (src.label.isNotBlank()) "${src.label}\n${src.formula}" else src.formula
        deleteBlock(blockId)
        insertFloatingEquation(fullFormula, src.inkColorArgb, src.boxStyle)
    }

    fun pinEquationOverlayToFlow(overlayId: String) {
        val ov = _uiState.value.document.overlays.firstOrNull { it.id == overlayId && it.kind == OverlayKind.EQUATION } ?: return
        val boxStyle = when {
            ov.strokeWidthDp > 0.2f && (ov.fillArgb ushr 24) > 0 -> EquationBoxStyle.HIGHLIGHT_TINT
            ov.strokeWidthDp > 0.2f -> EquationBoxStyle.THIN_BORDER
            (ov.fillArgb ushr 24) > 0 -> EquationBoxStyle.SOFT_CARD
            else -> EquationBoxStyle.NONE
        }
        deleteOverlay(overlayId)
        val eq = DocBlock.Equation(
            formula = ov.text.ifBlank { "E = mc^2" },
            boxStyle = boxStyle,
            align = EquationAlign.CENTER,
            inkColorArgb = ov.textColorArgb,
            autoWrap = true,
        )
        insertEquationBlock(eq)
        _uiState.update { it.copy(selectedOverlayId = null, statusMessage = "Equation pinned back into text flow") }
    }

    fun exportEquationPng(block: DocBlock.Equation, onReady: (java.io.File) -> Unit) {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val file = renderEquationToPngFile(
                context = ctx,
                formula = block.formula,
                label = block.label,
                inkColor = block.inkColorArgb ?: 0xFF1F242D.toInt(),
                boxStyle = block.boxStyle,
                align = block.align,
                scale = block.scale,
                transparentBackground = true,
                variant = block.variant,
            )
            withContext(Dispatchers.Main) {
                if (file != null) onReady(file)
                else _uiState.update { it.copy(statusMessage = "Could not render equation image") }
            }
        }
    }

    fun insertQrBarcode(payload: String, isQr: Boolean, caption: String) {
        insertBlockAfterActive(DocBlock.CodeBlockQr(payload = payload.ifBlank { "WordDoc" }, isQr = isQr, caption = caption))
    }

    fun insertCoverPage(style: CoverStyle, title: String, subtitle: String, author: String, dateText: String) {
        val cover = DocBlock.CoverPage(style = style, title = title, subtitle = subtitle, author = author, dateText = dateText)
        updateDocument(forceUndo = true) { doc ->
            val withoutOld = doc.blocks.filterNot { it is DocBlock.CoverPage }
            doc.copy(blocks = listOf(cover, DocBlock.PageBreak()) + withoutOld)
        }
    }

    fun updateCoverPage(blockId: String, style: CoverStyle, title: String, subtitle: String, author: String, dateText: String) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.CoverPage) b.copy(style = style, title = title, subtitle = subtitle, author = author, dateText = dateText) else b
            })
        }
    }

    fun insertToc() = insertBlockAfterActive(DocBlock.TableOfContents())
    fun insertListOfFigures() = insertBlockAfterActive(DocBlock.ListOfFigures())
    fun insertBibliography(style: CitationStyle) = insertBlockAfterActive(DocBlock.Bibliography(style = style))
    fun insertDivider(style: DividerStyle = DividerStyle.SOLID) = insertBlockAfterActive(DocBlock.Divider(style = style))
    fun insertPageBreak() = insertBlockAfterActive(DocBlock.PageBreak())
    fun insertCallout() = insertBlockAfterActive(DocBlock.Paragraph(text = "", kind = ParagraphKind.CALLOUT, defaultFontSizeSp = 13.5f))
    fun insertQuote() = insertBlockAfterActive(DocBlock.Paragraph(text = "", kind = ParagraphKind.QUOTE, defaultFontSizeSp = 14f))

    fun insertDateStamp() = insertTextAtCursor(SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(Date()))
    fun insertTimeStamp() = insertTextAtCursor(SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date()))
    fun insertSymbol(symbol: String) = insertTextAtCursor(symbol)
    fun insertRawText(snippet: String) = insertTextAtCursor(snippet)

    fun insertTextAtCursor(snippet: String) {
        val p = activeParagraphOrFirst() ?: return
        val sel = _uiState.value.activeSelection
        val start = minOf(sel.start, sel.end).coerceIn(0, p.text.length)
        val end = maxOf(sel.start, sel.end).coerceIn(start, p.text.length)
        val needLeadSpace = start > 0 && !p.text[start - 1].isWhitespace() &&
            snippet.firstOrNull()?.isLetterOrDigit() == true && p.text[start - 1].isLetterOrDigit()
        val needTrailSpace = end < p.text.length && !p.text[end].isWhitespace() &&
            snippet.lastOrNull()?.isLetterOrDigit() == true && p.text[end].isLetterOrDigit()
        val padded = buildString {
            if (needLeadSpace) append(' ')
            append(snippet)
            if (needTrailSpace) append(' ')
        }
        val updated = p.text.replaceRange(start, end, padded)
        onParagraphTextChange(p.id, updated, TextRange(start + padded.length))
    }

    private fun insertBlockAfterActive(block: DocBlock) {
        val stateNow = _uiState.value
        val docNow = stateNow.document
        val activeId = stateNow.activeBlockId
        val sel = stateNow.activeSelection

        val pages = paginateBlocks(
            blocks = docNow.blocks,
            setup = docNow.pageSetup,
            footnoteCount = docNow.footnotes.size,
            context = getApplication(),
        )
        val viewedPageIdx = stateNow.activePdfPageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        val viewedPageBlockIndices = pages.getOrNull(viewedPageIdx)?.blockIndices?.toSet().orEmpty()

        var targetIdx = if (activeId != null) docNow.blocks.indexOfFirst { it.id == activeId } else -1
        var splitCursor: Int? = null
        // Always anchor to the currently visible page if the active cursor is null or on a different scrolled page
        val activeOnViewedPage = targetIdx >= 0 && (viewedPageBlockIndices.isEmpty() || targetIdx in viewedPageBlockIndices)
        if (activeOnViewedPage) {
            val tgt = docNow.blocks[targetIdx]
            if (tgt is DocBlock.Paragraph && tgt.text.isNotEmpty()) {
                splitCursor = maxOf(sel.start, sel.end).coerceIn(0, tgt.text.length)
            }
        } else {
            val lastFrag = pages.getOrNull(viewedPageIdx)?.fragments?.lastOrNull()
            if (lastFrag != null) {
                val fragBlockIdx = when (lastFrag) {
                    is PageFragment.WholeBlock -> lastFrag.blockIndex
                    is PageFragment.ParagraphSlice -> lastFrag.blockIndex
                }
                targetIdx = fragBlockIdx.coerceIn(0, docNow.blocks.lastIndex)
                if (lastFrag is PageFragment.ParagraphSlice) {
                    val p = docNow.blocks.getOrNull(targetIdx) as? DocBlock.Paragraph
                    if (p != null && lastFrag.endChar < p.text.length) {
                        splitCursor = lastFrag.endChar.coerceIn(0, p.text.length)
                    }
                }
            } else {
                targetIdx = docNow.blocks.lastIndex
            }
        }

        var nextActiveBlock: DocBlock = block
        var focusParagraphId: String? = if (block is DocBlock.Paragraph) block.id else null

        updateDocument(forceUndo = true) { doc ->
            val list = doc.blocks.toMutableList()
            val idx = targetIdx.coerceIn(0, (list.size - 1).coerceAtLeast(0))
            if (list.isEmpty()) {
                list.add(block)
                if (block !is DocBlock.Paragraph) {
                    val tp = DocBlock.Paragraph()
                    list.add(tp)
                    nextActiveBlock = tp
                }
                return@updateDocument doc.copy(blocks = list)
            }

            val target = list[idx]
            val cursor = splitCursor
            if (target is DocBlock.Paragraph && cursor != null && target.text.isNotEmpty()) {
                when {
                    cursor == 0 -> {
                        list.add(idx, block)
                        if (block is DocBlock.Paragraph) {
                            nextActiveBlock = block
                            focusParagraphId = block.id
                        } else {
                            nextActiveBlock = target
                        }
                    }
                    cursor in 1 until target.text.length -> {
                        val (leftSpans, rightSpans) = RichTextHelper.splitSpans(target.spans, cursor, target.text.length)
                        val left = target.copy(text = target.text.substring(0, cursor), spans = leftSpans)
                        val right = target.copy(
                            id = UUID.randomUUID().toString(),
                            text = target.text.substring(cursor),
                            spans = rightSpans,
                        )
                        list[idx] = left
                        list.add(idx + 1, block)
                        list.add(idx + 2, right)
                        if (block is DocBlock.Paragraph) {
                            nextActiveBlock = block
                            focusParagraphId = block.id
                        } else {
                            nextActiveBlock = right
                        }
                    }
                    else -> {
                        list.add(idx + 1, block)
                        if (block !is DocBlock.Paragraph) {
                            val tp = DocBlock.Paragraph()
                            list.add(idx + 2, tp)
                            nextActiveBlock = tp
                        }
                    }
                }
            } else {
                list.add(idx + 1, block)
                if (block !is DocBlock.Paragraph) {
                    val tp = DocBlock.Paragraph()
                    list.add(idx + 2, tp)
                    nextActiveBlock = tp
                }
            }
            doc.copy(blocks = list)
        }

        val updatedDoc = _uiState.value.document
        val insertedIdx = updatedDoc.blocks.indexOfFirst { it.id == block.id }
        val landedPage = if (insertedIdx >= 0) {
            val pages = paginateBlocks(
                blocks = updatedDoc.blocks,
                setup = updatedDoc.pageSetup,
                footnoteCount = updatedDoc.footnotes.size,
                context = getApplication(),
            )
            pages.indexOfFirst { pg ->
                pg.fragments.any { frag ->
                    val fi = when (frag) {
                        is PageFragment.WholeBlock -> frag.blockIndex
                        is PageFragment.ParagraphSlice -> frag.blockIndex
                    }
                    fi == insertedIdx
                }
            }.takeIf { it >= 0 }
        } else null

        _uiState.update {
            it.copy(
                activeBlockId = nextActiveBlock.id,
                activeParagraph = nextActiveBlock as? DocBlock.Paragraph,
                activeSelection = TextRange.Zero,
                focusBlockId = focusParagraphId ?: it.focusBlockId,
                activePdfPageIndex = landedPage ?: it.activePdfPageIndex,
                ribbonExpanded = false,
                selectedOverlayId = null,
            )
        }
    }

    // Footnotes, Endnotes, Bookmarks
    fun addFootnote(text: String, isEndnote: Boolean) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val nextIdx = _uiState.value.document.footnotes.count { it.isEndnote == isEndnote } + 1
        updateDocument(forceUndo = true) { doc ->
            doc.copy(footnotes = doc.footnotes + FootnoteItem(index = nextIdx, text = clean, isEndnote = isEndnote))
        }
        val marker = if (isEndnote) "[e$nextIdx]" else "[$nextIdx]"
        insertTextAtCursor(marker)
    }

    fun deleteFootnote(id: String) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(footnotes = doc.footnotes.filterNot { it.id == id })
        }
    }

    fun addBookmark(label: String) {
        val clean = label.trim()
        if (clean.isEmpty()) return
        val blockId = _uiState.value.activeBlockId ?: _uiState.value.document.blocks.firstOrNull()?.id ?: return
        updateDocument(forceUndo = true) { doc ->
            doc.copy(bookmarks = doc.bookmarks + BookmarkItem(label = clean, blockId = blockId))
        }
    }

    fun deleteBookmark(id: String) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(bookmarks = doc.bookmarks.filterNot { it.id == id })
        }
    }

    // Table editing & Pro actions
    fun updateTableCell(blockId: String, rowIdx: Int, colIdx: Int, newText: String) {
        updateDocument(recordUndo = true, forceUndo = false) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.Table) {
                    val rows = b.rows.mapIndexed { r, row ->
                        if (r == rowIdx) row.mapIndexed { c, cell -> if (c == colIdx) cell.copy(text = newText) else cell } else row
                    }
                    b.copy(rows = rows)
                } else b
            })
        }
    }

    fun addTableRow(blockId: String) = updateTable(blockId) { b ->
        val cols = b.rows.firstOrNull()?.size ?: 2
        b.copy(rows = b.rows + listOf(List(cols) { TableCellData() }))
    }
    fun duplicateLastTableRow(blockId: String) = updateTable(blockId) { b ->
        val last = b.rows.lastOrNull() ?: return@updateTable b
        b.copy(rows = b.rows + listOf(last.map { it.copy() }))
    }
    fun addTableColumn(blockId: String) = updateTable(blockId) { b ->
        b.copy(rows = b.rows.mapIndexed { r, row -> row + TableCellData(if (r == 0 && b.hasHeaderRow) "Column" else "") })
    }
    fun removeTableRow(blockId: String) = updateTable(blockId) { b ->
        if (b.rows.size > 1) b.copy(rows = b.rows.dropLast(1)) else b
    }
    fun removeTableColumn(blockId: String) = updateTable(blockId) { b ->
        if ((b.rows.firstOrNull()?.size ?: 0) > 1) b.copy(rows = b.rows.map { it.dropLast(1) }) else b
    }
    fun sortTable(blockId: String, colIdx: Int, ascending: Boolean) = updateTable(blockId) {
        TableFormulaEngine.sortRows(it, colIdx, ascending)
    }
    fun addAutoSumRow(blockId: String) = updateTable(blockId) { TableFormulaEngine.addAutoSumRow(it) }
    fun cycleTableStyle(blockId: String) = updateTable(blockId) { b ->
        val all = TableStylePreset.entries
        b.copy(stylePreset = all[(all.indexOf(b.stylePreset) + 1) % all.size])
    }
    fun tintTableCell(blockId: String, rowIdx: Int, colIdx: Int, argb: Int?) = updateTable(blockId) { b ->
        b.copy(rows = b.rows.mapIndexed { r, row ->
            if (r == rowIdx) row.mapIndexed { c, cell -> if (c == colIdx) cell.copy(bgColorArgb = argb) else cell } else row
        })
    }

    private fun updateTable(blockId: String, transform: (DocBlock.Table) -> DocBlock.Table) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { b -> if (b.id == blockId && b is DocBlock.Table) transform(b) else b })
        }
    }

    fun cycleTableBorderStyle(blockId: String) = updateTable(blockId) { b ->
        val all = com.example.data.model.TableBorderStyle.entries
        b.copy(borderStyle = all[(all.indexOf(b.borderStyle) + 1) % all.size])
    }
    fun setTableCellAlign(blockId: String, rowIdx: Int, colIdx: Int, align: DocAlign) = updateTable(blockId) { b ->
        b.copy(rows = b.rows.mapIndexed { r, row ->
            if (r == rowIdx) row.mapIndexed { c, cell -> if (c == colIdx) cell.copy(align = align) else cell } else row
        })
    }
    fun cycleTableCellTint(blockId: String, rowIdx: Int, colIdx: Int) {
        val tints = listOf<Int?>(null, 0xFFEFF6FF.toInt(), 0xFFECFDF5.toInt(), 0xFFFEF9C3.toInt(), 0xFFFEE2E2.toInt(), 0xFFF3E8FF.toInt())
        updateTable(blockId) { b ->
            b.copy(rows = b.rows.mapIndexed { r, row ->
                if (r == rowIdx) row.mapIndexed { c, cell ->
                    if (c == colIdx) {
                        val next = tints[(tints.indexOf(cell.bgColorArgb) + 1) % tints.size]
                        cell.copy(bgColorArgb = next)
                    } else cell
                } else row
            })
        }
    }

    // Word Insert Studio, Themes, Watermark & Metadata Parity Actions
    fun insertSectionBreak(label: String, orientationOverride: com.example.data.model.PageOrientation?, columnsOverride: Int?) =
        insertBlockAfterActive(DocBlock.SectionBreak(label = label, orientationOverride = orientationOverride, columnsOverride = columnsOverride))

    fun insertWordArtInline(text: String, style: com.example.data.model.WordArtStyle) =
        insertBlockAfterActive(DocBlock.WordArt(text = text.ifBlank { "WordArt" }, style = style, fontFamily = _uiState.value.document.pageSetup.let { activeParagraphOrFirst()?.defaultFontFamily ?: "Inter" }))

    fun insertWordArtOverlay(text: String, style: com.example.data.model.WordArtStyle) {
        val (c1, c2) = when (style) {
            com.example.data.model.WordArtStyle.GRADIENT_BLUE -> 0xFF1E3A8A.toInt() to 0xFF0EA5E9.toInt()
            com.example.data.model.WordArtStyle.SUNSET -> 0xFFDC2626.toInt() to 0xFFF97316.toInt()
            com.example.data.model.WordArtStyle.EMERALD -> 0xFF065F46.toInt() to 0xFF10B981.toInt()
            com.example.data.model.WordArtStyle.SHADOW_DARK -> 0xFF0F172A.toInt() to 0xFF334155.toInt()
            com.example.data.model.WordArtStyle.RIBBON -> 0xFF6B21A8.toInt() to 0xFFEC4899.toInt()
            com.example.data.model.WordArtStyle.OUTLINE -> 0xFF2B579A.toInt() to 0xFFFFFFFF.toInt()
        }
        addOverlay(
            kind = OverlayKind.WORDART,
            text = text.ifBlank { "WordArt" },
            strokeArgb = c1,
            fillArgb = c2,
        )
    }

    fun updateWordArtText(blockId: String, text: String) {
        updateDocument(recordUndo = true, forceUndo = false) { doc ->
            doc.copy(blocks = doc.blocks.map { b -> if (b.id == blockId && b is DocBlock.WordArt) b.copy(text = text) else b })
        }
    }

    fun insertCalloutCard(style: com.example.data.model.CalloutCardStyle, text: String) {
        insertBlockAfterActive(
            DocBlock.Paragraph(
                text = "${style.iconGlyph} ${style.label.uppercase()}: ${text.ifBlank { "Important note..." }}",
                kind = ParagraphKind.CALLOUT,
                shadingColorArgb = style.bgArgb,
                defaultFontSizeSp = 13f,
            )
        )
    }

    fun insertStickerOverlay(text: String, strokeArgb: Int, fillArgb: Int, textColorArgb: Int) {
        addOverlay(
            kind = OverlayKind.STICKER,
            text = text,
            strokeArgb = strokeArgb,
            fillArgb = fillArgb,
        )
        val selId = _uiState.value.selectedOverlayId
        if (selId != null) {
            updateDocument(recordUndo = false) { doc ->
                doc.copy(overlays = doc.overlays.map { if (it.id == selId) it.copy(textColorArgb = textColorArgb, wFrac = 0.28f, hFrac = 0.065f) else it })
            }
        }
    }

    fun insertReadyBlock(key: String) {
        val blocks: List<DocBlock> = when (key) {
            "invoice" -> listOf(
                DocBlock.WordArt(text = "INVOICE", style = com.example.data.model.WordArtStyle.GRADIENT_BLUE),
                DocBlock.Paragraph(text = "Invoice #: INV-2026-001   |   Date: ${SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())}", defaultFontSizeSp = 11.5f),
                DocBlock.Table(
                    rows = listOf(
                        listOf(TableCellData("Item", bold = true), TableCellData("Qty", bold = true), TableCellData("Rate", bold = true), TableCellData("Amount", bold = true)),
                        listOf(TableCellData("Design / Service"), TableCellData("1"), TableCellData("500"), TableCellData("500")),
                        listOf(TableCellData("Delivery"), TableCellData("1"), TableCellData("100"), TableCellData("100")),
                        listOf(TableCellData("Total", bold = true), TableCellData(""), TableCellData(""), TableCellData("=SUM(D2:D3)", bold = true)),
                    ),
                    stylePreset = TableStylePreset.BLUE_HEADER,
                ),
            )
            "letterhead" -> listOf(
                DocBlock.Paragraph(text = "ORGANIZATION / COMPANY NAME", kind = ParagraphKind.HEADING_1, align = DocAlign.CENTER, defaultFontSizeSp = 18f),
                DocBlock.Paragraph(text = "Address Line • Phone: +880 1XXX-XXXXXX • email@example.com", align = DocAlign.CENTER, defaultFontSizeSp = 10f),
                DocBlock.Divider(style = DividerStyle.THICK),
                DocBlock.Paragraph(text = "Date: ${SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(Date())}\nTo,\nRecipient Name", defaultFontSizeSp = 12f),
            )
            "resume" -> listOf(
                DocBlock.Paragraph(text = "YOUR FULL NAME", kind = ParagraphKind.TITLE, defaultFontSizeSp = 22f),
                DocBlock.Paragraph(text = "Phone • Email • LinkedIn • Location", defaultFontSizeSp = 10.5f),
                DocBlock.Divider(),
                DocBlock.Paragraph(text = "EDUCATION", kind = ParagraphKind.HEADING_2, defaultFontSizeSp = 13f),
                DocBlock.Paragraph(text = "Degree Name — University / Institute (Year)", defaultFontSizeSp = 11.5f),
                DocBlock.Paragraph(text = "SKILLS & EXPERIENCE", kind = ParagraphKind.HEADING_2, defaultFontSizeSp = 13f),
                DocBlock.Paragraph(text = "Role Title — Organization (2024–Present)", listType = ListType.BULLET, defaultFontSizeSp = 11.5f),
            )
            "notice" -> listOf(
                DocBlock.WordArt(text = "OFFICIAL NOTICE", style = com.example.data.model.WordArtStyle.SHADOW_DARK),
                DocBlock.Paragraph(text = "Ref: N/2026/01   •   Date: ${SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())}", defaultFontSizeSp = 11f),
                DocBlock.Paragraph(text = "Subject: Important Announcement", kind = ParagraphKind.HEADING_3, defaultFontSizeSp = 13f),
                DocBlock.Paragraph(text = "All concerned members are hereby informed that...", defaultFontSizeSp = 12f),
            )
            "agenda" -> listOf(
                DocBlock.Paragraph(text = "MEETING AGENDA", kind = ParagraphKind.HEADING_1, defaultFontSizeSp = 16f),
                DocBlock.Table(
                    rows = listOf(
                        listOf(TableCellData("Time", bold = true), TableCellData("Topic", bold = true), TableCellData("Speaker", bold = true)),
                        listOf(TableCellData("10:00 AM"), TableCellData("Welcome & Updates"), TableCellData("Host")),
                        listOf(TableCellData("10:20 AM"), TableCellData("Main Discussion"), TableCellData("Team")),
                        listOf(TableCellData("11:00 AM"), TableCellData("Action Items & Close"), TableCellData("All")),
                    ),
                    stylePreset = TableStylePreset.STRIPED,
                ),
            )
            "calendar" -> listOf(
                DocBlock.Paragraph(text = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date()), kind = ParagraphKind.HEADING_2, align = DocAlign.CENTER, defaultFontSizeSp = 15f),
                DocBlock.Table(
                    rows = listOf(
                        listOf(TableCellData("Sun", bold = true), TableCellData("Mon", bold = true), TableCellData("Tue", bold = true), TableCellData("Wed", bold = true), TableCellData("Thu", bold = true), TableCellData("Fri", bold = true), TableCellData("Sat", bold = true)),
                        listOf(TableCellData("1"), TableCellData("2"), TableCellData("3"), TableCellData("4"), TableCellData("5"), TableCellData("6"), TableCellData("7")),
                        listOf(TableCellData("8"), TableCellData("9"), TableCellData("10"), TableCellData("11"), TableCellData("12"), TableCellData("13"), TableCellData("14")),
                        listOf(TableCellData("15"), TableCellData("16"), TableCellData("17"), TableCellData("18"), TableCellData("19"), TableCellData("20"), TableCellData("21")),
                    ),
                    stylePreset = TableStylePreset.CLASSIC,
                ),
            )
            "kanban" -> listOf(
                DocBlock.Paragraph(text = "PROJECT BOARD", kind = ParagraphKind.HEADING_2, defaultFontSizeSp = 14f),
                DocBlock.Table(
                    rows = listOf(
                        listOf(TableCellData("To Do", bold = true), TableCellData("In Progress", bold = true), TableCellData("Done", bold = true)),
                        listOf(TableCellData("• Task A"), TableCellData("• Task B"), TableCellData("• Task C")),
                        listOf(TableCellData("• Task D"), TableCellData(""), TableCellData("")),
                    ),
                    stylePreset = TableStylePreset.DARK_SLATE,
                ),
            )
            else -> listOf(
                DocBlock.Paragraph(text = "EXAMINATION QUESTION PAPER", kind = ParagraphKind.HEADING_1, align = DocAlign.CENTER, defaultFontSizeSp = 16f),
                DocBlock.Paragraph(text = "Time: 2 Hours   |   Full Marks: 50   |   Subject: _________", align = DocAlign.CENTER, defaultFontSizeSp = 11.5f),
                DocBlock.Divider(style = DividerStyle.THICK),
            )
        }
        val activeId = _uiState.value.activeBlockId
        updateDocument(forceUndo = true) { doc ->
            val list = doc.blocks.toMutableList()
            val idx = list.indexOfFirst { it.id == activeId }.let { if (it == -1) list.lastIndex else it }
            list.addAll(idx + 1, blocks)
            list.add(idx + 1 + blocks.size, DocBlock.Paragraph())
            doc.copy(blocks = list)
        }
        _uiState.update { it.copy(ribbonExpanded = false, selectedOverlayId = null) }
        emitStatus("Inserted block")
    }

    fun insertFormField(label: String, fieldType: String, options: List<String>) =
        insertBlockAfterActive(DocBlock.FormField(label = label, fieldType = fieldType, options = options))

    fun updateFormFieldValue(blockId: String, value: String) {
        updateDocument(recordUndo = true, forceUndo = false) { doc ->
            doc.copy(blocks = doc.blocks.map { b -> if (b.id == blockId && b is DocBlock.FormField) b.copy(value = value) else b })
        }
    }

    fun insertMcq(question: String, options: List<String>, bengaliLabels: Boolean, twoColumns: Boolean, answerIdx: Int?) =
        insertBlockAfterActive(DocBlock.McqGroup(question = question, options = options, bengaliLabels = bengaliLabels, twoColumns = twoColumns, answerIndex = answerIdx))

    fun updateMcqQuestion(blockId: String, question: String) {
        updateDocument(recordUndo = true, forceUndo = false) { doc ->
            doc.copy(blocks = doc.blocks.map { b -> if (b.id == blockId && b is DocBlock.McqGroup) b.copy(question = question) else b })
        }
    }

    fun insertIndexBlock() = insertBlockAfterActive(DocBlock.IndexBlock())
    fun insertCrossRef(targetBlockId: String, label: String, prefix: String) =
        insertBlockAfterActive(DocBlock.CrossRef(targetBlockId = targetBlockId, label = label, prefix = prefix))

    fun insertAutoField(token: String) {
        val doc = _uiState.value.document
        val resolved = when (token) {
            "{Date}" -> SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(Date())
            "{Time}" -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
            "{Title}" -> doc.title
            "{Author}" -> doc.metadata.author.ifBlank { "Author" }
            "{Page}" -> "${_uiState.value.activePdfPageIndex + 1}"
            "{TotalPages}" -> "${_uiState.value.stats.estimatedPages.coerceAtLeast(1)}"
            else -> token
        }
        insertTextAtCursor(resolved)
    }

    fun applyDocumentTheme(preset: DocThemePreset) {
        updateDocument(forceUndo = true) { doc ->
            val updatedBlocks = doc.blocks.map { b ->
                when (b) {
                    is DocBlock.Paragraph -> {
                        val isH = b.kind in setOf(ParagraphKind.TITLE, ParagraphKind.HEADING_1, ParagraphKind.HEADING_2, ParagraphKind.HEADING_3)
                        b.copy(defaultFontFamily = if (isH) preset.headingFont else preset.bodyFont)
                    }
                    is DocBlock.Table -> b.copy(stylePreset = preset.tableStyle)
                    else -> b
                }
            }
            doc.copy(
                blocks = updatedBlocks,
                pageSetup = doc.pageSetup.copy(
                    themeId = preset.id,
                    pageColorArgb = preset.paperColorArgb,
                    pageBorderStyle = preset.borderStyle,
                    pageBorderColorArgb = preset.accentArgb,
                ),
            )
        }
        emitStatus("Theme: ${preset.name}")
    }

    fun updateDocumentMetadata(newTitle: String, metadata: com.example.data.model.DocumentMetadata) {
        updateDocument(forceUndo = true) { it.copy(title = newTitle, metadata = metadata) }
        emitStatus("Properties saved")
    }

    fun updateWatermark(
        text: String,
        opacity: Float,
        angle: Float,
        colorArgb: Int,
        scale: Float,
        fontFamily: String = _uiState.value.document.pageSetup.watermarkFontFamily,
        imageFileName: String? = _uiState.value.document.pageSetup.watermarkImageFileName,
        washout: Boolean = _uiState.value.document.pageSetup.watermarkWashout,
    ) {
        updatePageSetup {
            it.copy(
                watermarkText = text,
                watermarkOpacity = opacity,
                watermarkAngleDeg = angle,
                watermarkColorArgb = colorArgb,
                watermarkScale = scale,
                watermarkFontFamily = fontFamily,
                watermarkImageFileName = imageFileName,
                watermarkWashout = washout,
            )
        }
        emitStatus("Watermark updated")
    }

    // Image actions & scan filters
    fun updateImageWidth(blockId: String, fraction: Float) = updateImage(blockId, false) { it.copy(widthFraction = fraction.coerceIn(0.18f, 1.0f)) }
    fun updateImageCaption(blockId: String, caption: String) = updateImage(blockId, false) { it.copy(caption = caption) }
    fun updateImageAlign(blockId: String, align: DocAlign) = updateImage(blockId, true) { it.copy(align = align) }
    fun updateImageFilter(blockId: String, filter: ImageFilterMode) = updateImage(blockId, true) { it.copy(filterMode = filter) }
    fun rotateImage90(blockId: String) = updateImage(blockId, true) { it.copy(rotationDeg = (it.rotationDeg + 90) % 360) }
    fun toggleImageBorder(blockId: String) = updateImage(blockId, true) { it.copy(hasBorder = !it.hasBorder) }
    fun setImageFrameStyle(blockId: String, frameStyle: com.example.data.model.ImageFrameStyle) = updateImage(blockId, true) { it.copy(frameStyle = frameStyle) }
    fun toggleImageAutoFigure(blockId: String) = updateImage(blockId, true) { it.copy(autoFigureNumber = !it.autoFigureNumber) }
    fun setImageMaskShape(blockId: String, maskShape: OverlayMaskShape) = updateImage(blockId, true) { it.copy(maskShape = maskShape) }
    fun updateImageTransform(blockId: String, offsetXDp: Float, offsetYDp: Float, widthFraction: Float) = updateImage(blockId, false) {
        it.copy(
            offsetXDp = offsetXDp.coerceIn(-180f, 180f),
            offsetYDp = offsetYDp.coerceIn(-240f, 240f),
            widthFraction = widthFraction.coerceIn(0.18f, 1.0f),
        )
    }

    private fun updateImage(blockId: String, recordUndo: Boolean, transform: (DocBlock.Image) -> DocBlock.Image) {
        updateDocument(recordUndo = recordUndo, forceUndo = recordUndo) { doc ->
            doc.copy(blocks = doc.blocks.map { b -> if (b.id == blockId && b is DocBlock.Image) transform(b) else b })
        }
    }

    fun deleteBlock(blockId: String) {
        updateDocument(forceUndo = true) { doc ->
            val filtered = doc.blocks.filterNot { it.id == blockId }
            doc.copy(blocks = filtered.ifEmpty { listOf(DocBlock.Paragraph()) })
        }
    }

    // Layout, View, Language & Full-screen toggles
    fun updatePageSetup(transform: (PageSetup) -> PageSetup) {
        updateDocument(forceUndo = true) { it.copy(pageSetup = transform(it.pageSetup)) }
    }

    fun updatePageDesignOverride(pageIndex: Int, override: com.example.data.model.PageDesignOverride?) {
        updateDocument(forceUndo = true) { doc ->
            val next = doc.pageSetup.pageDesignOverrides.toMutableMap()
            if (override == null) next.remove(pageIndex) else next[pageIndex] = override
            doc.copy(pageSetup = doc.pageSetup.copy(pageDesignOverrides = next))
        }
        emitStatus("Page ${pageIndex + 1} design updated")
    }

    fun resetPageDesignOverride(pageIndex: Int) {
        updatePageDesignOverride(pageIndex, null)
        emitStatus("Page ${pageIndex + 1} matches Page 1")
    }

    fun applyPageDesignToAll(design: PageSetup) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(
                pageSetup = doc.pageSetup.copy(
                    pageColorArgb = design.pageColorArgb,
                    stationery = design.stationery,
                    pageBorderStyle = design.pageBorderStyle,
                    pageBorderColorArgb = design.pageBorderColorArgb,
                    pageBorderWidthPt = design.pageBorderWidthPt,
                    watermarkText = design.watermarkText,
                    showGridlines = design.showGridlines,
                    pageDesignOverrides = emptyMap(),
                )
            )
        }
        emitStatus("Design applied to all pages")
    }

    fun applyPageDesignToTargets(
        targetPages: Set<Int>,
        override: com.example.data.model.PageDesignOverride,
    ) {
        if (targetPages.isEmpty()) return
        updateDocument(forceUndo = true) { doc ->
            val next = doc.pageSetup.pageDesignOverrides.toMutableMap()
            targetPages.forEach { pIdx ->
                if (pIdx >= 0) next[pIdx] = override
            }
            doc.copy(pageSetup = doc.pageSetup.copy(pageDesignOverrides = next))
        }
        emitStatus(
            if (targetPages.size == 1) "Page ${targetPages.first() + 1} design updated"
            else "Design copied to ${targetPages.size} pages"
        )
    }
    fun setRibbonExpanded(expanded: Boolean) { _uiState.update { it.copy(ribbonExpanded = expanded) } }
    fun setRibbonTab(tab: RibbonTab) { _uiState.update { it.copy(activeRibbonTab = tab, ribbonExpanded = true) } }
    fun setViewMode(mode: EditorViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
        viewModelScope.launch { preferences.setDefaultViewMode(mode) }
    }
    fun setSinglePageMode(enabled: Boolean) {
        _uiState.update { it.copy(singlePageMode = enabled, viewMode = if (enabled) EditorViewMode.PRINT else it.viewMode) }
    }
    fun toggleSinglePageMode() {
        _uiState.update {
            val next = !it.singlePageMode
            it.copy(singlePageMode = next, viewMode = if (next) EditorViewMode.PRINT else it.viewMode)
        }
    }
    fun setZoom(zoom: Float) { _uiState.update { it.copy(zoomPercent = zoom.coerceIn(0.4f, 2.5f)) } }
    fun setThemeMode(mode: AppThemeMode) { viewModelScope.launch { preferences.setThemeMode(mode) } }
    fun setLanguage(lang: AppLanguage) { viewModelScope.launch { preferences.setLanguage(lang) } }
    fun toggleFocusMode() { _uiState.update { it.copy(focusMode = !it.focusMode) } }
    fun setShowPreviewScreen(show: Boolean) { _uiState.update { it.copy(showPreviewScreen = show) } }
    fun setShowOrganizerScreen(show: Boolean) { _uiState.update { it.copy(showOrganizerScreen = show) } }
    fun setWordGoal(goal: Int) { updateDocument(recordUndo = false) { it.copy(wordGoal = goal.coerceAtLeast(0)) } }

    fun setDocumentPin(pin: String?) {
        val hash = pin?.trim()?.takeIf { it.isNotEmpty() }?.let { SecurityUtil.hashPin(it) }
        updateDocument(recordUndo = false) { it.copy(pinHash = hash) }
        viewModelScope.launch { repository.setDocumentPinHash(documentId, hash) }
        emitStatus(if (hash != null) "PIN enabled" else "PIN removed")
    }

    // Clipboard ring
    fun pushClipboardSnippet(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        _uiState.update {
            val next = (listOf(clean) + it.clipboardHistory.filterNot { item -> item == clean }).take(15)
            it.copy(clipboardHistory = next)
        }
        emitStatus("Copied to ring")
    }
    fun clearClipboardHistory() { _uiState.update { it.copy(clipboardHistory = emptyList()) } }

    // Pomodoro timer
    fun togglePomodoro() {
        val running = _uiState.value.pomodoroRunning
        if (running) {
            pomodoroJob?.cancel()
            _uiState.update { it.copy(pomodoroRunning = false) }
        } else {
            _uiState.update { it.copy(pomodoroRunning = true) }
            pomodoroJob = viewModelScope.launch {
                while (_uiState.value.pomodoroSecondsLeft > 0) {
                    delay(1000)
                    _uiState.update { it.copy(pomodoroSecondsLeft = (it.pomodoroSecondsLeft - 1).coerceAtLeast(0)) }
                }
                _uiState.update { it.copy(pomodoroRunning = false, statusMessage = "Timer complete") }
            }
        }
    }
    fun resetPomodoro(minutes: Int = 25) {
        pomodoroJob?.cancel()
        _uiState.update { it.copy(pomodoroRunning = false, pomodoroSecondsLeft = minutes * 60) }
    }

    fun jumpToBlock(blockId: String) {
        val idx = _uiState.value.document.blocks.indexOfFirst { it.id == blockId }
        if (idx >= 0) {
            _uiState.update { it.copy(scrollToBlockEvent = System.currentTimeMillis() to idx, activeBlockId = blockId) }
        }
    }

    // Find & Replace Pro (Regex / Case / Whole Word)
    fun setFindBarVisible(visible: Boolean) {
        _uiState.update {
            it.copy(
                findBarVisible = visible,
                findMatches = if (!visible) emptyList() else it.findMatches,
                activeMatchIndex = 0,
            )
        }
    }
    fun setFindQuery(query: String) {
        _uiState.update { it.copy(findQuery = query, activeMatchIndex = 0) }
        recomputeFindMatches()
    }
    fun setReplaceQuery(query: String) { _uiState.update { it.copy(replaceQuery = query) } }
    fun toggleFindRegex() { _uiState.update { it.copy(findRegex = !it.findRegex) }; recomputeFindMatches() }
    fun toggleFindMatchCase() { _uiState.update { it.copy(findMatchCase = !it.findMatchCase) }; recomputeFindMatches() }
    fun toggleFindWholeWord() { _uiState.update { it.copy(findWholeWord = !it.findWholeWord) }; recomputeFindMatches() }

    private fun buildSearchRegex(state: EditorUiState): Regex? {
        if (state.findQuery.isEmpty()) return null
        val pattern = when {
            state.findRegex -> state.findQuery
            state.findWholeWord -> "\\b${Regex.escape(state.findQuery)}\\b"
            else -> Regex.escape(state.findQuery)
        }
        val opts = if (state.findMatchCase) emptySet() else setOf(RegexOption.IGNORE_CASE)
        return runCatching { Regex(pattern, opts) }.getOrNull()
    }

    private fun recomputeFindMatches() {
        val snapshot = _uiState.value
        val regex = buildSearchRegex(snapshot)
        if (regex == null) {
            _uiState.update { it.copy(findMatches = emptyList(), activeMatchIndex = 0) }
            return
        }
        viewModelScope.launch(Dispatchers.Default) {
            val matches = mutableListOf<FindMatch>()
            snapshot.document.blocks.forEachIndexed { idx, block ->
                if (block is DocBlock.Paragraph) {
                    regex.findAll(block.text).forEach { mr ->
                        if (mr.range.first <= mr.range.last) {
                            matches.add(FindMatch(block.id, idx, mr.range.first, mr.range.last + 1))
                        }
                    }
                }
            }
            _uiState.update {
                val nextIdx = it.activeMatchIndex.coerceIn(0, (matches.size - 1).coerceAtLeast(0))
                it.copy(findMatches = matches, activeMatchIndex = nextIdx)
            }
        }
    }

    fun nextFindMatch() {
        val matches = _uiState.value.findMatches
        if (matches.isEmpty()) return
        val next = (_uiState.value.activeMatchIndex + 1) % matches.size
        _uiState.update { it.copy(activeMatchIndex = next, scrollToBlockEvent = System.currentTimeMillis() to matches[next].blockIndex) }
    }

    fun prevFindMatch() {
        val matches = _uiState.value.findMatches
        if (matches.isEmpty()) return
        val prev = (_uiState.value.activeMatchIndex - 1 + matches.size) % matches.size
        _uiState.update { it.copy(activeMatchIndex = prev, scrollToBlockEvent = System.currentTimeMillis() to matches[prev].blockIndex) }
    }

    fun replaceActiveMatch() {
        val state = _uiState.value
        val matches = state.findMatches
        if (matches.isEmpty()) return
        val target = matches[state.activeMatchIndex.coerceIn(matches.indices)]
        val repl = state.replaceQuery
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == target.blockId && b is DocBlock.Paragraph && target.end <= b.text.length) {
                    val newText = b.text.replaceRange(target.start, target.end, repl)
                    val adj = RichTextHelper.adjustSpansForTextEdit(b.text, newText, b.spans)
                    b.copy(text = newText, spans = adj)
                } else b
            })
        }
        recomputeFindMatches()
    }

    fun replaceAllMatches() {
        val state = _uiState.value
        val regex = buildSearchRegex(state) ?: return
        val repl = state.replaceQuery
        var count = 0
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b is DocBlock.Paragraph) {
                    val hits = regex.findAll(b.text).count()
                    if (hits > 0) {
                        count += hits
                        b.copy(text = regex.replace(b.text, Regex.escapeReplacement(repl)), spans = emptyList())
                    } else b
                } else b
            })
        }
        emitStatus("Replaced $count")
        recomputeFindMatches()
    }

    // Comments, Review & Diff Compare
    fun addComment(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val blockId = _uiState.value.activeBlockId ?: _uiState.value.document.blocks.firstOrNull()?.id ?: return
        updateDocument(forceUndo = true) { doc ->
            doc.copy(comments = doc.comments + DocComment(blockId = blockId, text = clean))
        }
    }
    fun toggleCommentResolved(commentId: String) {
        updateDocument(forceUndo = false) { doc ->
            doc.copy(comments = doc.comments.map { if (it.id == commentId) it.copy(resolved = !it.resolved) else it })
        }
    }
    fun deleteComment(commentId: String) {
        updateDocument(forceUndo = false) { doc ->
            doc.copy(comments = doc.comments.filterNot { it.id == commentId })
        }
    }
    fun toggleTrackChanges() {
        val next = !_uiState.value.document.trackChangesEnabled
        updateDocument(forceUndo = false) { it.copy(trackChangesEnabled = next) }
        if (next) saveNow(createSnapshotLabel = "Track Start")
    }
    fun runProofingCheck() {
        val doc = _uiState.value.document
        viewModelScope.launch(Dispatchers.Default) {
            val issues = ProofingEngine.findProofIssues(doc)
            _uiState.update { it.copy(proofIssues = issues) }
        }
    }
    fun restoreRevision(rev: RevisionEntity) {
        viewModelScope.launch {
            val restored = repository.restoreRevision(rev)
            if (restored != null) {
                pushUndoSnapshot(_uiState.value.document, force = true)
                _uiState.update { it.copy(document = restored, canUndo = undoStack.isNotEmpty()) }
                emitStatus("Restored")
            }
        }
    }
    fun compareWithRevision(rev: RevisionEntity) {
        viewModelScope.launch {
            val oldDoc = repository.loadRevisionDoc(rev) ?: return@launch
            val diff = withContext(Dispatchers.Default) {
                DiffAndReadability.diffDocuments(oldDoc, _uiState.value.document)
            }
            _uiState.update { it.copy(diffLines = diff) }
        }
    }

    // Offline Text-to-Speech (Read Aloud)
    fun toggleReadAloud() {
        if (_uiState.value.isSpeaking) { stopReadAloud(); return }
        val text = ProofingEngine.extractPlainText(_uiState.value.document)
        if (text.isBlank()) return
        if (tts == null) tts = TextToSpeech(getApplication(), this)
        else if (ttsReady) speakText(text)
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) {
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) { _uiState.update { it.copy(isSpeaking = true) } }
                override fun onDone(utteranceId: String?) { _uiState.update { it.copy(isSpeaking = false) } }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) { _uiState.update { it.copy(isSpeaking = false) } }
            })
            val text = ProofingEngine.extractPlainText(_uiState.value.document)
            if (text.isNotBlank()) speakText(text)
        } else {
            emitStatus("Speech unavailable")
        }
    }

    private fun speakText(text: String) {
        tts?.setSpeechRate(_uiState.value.ttsSpeed)
        tts?.speak(text.take(3800), TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        _uiState.update { it.copy(isSpeaking = true) }
    }
    fun setTtsSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.6f, 2.0f)
        _uiState.update { it.copy(ttsSpeed = clamped) }
        tts?.setSpeechRate(clamped)
    }
    fun stopReadAloud() {
        tts?.stop()
        _uiState.update { it.copy(isSpeaking = false) }
    }

    // Export, Print & Share
    fun exportToUri(format: ExportFormat, targetUri: Uri) {
        viewModelScope.launch {
            val ok = repository.exportToUri(_uiState.value.document, format, targetUri)
            emitStatus(if (ok) "Exported ${format.extension.uppercase()}" else "Export failed")
        }
    }
    fun shareDocument(format: ExportFormat, onIntentReady: (Intent) -> Unit) {
        viewModelScope.launch {
            val intent = repository.buildShareIntent(_uiState.value.document, format)
            onIntentReady(intent)
        }
    }
    fun printCurrentDocument(activityContext: android.content.Context) {
        PdfExportEngine.printDocument(activityContext, _uiState.value.document)
    }

    // ---- Pro Editing, Safety, Review, Mail Merge & Gallery Batch ----
    fun restoreAutoRecoverDraft() {
        val draft = _uiState.value.autoRecoverDraft ?: return
        val firstP = draft.blocks.firstOrNull { it is DocBlock.Paragraph } as? DocBlock.Paragraph
        _uiState.update {
            it.copy(
                document = draft,
                activeBlockId = firstP?.id,
                activeParagraph = firstP,
                autoRecoverDraft = null,
            )
        }
        viewModelScope.launch(Dispatchers.IO) { AutoRecoverStore.clearDraft(getApplication(), draft.id) }
        emitStatus("Recovered unsaved draft")
    }

    fun discardAutoRecoverDraft() {
        _uiState.update { it.copy(autoRecoverDraft = null) }
        viewModelScope.launch(Dispatchers.IO) { AutoRecoverStore.clearDraft(getApplication(), documentId) }
    }

    fun setMarkedAsFinal(final: Boolean) {
        updateDocument(forceUndo = true) { it.copy(markedAsFinal = final) }
        emitStatus(if (final) "Marked as Final (read-only)" else "Editing unlocked")
    }

    fun toggleFormattingMarks(show: Boolean? = null) {
        updateDocument(recordUndo = false) { doc ->
            val next = show ?: !doc.pageSetup.showFormattingMarks
            doc.copy(pageSetup = doc.pageSetup.copy(showFormattingMarks = next))
        }
    }

    fun updateActiveParagraphProps(transform: DocBlock.Paragraph.() -> DocBlock.Paragraph) {
        updateParagraph { it.transform() }
    }

    fun toggleDoubleStrike() {
        toggleSpan({ it.doubleStrike }) { st, v -> st.copy(doubleStrike = v) }
    }

    fun toggleActiveCase() {
        val p = activeParagraphOrFirst() ?: return
        val sel = _uiState.value.activeSelection
        val a = sel.min.coerceIn(0, p.text.length)
        val b = sel.max.coerceIn(a, p.text.length)
        val flip: (String) -> String = { s ->
            buildString(s.length) {
                s.forEach { ch ->
                    append(if (ch.isUpperCase()) ch.lowercaseChar() else if (ch.isLowerCase()) ch.uppercaseChar() else ch)
                }
            }
        }
        val newText = if (b > a) p.text.replaceRange(a, b, flip(p.text.substring(a, b))) else flip(p.text)
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { if (it.id == p.id && it is DocBlock.Paragraph) it.copy(text = newText) else it })
        }
    }

    fun duplicateActiveBlock() {
        val id = _uiState.value.activeBlockId ?: activeParagraphOrFirst()?.id ?: return
        duplicateBlock(id)
        emitStatus("Duplicated")
    }

    fun pastePlainTextFromClipboard() {
        val cm = getApplication<Application>().getSystemService(android.content.ClipboardManager::class.java)
        val plain = cm?.primaryClip?.getItemAt(0)?.coerceToText(getApplication())?.toString().orEmpty()
        if (plain.isEmpty()) {
            emitStatus("Clipboard is empty")
            return
        }
        insertRawText(plain)
        emitStatus("Pasted plain text")
    }

    fun sortConsecutiveParagraphs(order: ParagraphSortOrder) {
        val doc = _uiState.value.document
        val activeId = _uiState.value.activeBlockId ?: activeParagraphOrFirst()?.id ?: return
        val idx = doc.blocks.indexOfFirst { it.id == activeId }
        if (idx < 0 || doc.blocks[idx] !is DocBlock.Paragraph) return
        var start = idx
        while (start > 0 && doc.blocks[start - 1] is DocBlock.Paragraph) start--
        var end = idx
        while (end + 1 < doc.blocks.size && doc.blocks[end + 1] is DocBlock.Paragraph) end++
        val slice = doc.blocks.subList(start, end + 1).filterIsInstance<DocBlock.Paragraph>()
        if (slice.size < 2) {
            emitStatus("Need 2+ paragraphs to sort")
            return
        }
        val firstNum: (String) -> Double = { s ->
            Regex("""-?\d+(\.\d+)?""").find(s)?.value?.toDoubleOrNull() ?: Double.MAX_VALUE
        }
        val sorted = when (order) {
            ParagraphSortOrder.AZ -> slice.sortedBy { it.text.lowercase() }
            ParagraphSortOrder.ZA -> slice.sortedByDescending { it.text.lowercase() }
            ParagraphSortOrder.NUM_ASC -> slice.sortedBy { firstNum(it.text) }
            ParagraphSortOrder.NUM_DESC -> slice.sortedByDescending { firstNum(it.text) }
            ParagraphSortOrder.REVERSE -> slice.reversed()
        }
        val newBlocks = doc.blocks.toMutableList()
        sorted.forEachIndexed { offset, para -> newBlocks[start + offset] = para }
        updateDocument(forceUndo = true) { it.copy(blocks = newBlocks) }
        emitStatus("Sorted ${sorted.size} paragraphs")
    }

    fun inspectAndCleanDocument(
        clearMetadata: Boolean,
        clearComments: Boolean,
        clearBookmarks: Boolean,
        clearFootnotes: Boolean,
        clearInk: Boolean,
        clearNotes: Boolean,
    ) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(
                metadata = if (clearMetadata) com.example.data.model.DocumentMetadata() else doc.metadata,
                comments = if (clearComments) emptyList() else doc.comments,
                bookmarks = if (clearBookmarks) emptyList() else doc.bookmarks,
                footnotes = if (clearFootnotes) emptyList() else doc.footnotes,
                inkStrokes = if (clearInk) emptyList() else doc.inkStrokes,
                overlays = if (clearNotes) doc.overlays.filterNot { it.kind == OverlayKind.STICKY_NOTE } else doc.overlays,
            )
        }
        emitStatus("Document cleaned")
    }

    fun combineWithDocument(otherDocId: String, addPageBreak: Boolean) {
        viewModelScope.launch {
            val other = repository.loadDocument(otherDocId) ?: return@launch
            val appended = other.blocks.map { b ->
                when (b) {
                    is DocBlock.Paragraph -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.Table -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.Image -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.Divider -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.PageBreak -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.Chart -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.Diagram -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.Equation -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.CodeBlockQr -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.CoverPage -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.TableOfContents -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.ListOfFigures -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.Bibliography -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.SectionBreak -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.WordArt -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.FormField -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.McqGroup -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.IndexBlock -> b.copy(id = UUID.randomUUID().toString())
                    is DocBlock.CrossRef -> b.copy(id = UUID.randomUUID().toString())
                }
            }
            updateDocument(forceUndo = true) { doc ->
                val list = doc.blocks.toMutableList()
                if (addPageBreak) list.add(DocBlock.PageBreak())
                list.addAll(appended)
                doc.copy(blocks = list)
            }
            emitStatus("Combined with ${other.title}")
        }
    }

    fun exportMailMergedPdf(mergedDocs: List<WordDocument>, targetUri: Uri) {
        viewModelScope.launch {
            val ok = runCatching {
                getApplication<Application>().contentResolver.openOutputStream(targetUri)?.use { out ->
                    PdfExportEngine.exportMergedPdf(getApplication(), mergedDocs, out)
                } != null
            }.getOrDefault(false)
            emitStatus(if (ok) "Exported merged PDF (${mergedDocs.size} records)" else "Mail merge export failed")
        }
    }

    fun applyEnvelopeLayout(fromAddr: String, toAddr: String, setup: PageSetup) {
        val blocks = listOf(
            DocBlock.Paragraph(text = fromAddr.ifBlank { "Your Name\nStreet Address\nCity, Postal Code" }, defaultFontSizeSp = 10f, spaceAfterDp = 36f),
            DocBlock.Paragraph(text = toAddr.ifBlank { "Recipient Name\nStreet Address\nCity, Postal Code" }, align = DocAlign.CENTER, defaultFontSizeSp = 13f, spaceBeforeDp = 12f),
        )
        updateDocument(forceUndo = true) { it.copy(pageSetup = setup, blocks = blocks) }
        emitStatus("Envelope layout ready")
    }

    fun insertLabelGrid(labelText: String, cols: Int, rows: Int) {
        val grid = List(rows) {
            List(cols) { TableCellData(text = labelText, align = DocAlign.LEFT) }
        }
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks + DocBlock.Table(rows = grid, hasHeaderRow = false, stylePreset = TableStylePreset.MINIMAL))
        }
        emitStatus("Inserted ${cols}×${rows} label sheet")
    }

    fun exportPagesToGallery(asJpg: Boolean, onlyPageIndex: Int? = null) {
        viewModelScope.launch {
            emitStatus("Saving images to Pictures/WordDoc…")
            val res = GalleryExportHelper.exportPagesToGallery(
                context = getApplication(),
                doc = _uiState.value.document,
                asJpg = asJpg,
                onlyPageIndex = onlyPageIndex,
            )
            emitStatus(
                if (res.error != null) res.error
                else "Saved ${res.savedCount}/${res.totalPages} ${if (asJpg) "JPG" else "PNG"} to Gallery"
            )
        }
    }

    // ==================== STUDIO PRO TOOLS & INLINE TRANSFORMS ====================

    fun toggleStraightLineSnap() {
        val next = !_uiState.value.straightLineSnap
        _uiState.update { it.copy(straightLineSnap = next) }
        emitStatus(if (next) "Straight line snap ON" else "Freehand ink ON")
    }

    fun updatePageNumberAlign(align: PageNumberAlign) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(pageSetup = doc.pageSetup.copy(pageNumberAlign = align, showPageNumbers = true))
        }
    }

    fun copyOverlayStyle(item: PageOverlayItem) {
        _uiState.update { it.copy(copiedOverlayStyle = item) }
        emitStatus("Style copied — tap Paste Style on any object")
    }

    fun pasteOverlayStyle(targetId: String) {
        val src = _uiState.value.copiedOverlayStyle ?: return
        updateDocument(forceUndo = true) { doc ->
            doc.copy(overlays = doc.overlays.map { o ->
                if (o.id != targetId) o else o.copy(
                    strokeArgb = src.strokeArgb,
                    fillArgb = src.fillArgb,
                    textColorArgb = src.textColorArgb,
                    strokeWidthDp = src.strokeWidthDp,
                    opacity = src.opacity,
                    dashStyle = src.dashStyle,
                    cornerRadiusDp = src.cornerRadiusDp,
                    hasShadow = src.hasShadow,
                    arrowStyle = src.arrowStyle,
                    maskShape = src.maskShape,
                )
            })
        }
        emitStatus("Style applied")
    }

    fun alignOverlayToPage(overlayId: String, mode: String) {
        val margin = 0.04f
        updateDocument(forceUndo = true) { doc ->
            doc.copy(overlays = doc.overlays.map { o ->
                if (o.id != overlayId || o.locked) o else when (mode) {
                    "LEFT" -> o.copy(xFrac = margin)
                    "HCENTER" -> o.copy(xFrac = ((1f - o.wFrac) / 2f).coerceIn(0f, 1f))
                    "RIGHT" -> o.copy(xFrac = (1f - o.wFrac - margin).coerceIn(0f, 1f))
                    "TOP" -> o.copy(yFrac = margin)
                    "VCENTER" -> o.copy(yFrac = ((1f - o.hFrac) / 2f).coerceIn(0f, 1f))
                    "BOTTOM" -> o.copy(yFrac = (1f - o.hFrac - margin).coerceIn(0f, 1f))
                    else -> o
                }
            })
        }
    }

    /**
     * One-tap tight Auto-Fit for a floating equation overlay:
     * computes exact rendered formula bounds around the item's center, eliminates extra space,
     * and locks aspect ratio so resizing scales both the box and text smoothly together.
     */
    fun autoFitEquationOverlay(overlayId: String) {
        val doc = _uiState.value.document
        val item = doc.overlays.firstOrNull { it.id == overlayId && it.kind == OverlayKind.EQUATION } ?: return
        val setup = doc.pageSetup
        val pageW = setup.effWidthPt().toFloat().coerceAtLeast(200f)
        val pageH = setup.effHeightPt().toFloat().coerceAtLeast(200f)
        val (natW, natH) = measureMathEquationSizePx(
            context = getApplication(),
            formula = item.text.ifBlank { "E = mc^2" },
            maxWidthPx = 4096f,
            baseFontPx = 19f,
            inkColor = item.strokeArgb,
            autoWrap = false,
        )
        val padPt = 2f
        val curW = (item.wFrac * pageW).coerceAtLeast(24f)
        val curH = (item.hFrac * pageH).coerceAtLeast(16f)
        val scale = minOf(curW / natW.coerceAtLeast(1f), curH / natH.coerceAtLeast(1f)).coerceIn(0.45f, 4.0f)
        val tightWFrac = ((natW * scale + padPt * 2f) / pageW).coerceIn(0.06f, 0.96f)
        val tightHFrac = ((natH * scale + padPt * 2f) / pageH).coerceIn(0.025f, 0.92f)
        val cx = item.xFrac + item.wFrac / 2f
        val cy = item.yFrac + item.hFrac / 2f
        val updated = item.copy(
            wFrac = tightWFrac,
            hFrac = tightHFrac,
            xFrac = (cx - tightWFrac / 2f).coerceIn(0f, (1f - tightWFrac).coerceAtLeast(0f)),
            yFrac = (cy - tightHFrac / 2f).coerceIn(0f, (1f - tightHFrac).coerceAtLeast(0f)),
            tightFit = true,
            aspectLocked = true,
        )
        updateDocument(forceUndo = true) { d ->
            d.copy(overlays = d.overlays.map { if (it.id == overlayId) updated else it })
        }
        emitStatus("Equation auto-fitted tight")
    }

    fun updateEquationTransform(blockId: String, offsetXDp: Float, offsetYDp: Float, scale: Float) {
        updateDocument(recordUndo = false, forceUndo = false) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.Equation) {
                    b.copy(
                        offsetXDp = offsetXDp.coerceIn(-180f, 180f),
                        offsetYDp = offsetYDp.coerceIn(-240f, 240f),
                        scale = scale.coerceIn(0.35f, 3.5f),
                    )
                } else b
            })
        }
    }

    fun updateChartTransform(blockId: String, offsetXDp: Float, offsetYDp: Float, scale: Float) {
        updateDocument(recordUndo = false, forceUndo = false) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.Chart) {
                    b.copy(offsetXDp = offsetXDp.coerceIn(-180f, 180f), offsetYDp = offsetYDp.coerceIn(-240f, 240f), blockScale = scale.coerceIn(0.45f, 1.5f))
                } else b
            })
        }
    }

    fun updateDiagramTransform(blockId: String, offsetXDp: Float, offsetYDp: Float, scale: Float) {
        updateDocument(recordUndo = false, forceUndo = false) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.Diagram) {
                    b.copy(offsetXDp = offsetXDp.coerceIn(-180f, 180f), offsetYDp = offsetYDp.coerceIn(-240f, 240f), blockScale = scale.coerceIn(0.45f, 1.5f))
                } else b
            })
        }
    }

    fun updateQrTransform(blockId: String, offsetXDp: Float, offsetYDp: Float, scale: Float) {
        updateDocument(recordUndo = false, forceUndo = false) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.CodeBlockQr) {
                    b.copy(offsetXDp = offsetXDp.coerceIn(-180f, 180f), offsetYDp = offsetYDp.coerceIn(-240f, 240f), blockScale = scale.coerceIn(0.45f, 1.8f))
                } else b
            })
        }
    }

    fun updateWordArtTransform(blockId: String, offsetXDp: Float, offsetYDp: Float, scale: Float) {
        updateDocument(recordUndo = false, forceUndo = false) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.WordArt) {
                    b.copy(offsetXDp = offsetXDp.coerceIn(-180f, 180f), offsetYDp = offsetYDp.coerceIn(-240f, 240f), blockScale = scale.coerceIn(0.45f, 2.2f))
                } else b
            })
        }
    }

    // ---- Advanced Table Quick Actions ----
    fun tableMergeLastDataRow(blockId: String) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.Table && b.rows.isNotEmpty()) {
                    val lastIdx = b.rows.lastIndex
                    val mergedText = b.rows[lastIdx].map { it.text.trim() }.filter { it.isNotEmpty() }.joinToString(" • ")
                    val colCount = b.rows.maxOfOrNull { it.size } ?: 1
                    val mergedCell = b.rows[lastIdx].first().copy(text = mergedText, colSpan = colCount)
                    val newRows = b.rows.toMutableList().also { it[lastIdx] = listOf(mergedCell) }
                    b.copy(rows = newRows)
                } else b
            })
        }
        emitStatus("Bottom row merged")
    }

    fun tableUnmergeAllRows(blockId: String) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.Table) {
                    val colCount = b.rows.maxOfOrNull { row -> row.sumOf { it.colSpan.coerceAtLeast(1) } } ?: 1
                    val fixed = b.rows.map { row ->
                        val expanded = mutableListOf<TableCellData>()
                        row.forEach { cell ->
                            expanded.add(cell.copy(colSpan = 1))
                            repeat((cell.colSpan - 1).coerceAtLeast(0)) { expanded.add(TableCellData("")) }
                        }
                        while (expanded.size < colCount) expanded.add(TableCellData(""))
                        expanded
                    }
                    b.copy(rows = fixed)
                } else b
            })
        }
        emitStatus("Cells unmerged")
    }

    fun tableSetRowHeight(blockId: String, heightDp: Float) {
        updateDocument(recordUndo = false, forceUndo = false) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.Table) b.copy(rowHeightDp = heightDp.coerceIn(0f, 120f)) else b
            })
        }
    }

    fun tableSetBorderWidth(blockId: String, widthPt: Float) {
        updateDocument(recordUndo = false, forceUndo = false) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.Table) b.copy(borderWidthPt = widthPt.coerceIn(0.3f, 5f)) else b
            })
        }
    }

    fun tableToggleZebra(blockId: String) = updateTable(blockId) { b ->
        b.copy(bandedRows = !(b.bandedRows || b.stylePreset == TableStylePreset.STRIPED), stylePreset = if (b.stylePreset == TableStylePreset.STRIPED) TableStylePreset.BLUE_HEADER else b.stylePreset)
    }

    fun setTableStyle(blockId: String, preset: TableStylePreset) = updateTable(blockId) { b ->
        val nextBorder = if (preset == TableStylePreset.BOOKTABS) com.example.data.model.TableBorderStyle.BOOKTABS
        else if (preset == TableStylePreset.MINIMAL) com.example.data.model.TableBorderStyle.MINIMAL
        else if (b.borderStyle == com.example.data.model.TableBorderStyle.BOOKTABS || b.borderStyle == com.example.data.model.TableBorderStyle.MINIMAL) com.example.data.model.TableBorderStyle.FULL_GRID
        else b.borderStyle
        b.copy(stylePreset = preset, borderStyle = nextBorder)
    }

    fun setTableBorderStyle(blockId: String, borderStyle: com.example.data.model.TableBorderStyle) = updateTable(blockId) { b ->
        b.copy(borderStyle = borderStyle)
    }

    fun toggleTableHeaderRow(blockId: String) = updateTable(blockId) { b ->
        b.copy(hasHeaderRow = !b.hasHeaderRow)
    }

    fun toggleTableTotalRow(blockId: String) = updateTable(blockId) { b ->
        b.copy(hasTotalRow = !b.hasTotalRow)
    }

    fun toggleTableBandedColumns(blockId: String) = updateTable(blockId) { b ->
        b.copy(bandedColumns = !b.bandedColumns)
    }

    fun toggleTableFirstCol(blockId: String) = updateTable(blockId) { b ->
        b.copy(highlightFirstCol = !b.highlightFirstCol)
    }

    fun tableInsertFormulaIntoLastRow(blockId: String, fnPrefix: String) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                if (b.id == blockId && b is DocBlock.Table && b.rows.isNotEmpty()) {
                    val colCount = b.rows.maxOfOrNull { it.size } ?: 1
                    val lastCol = (colCount - 1).coerceAtLeast(0)
                    val colLetter = ('A' + lastCol.coerceAtMost(25))
                    val startRow = if (b.hasHeaderRow) 2 else 1
                    val endRow = b.rows.size.coerceAtLeast(startRow)
                    val formula = "$fnPrefix(${colLetter}${startRow}:${colLetter}${endRow})"
                    val newRow = MutableList(colCount) { idx ->
                        when (idx) {
                            0 -> TableCellData(fnPrefix.removePrefix("="), bold = true)
                            lastCol -> TableCellData(formula, bold = true, align = DocAlign.RIGHT)
                            else -> TableCellData("")
                        }
                    }
                    b.copy(rows = b.rows + listOf(newRow))
                } else b
            })
        }
        emitStatus("Inserted $fnPrefix row")
    }

    // ---- Smart Text, Bengali/English Numerals & Scratchpad ----
    fun applySmartTransformToActiveParagraph(transform: (String) -> String, label: String) {
        val p = activeParagraphOrFirst() ?: return
        val newText = transform(p.text)
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { if (it.id == p.id && it is DocBlock.Paragraph) it.copy(text = newText, spans = emptyList()) else it })
        }
        emitStatus(label)
    }

    fun convertAllDocumentDigits(toBengali: Boolean) {
        val conv: (String) -> String = if (toBengali) ::convertEnglishToBengaliDigits else ::convertBengaliToEnglishDigits
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { b ->
                when (b) {
                    is DocBlock.Paragraph -> b.copy(text = conv(b.text))
                    is DocBlock.Table -> b.copy(rows = b.rows.map { r -> r.map { c -> c.copy(text = conv(c.text)) } })
                    else -> b
                }
            })
        }
        emitStatus(if (toBengali) "Converted digits to ১২৩" else "Converted digits to 123")
    }

    fun cleanDocumentTypography() {
        val docSnapshot = _uiState.value.document
        viewModelScope.launch {
            val cleanedBlocks = withContext(Dispatchers.Default) {
                docSnapshot.blocks.map { b ->
                    if (b is DocBlock.Paragraph && !b.locked) {
                        val norm = com.example.data.util.AiMathNormalizer.normalizeAiMathText(b.text)
                        b.copy(text = fixSmartTypographyAndBengali(cleanExtraWhitespaceSmart(norm.text)))
                    } else b
                }
            }
            updateDocument(forceUndo = true) { doc -> doc.copy(blocks = cleanedBlocks) }
            emitStatus("Document typography & AI spacing cleaned")
        }
    }

    fun updateScratchpadNotes(notes: String) {
        updateDocument(recordUndo = false, forceUndo = false) { doc ->
            doc.copy(scratchpadNotes = notes)
        }
    }

    // ---- Pinned Favorite Formulas (persisted locally via SharedPreferences) ----
    private fun prefsPins() = getApplication<Application>().getSharedPreferences("worddoc_pins", Application.MODE_PRIVATE)

    fun loadPinnedFormulas() {
        val raw = prefsPins().getString("formulas", "").orEmpty()
        val list = raw.split("\u001F").filter { it.isNotBlank() }
        _uiState.update { it.copy(pinnedFormulas = list) }
    }

    fun togglePinFormula(formula: String) {
        val clean = formula.trim()
        if (clean.isEmpty()) return
        val cur = _uiState.value.pinnedFormulas.toMutableList()
        val added = if (cur.contains(clean)) { cur.remove(clean); false } else { cur.add(0, clean); true }
        prefsPins().edit().putString("formulas", cur.take(30).joinToString("\u001F")).apply()
        _uiState.update { it.copy(pinnedFormulas = cur.take(30)) }
        emitStatus(if (added) "Formula pinned to favorites" else "Removed from favorites")
    }

    // ---- Offline Local Backup Snapshots (filesDir/backups/<docId>/) ----
    private fun backupDir(): File = File(getApplication<Application>().filesDir, "backups/$documentId").also { it.mkdirs() }

    fun loadBackupSnapshots() {
        viewModelScope.launch(Dispatchers.IO) {
            val files = backupDir().listFiles()?.filter { it.extension == "wdbk" }?.sortedByDescending { it.lastModified() }.orEmpty()
            val list = files.map { f ->
                val parts = f.nameWithoutExtension.split("__", limit = 2)
                BackupSnapshotInfo(
                    id = f.absolutePath,
                    label = parts.getOrNull(1)?.replace('_', ' ') ?: f.nameWithoutExtension,
                    timestamp = f.lastModified(),
                    sizeBytes = f.length(),
                )
            }
            _uiState.update { it.copy(backupSnapshots = list) }
        }
    }

    fun createBackupSnapshot(label: String) {
        val doc = _uiState.value.document
        viewModelScope.launch(Dispatchers.IO) {
            val safeLabel = label.trim().ifBlank { "Snapshot" }.replace(Regex("[^a-zA-Z0-9_\\- ]"), "").replace(' ', '_').take(32)
            val file = File(backupDir(), "${System.currentTimeMillis()}__$safeLabel.wdbk")
            file.writeText(DocumentSerializer.toJson(doc).toString())
            loadBackupSnapshots()
            withContext(Dispatchers.Main) { emitStatus("Backup saved: $label") }
        }
    }

    fun restoreBackupSnapshot(filePath: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val f = File(filePath)
            if (!f.exists()) return@launch
            val restored = runCatching { DocumentSerializer.fromJson(JSONObject(f.readText())) }.getOrNull() ?: return@launch
            withContext(Dispatchers.Main) {
                updateDocument(forceUndo = true) { restored.copy(id = documentId) }
                emitStatus("Backup restored")
            }
        }
    }

    fun deleteBackupSnapshot(filePath: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(filePath).delete() }
            loadBackupSnapshots()
        }
    }

    fun exportDrawingLayerPng(pageIndex: Int, outUri: Uri) {
        val doc = _uiState.value.document
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(outUri)?.use { out ->
                        PdfStudioEngine.exportInkLayerPng(
                            context = getApplication(),
                            ink = doc.inkStrokes,
                            pageIndex = pageIndex,
                            out = out,
                        )
                    } ?: error("Cannot open destination")
                }
            }
            emitStatus(if (res.isSuccess) "Drawing PNG exported" else "Export failed")
        }
    }

    fun selectAllInActiveParagraph() {
        val p = activeParagraphOrFirst() ?: return
        _uiState.update { it.copy(activeBlockId = p.id, activeSelection = TextRange(0, p.text.length)) }
    }

    fun clearStatusMessage() { _uiState.update { it.copy(statusMessage = null) } }
    private fun emitStatus(msg: String) { _uiState.update { it.copy(statusMessage = msg) } }

    private fun activeParagraphOrFirst(): DocBlock.Paragraph? {
        val doc = _uiState.value.document
        val active = _uiState.value.activeBlockId
        return (doc.blocks.firstOrNull { it.id == active } as? DocBlock.Paragraph)
            ?: doc.blocks.firstOrNull { it is DocBlock.Paragraph } as? DocBlock.Paragraph
    }

    private fun toggleSpan(isOn: (InlineStyle) -> Boolean, set: (InlineStyle, Boolean) -> InlineStyle) {
        val p = activeParagraphOrFirst() ?: return
        val sel = _uiState.value.activeSelection
        if (sel.start == sel.end) {
            val base = _uiState.value.pendingTypingStyle ?: _uiState.value.activeStyle
            val nextStyle = set(base, !isOn(base))
            _uiState.update { it.copy(pendingTypingStyle = nextStyle, activeStyle = nextStyle) }
            return
        }
        val newSpans = RichTextHelper.toggleStyle(p.text.length, p.spans, sel, isOn, set)
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { if (it.id == p.id && it is DocBlock.Paragraph) it.copy(spans = newSpans) else it })
        }
        val nextActive = RichTextHelper.effectiveStyleAt(newSpans, sel)
        _uiState.update { it.copy(activeStyle = nextActive, pendingTypingStyle = null) }
    }

    private fun applySpanTransform(transform: (InlineStyle) -> InlineStyle) {
        val p = activeParagraphOrFirst() ?: return
        val sel = _uiState.value.activeSelection
        if (sel.start == sel.end) {
            val base = _uiState.value.pendingTypingStyle ?: _uiState.value.activeStyle
            val nextStyle = transform(base)
            _uiState.update { it.copy(pendingTypingStyle = nextStyle, activeStyle = nextStyle) }
            return
        }
        val newSpans = RichTextHelper.applySpanStyle(p.text.length, p.spans, sel, transform)
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { if (it.id == p.id && it is DocBlock.Paragraph) it.copy(spans = newSpans) else it })
        }
        val nextActive = RichTextHelper.effectiveStyleAt(newSpans, sel)
        _uiState.update { it.copy(activeStyle = nextActive, pendingTypingStyle = null) }
    }

    private fun updateParagraph(transform: (DocBlock.Paragraph) -> DocBlock.Paragraph) {
        val p = activeParagraphOrFirst() ?: return
        updateDocument(forceUndo = true) { doc ->
            doc.copy(blocks = doc.blocks.map { if (it.id == p.id && it is DocBlock.Paragraph) transform(it) else it })
        }
    }

    private fun findSingleInsertIndex(oldStr: String, newStr: String): Int {
        var i = 0
        while (i < oldStr.length && oldStr[i] == newStr[i]) i++
        return if (oldStr.substring(i) == newStr.substring(i + 1)) i else -1
    }

    private fun formatTime(ts: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ts))

    override fun onCleared() {
        super.onCleared()
        pomodoroJob?.cancel()
        tts?.stop()
        tts?.shutdown()
        val finalDoc = _uiState.value.document
        if (!_uiState.value.isLoading && autoSaveEnabled) {
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                repository.saveDocument(finalDoc)
            }
        }
    }

    class Factory(
        private val app: WordDocApplication,
        private val documentId: String,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            EditorViewModel(app, documentId, app.repository, app.preferences) as T
    }
}
