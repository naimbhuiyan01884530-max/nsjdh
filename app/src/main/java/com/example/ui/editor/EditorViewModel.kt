package com.example.ui.editor

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.ui.text.TextRange
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.WordDocApplication
import com.example.data.io.PdfExportEngine
import com.example.data.local.DocumentRepository
import com.example.data.local.ExportFormat
import com.example.data.local.PreferencesManager
import com.example.data.local.RevisionEntity
import com.example.data.model.AppThemeMode
import com.example.data.model.DividerStyle
import com.example.data.model.DocAlign
import com.example.data.model.DocBlock
import com.example.data.model.DocComment
import com.example.data.model.DocumentStats
import com.example.data.model.EditorViewMode
import com.example.data.model.FindMatch
import com.example.data.model.InlineStyle
import com.example.data.model.ListType
import com.example.data.model.PageSetup
import com.example.data.model.ParagraphKind
import com.example.data.model.ProofIssue
import com.example.data.model.RibbonTab
import com.example.data.model.TableCellData
import com.example.data.model.TableStylePreset
import com.example.data.model.WordDocument
import com.example.data.util.ImageHelper
import com.example.data.util.ProofingEngine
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

data class EditorUiState(
    val document: WordDocument = WordDocument(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val lastSavedLabel: String = "",
    val activeBlockId: String? = null,
    val activeSelection: TextRange = TextRange.Zero,
    val activeStyle: InlineStyle = InlineStyle(),
    val activeParagraph: DocBlock.Paragraph? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val ribbonExpanded: Boolean = false,
    val activeRibbonTab: RibbonTab = RibbonTab.HOME,
    val viewMode: EditorViewMode = EditorViewMode.PRINT,
    val zoomPercent: Float = 1f,
    val findBarVisible: Boolean = false,
    val findQuery: String = "",
    val replaceQuery: String = "",
    val findMatches: List<FindMatch> = emptyList(),
    val activeMatchIndex: Int = 0,
    val formatPainterStyle: InlineStyle? = null,
    val stats: DocumentStats = DocumentStats(),
    val proofIssues: List<ProofIssue> = emptyList(),
    val isSpeaking: Boolean = false,
    val ttsSpeed: Float = 1.0f,
    val scrollToBlockEvent: Pair<Long, Int>? = null,
    val focusBlockId: String? = null,
    val statusMessage: String? = null,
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

    private val undoStack = ArrayDeque<WordDocument>(40)
    private val redoStack = ArrayDeque<WordDocument>(40)
    private var autoSaveJob: Job? = null
    private var statsJob: Job? = null
    private var lastUndoPushMs = 0L
    private var autoSaveEnabled = true

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        viewModelScope.launch {
            val prefs = preferences.preferencesFlow.first()
            autoSaveEnabled = prefs.autoSaveEnabled
            val loaded = repository.loadDocument(documentId) ?: WordDocument(id = documentId)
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
                    lastSavedLabel = formatTime(loaded.updatedAt),
                )
            }
        }
    }

    private fun pushUndoSnapshot(doc: WordDocument, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastUndoPushMs < 600L) return
        lastUndoPushMs = now
        if (undoStack.size >= 35) undoStack.removeFirst()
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
        statsJob?.cancel()
        statsJob = viewModelScope.launch {
            delay(280)
            val stats = withContext(Dispatchers.Default) { ProofingEngine.computeStats(doc) }
            _uiState.update { it.copy(stats = stats) }
            if (_uiState.value.findBarVisible && _uiState.value.findQuery.isNotEmpty()) {
                recomputeFindMatches()
            }
        }
        if (autoSaveEnabled) {
            autoSaveJob?.cancel()
            autoSaveJob = viewModelScope.launch {
                delay(750)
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
            applySpanTransform { painter }
            _uiState.update { it.copy(formatPainterStyle = null) }
            return
        }
        _uiState.update {
            it.copy(
                activeBlockId = blockId,
                activeSelection = selection,
                activeParagraph = p,
                activeStyle = if (p != null) RichTextHelper.effectiveStyleAt(p.spans, selection) else InlineStyle(),
            )
        }
    }

    fun onParagraphTextChange(blockId: String, newText: String, newSelection: TextRange) {
        val existingIdx = _uiState.value.document.blocks.indexOfFirst { it.id == blockId }
        if (existingIdx == -1) return
        val existing = _uiState.value.document.blocks[existingIdx] as? DocBlock.Paragraph ?: return

        // Handle pressing Enter at the end or middle -> split cleanly into Word paragraph blocks
        if (newText.length == existing.text.length + 1) {
            val diffIdx = findSingleInsertIndex(existing.text, newText)
            if (diffIdx != -1 && newText[diffIdx] == '\n') {
                // If empty list item, exit list mode instead of creating endless bullets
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
                splitParagraph(blockId, diffIdx)
                return
            }
        }

        val adjustedSpans = RichTextHelper.adjustSpansForTextEdit(existing.text, newText, existing.spans)
        updateDocument(recordUndo = true, forceUndo = false) { doc ->
            doc.copy(
                blocks = doc.blocks.map { b ->
                    if (b.id == blockId && b is DocBlock.Paragraph) {
                        b.copy(text = newText, spans = adjustedSpans)
                    } else b
                }
            )
        }
        _uiState.update { it.copy(activeBlockId = blockId, activeSelection = newSelection) }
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
            isChecked = false,
            indentLevel = p.indentLevel,
            lineSpacingMultiplier = p.lineSpacingMultiplier,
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

    fun consumeFocusRequest() {
        _uiState.update { it.copy(focusBlockId = null) }
    }

    fun consumeScrollEvent() {
        _uiState.update { it.copy(scrollToBlockEvent = null) }
    }

    // Inline formatting actions
    fun toggleBold() = toggleSpan({ it.bold }) { s, v -> s.copy(bold = v) }
    fun toggleItalic() = toggleSpan({ it.italic }) { s, v -> s.copy(italic = v) }
    fun toggleUnderline() = toggleSpan({ it.underline }) { s, v -> s.copy(underline = v) }
    fun toggleStrikethrough() = toggleSpan({ it.strikethrough }) { s, v -> s.copy(strikethrough = v) }
    fun toggleSuperscript() = toggleSpan({ it.superscript }) { s, v -> s.copy(superscript = v, subscript = false) }
    fun toggleSubscript() = toggleSpan({ it.subscript }) { s, v -> s.copy(subscript = v, superscript = false) }

    fun setTextColor(argb: Int?) = applySpanTransform { it.copy(colorArgb = argb) }
    fun setHighlightColor(argb: Int?) = applySpanTransform {
        it.copy(highlightArgb = if (argb == 0) null else argb)
    }

    fun setLink(url: String) {
        val clean = url.trim().takeIf { it.isNotEmpty() } ?: return
        applySpanTransform { it.copy(linkUrl = clean, underline = true) }
    }

    fun setFontFamily(font: String) {
        val p = activeParagraphOrFirst() ?: return
        val sel = _uiState.value.activeSelection
        if (sel.start != sel.end) {
            applySpanTransform { it.copy(fontFamily = font) }
        } else {
            updateParagraph { it.copy(defaultFontFamily = font) }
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
        updateParagraph {
            it.copy(
                spans = emptyList(),
                kind = ParagraphKind.NORMAL,
                align = DocAlign.LEFT,
                listType = ListType.NONE,
                indentLevel = 0,
                defaultFontSizeSp = 14f,
                shadingColorArgb = null,
            )
        }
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
            else -> sub
        }
        val newText = p.text.replaceRange(s, e, converted)
        updateParagraph { it.copy(text = newText) }
    }

    fun toggleFormatPainter() {
        val active = _uiState.value.formatPainterStyle
        if (active != null) {
            _uiState.update { it.copy(formatPainterStyle = null) }
        } else {
            _uiState.update { it.copy(formatPainterStyle = it.activeStyle) }
            emitStatus("Select text to paste style")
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

    // Insert actions
    fun insertTable(rows: Int, cols: Int, preset: TableStylePreset = TableStylePreset.BLUE_HEADER) {
        val r = rows.coerceIn(1, 20)
        val c = cols.coerceIn(1, 10)
        val data = List(r) { ri ->
            List(c) { ci ->
                if (ri == 0) TableCellData("Column ${ci + 1}", bold = true) else TableCellData("")
            }
        }
        insertBlockAfterActive(DocBlock.Table(rows = data, stylePreset = preset))
    }

    fun insertImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val fileName = ImageHelper.importImageFromUri(getApplication(), uri)
            if (fileName != null) {
                insertBlockAfterActive(DocBlock.Image(fileName = fileName))
            } else {
                emitStatus("Failed to load image")
            }
        }
    }

    fun insertDrawingBitmap(bitmap: android.graphics.Bitmap) {
        viewModelScope.launch {
            val fileName = ImageHelper.saveBitmapAsPng(getApplication(), bitmap, "draw")
            insertBlockAfterActive(DocBlock.Image(fileName = fileName, widthFraction = 0.85f, isDrawing = true))
        }
    }

    fun insertDivider(style: DividerStyle = DividerStyle.SOLID) =
        insertBlockAfterActive(DocBlock.Divider(style = style))

    fun insertPageBreak() =
        insertBlockAfterActive(DocBlock.PageBreak())

    fun insertCallout() =
        insertBlockAfterActive(DocBlock.Paragraph(text = "", kind = ParagraphKind.CALLOUT, defaultFontSizeSp = 13.5f))

    fun insertQuote() =
        insertBlockAfterActive(DocBlock.Paragraph(text = "", kind = ParagraphKind.QUOTE, defaultFontSizeSp = 14f))

    fun insertDateStamp() {
        val stamp = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(Date())
        insertTextAtCursor(stamp)
    }

    fun insertTimeStamp() {
        val stamp = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
        insertTextAtCursor(stamp)
    }

    fun insertSymbol(symbol: String) = insertTextAtCursor(symbol)

    private fun insertTextAtCursor(snippet: String) {
        val p = activeParagraphOrFirst() ?: return
        val sel = _uiState.value.activeSelection
        val start = minOf(sel.start, sel.end).coerceIn(0, p.text.length)
        val end = maxOf(sel.start, sel.end).coerceIn(start, p.text.length)
        val updated = p.text.replaceRange(start, end, snippet)
        onParagraphTextChange(p.id, updated, TextRange(start + snippet.length))
    }

    private fun insertBlockAfterActive(block: DocBlock) {
        val activeId = _uiState.value.activeBlockId
        val trailingParagraph = if (block !is DocBlock.Paragraph) DocBlock.Paragraph() else null
        updateDocument(forceUndo = true) { doc ->
            val list = doc.blocks.toMutableList()
            val idx = list.indexOfFirst { it.id == activeId }.let { if (it == -1) list.lastIndex else it }
            list.add(idx + 1, block)
            if (trailingParagraph != null) list.add(idx + 2, trailingParagraph)
            doc.copy(blocks = list)
        }
        if (block is DocBlock.Paragraph) {
            _uiState.update { it.copy(activeBlockId = block.id, focusBlockId = block.id) }
        } else if (trailingParagraph != null) {
            _uiState.update { it.copy(activeBlockId = trailingParagraph.id) }
        }
    }

    // Table editing actions
    fun updateTableCell(blockId: String, rowIdx: Int, colIdx: Int, newText: String) {
        updateDocument(recordUndo = true, forceUndo = false) { doc ->
            doc.copy(
                blocks = doc.blocks.map { b ->
                    if (b.id == blockId && b is DocBlock.Table) {
                        val rows = b.rows.mapIndexed { r, row ->
                            if (r == rowIdx) row.mapIndexed { c, cell ->
                                if (c == colIdx) cell.copy(text = newText) else cell
                            } else row
                        }
                        b.copy(rows = rows)
                    } else b
                }
            )
        }
    }

    fun addTableRow(blockId: String) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(
                blocks = doc.blocks.map { b ->
                    if (b.id == blockId && b is DocBlock.Table) {
                        val cols = b.rows.firstOrNull()?.size ?: 2
                        b.copy(rows = b.rows + listOf(List(cols) { TableCellData() }))
                    } else b
                }
            )
        }
    }

    fun addTableColumn(blockId: String) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(
                blocks = doc.blocks.map { b ->
                    if (b.id == blockId && b is DocBlock.Table) {
                        b.copy(rows = b.rows.mapIndexed { r, row ->
                            row + TableCellData(if (r == 0 && b.hasHeaderRow) "Column" else "")
                        })
                    } else b
                }
            )
        }
    }

    fun removeTableRow(blockId: String) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(
                blocks = doc.blocks.map { b ->
                    if (b.id == blockId && b is DocBlock.Table && b.rows.size > 1) {
                        b.copy(rows = b.rows.dropLast(1))
                    } else b
                }
            )
        }
    }

    fun removeTableColumn(blockId: String) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(
                blocks = doc.blocks.map { b ->
                    if (b.id == blockId && b is DocBlock.Table && (b.rows.firstOrNull()?.size ?: 0) > 1) {
                        b.copy(rows = b.rows.map { it.dropLast(1) })
                    } else b
                }
            )
        }
    }

    fun cycleTableStyle(blockId: String) {
        val all = TableStylePreset.entries
        updateDocument(forceUndo = true) { doc ->
            doc.copy(
                blocks = doc.blocks.map { b ->
                    if (b.id == blockId && b is DocBlock.Table) {
                        val next = all[(all.indexOf(b.stylePreset) + 1) % all.size]
                        b.copy(stylePreset = next)
                    } else b
                }
            )
        }
    }

    // Image actions
    fun updateImageWidth(blockId: String, fraction: Float) {
        updateDocument(recordUndo = false) { doc ->
            doc.copy(
                blocks = doc.blocks.map { b ->
                    if (b.id == blockId && b is DocBlock.Image) b.copy(widthFraction = fraction.coerceIn(0.25f, 1.0f)) else b
                }
            )
        }
    }

    fun updateImageCaption(blockId: String, caption: String) {
        updateDocument(recordUndo = false) { doc ->
            doc.copy(
                blocks = doc.blocks.map { b ->
                    if (b.id == blockId && b is DocBlock.Image) b.copy(caption = caption) else b
                }
            )
        }
    }

    fun updateImageAlign(blockId: String, align: DocAlign) {
        updateDocument(forceUndo = true) { doc ->
            doc.copy(
                blocks = doc.blocks.map { b ->
                    if (b.id == blockId && b is DocBlock.Image) b.copy(align = align) else b
                }
            )
        }
    }

    fun deleteBlock(blockId: String) {
        updateDocument(forceUndo = true) { doc ->
            val filtered = doc.blocks.filterNot { it.id == blockId }
            doc.copy(blocks = filtered.ifEmpty { listOf(DocBlock.Paragraph()) })
        }
    }

    // Layout & View controls
    fun updatePageSetup(transform: (PageSetup) -> PageSetup) {
        updateDocument(forceUndo = true) { it.copy(pageSetup = transform(it.pageSetup)) }
    }

    fun setRibbonExpanded(expanded: Boolean) {
        _uiState.update { it.copy(ribbonExpanded = expanded) }
    }

    fun setRibbonTab(tab: RibbonTab) {
        _uiState.update { it.copy(activeRibbonTab = tab, ribbonExpanded = true) }
    }

    fun setViewMode(mode: EditorViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
        viewModelScope.launch { preferences.setDefaultViewMode(mode) }
    }

    fun setZoom(zoom: Float) {
        _uiState.update { it.copy(zoomPercent = zoom.coerceIn(0.75f, 1.5f)) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun jumpToBlock(blockId: String) {
        val idx = _uiState.value.document.blocks.indexOfFirst { it.id == blockId }
        if (idx >= 0) {
            _uiState.update {
                it.copy(
                    scrollToBlockEvent = System.currentTimeMillis() to idx,
                    activeBlockId = blockId,
                )
            }
        }
    }

    // Find & Replace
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

    fun setReplaceQuery(query: String) {
        _uiState.update { it.copy(replaceQuery = query) }
    }

    private fun recomputeFindMatches() {
        val query = _uiState.value.findQuery
        if (query.isEmpty()) {
            _uiState.update { it.copy(findMatches = emptyList(), activeMatchIndex = 0) }
            return
        }
        val doc = _uiState.value.document
        viewModelScope.launch(Dispatchers.Default) {
            val matches = mutableListOf<FindMatch>()
            doc.blocks.forEachIndexed { idx, block ->
                if (block is DocBlock.Paragraph) {
                    var start = 0
                    while (true) {
                        val found = block.text.indexOf(query, start, ignoreCase = true)
                        if (found == -1) break
                        matches.add(FindMatch(block.id, idx, found, found + query.length))
                        start = found + query.length.coerceAtLeast(1)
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
        _uiState.update {
            it.copy(
                activeMatchIndex = next,
                scrollToBlockEvent = System.currentTimeMillis() to matches[next].blockIndex,
            )
        }
    }

    fun prevFindMatch() {
        val matches = _uiState.value.findMatches
        if (matches.isEmpty()) return
        val prev = (_uiState.value.activeMatchIndex - 1 + matches.size) % matches.size
        _uiState.update {
            it.copy(
                activeMatchIndex = prev,
                scrollToBlockEvent = System.currentTimeMillis() to matches[prev].blockIndex,
            )
        }
    }

    fun replaceActiveMatch() {
        val state = _uiState.value
        val matches = state.findMatches
        if (matches.isEmpty()) return
        val target = matches[state.activeMatchIndex.coerceIn(matches.indices)]
        val repl = state.replaceQuery
        updateDocument(forceUndo = true) { doc ->
            doc.copy(
                blocks = doc.blocks.map { b ->
                    if (b.id == target.blockId && b is DocBlock.Paragraph && target.end <= b.text.length) {
                        val newText = b.text.replaceRange(target.start, target.end, repl)
                        val adj = RichTextHelper.adjustSpansForTextEdit(b.text, newText, b.spans)
                        b.copy(text = newText, spans = adj)
                    } else b
                }
            )
        }
        recomputeFindMatches()
    }

    fun replaceAllMatches() {
        val query = _uiState.value.findQuery
        if (query.isEmpty()) return
        val repl = _uiState.value.replaceQuery
        var count = 0
        updateDocument(forceUndo = true) { doc ->
            doc.copy(
                blocks = doc.blocks.map { b ->
                    if (b is DocBlock.Paragraph && b.text.contains(query, ignoreCase = true)) {
                        val regex = Regex(Regex.escape(query), RegexOption.IGNORE_CASE)
                        count += regex.findAll(b.text).count()
                        val newText = regex.replace(b.text, Regex.escapeReplacement(repl))
                        b.copy(text = newText, spans = emptyList())
                    } else b
                }
            )
        }
        emitStatus("Replaced $count")
        recomputeFindMatches()
    }

    // Comments & Review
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
        if (next) {
            saveNow(createSnapshotLabel = "Track Start")
        }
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

    // Offline Text-to-Speech (Read Aloud)
    fun toggleReadAloud() {
        if (_uiState.value.isSpeaking) {
            stopReadAloud()
            return
        }
        val text = ProofingEngine.extractPlainText(_uiState.value.document)
        if (text.isBlank()) return
        if (tts == null) {
            tts = TextToSpeech(getApplication(), this)
        } else if (ttsReady) {
            speakText(text)
        }
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) {
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _uiState.update { it.copy(isSpeaking = true) }
                }
                override fun onDone(utteranceId: String?) {
                    _uiState.update { it.copy(isSpeaking = false) }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _uiState.update { it.copy(isSpeaking = false) }
                }
            })
            val text = ProofingEngine.extractPlainText(_uiState.value.document)
            if (text.isNotBlank()) speakText(text)
        } else {
            emitStatus("Speech unavailable")
        }
    }

    private fun speakText(text: String) {
        tts?.setSpeechRate(_uiState.value.ttsSpeed)
        val chunk = text.take(3800)
        tts?.speak(chunk, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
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

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun emitStatus(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
    }

    private fun activeParagraphOrFirst(): DocBlock.Paragraph? {
        val doc = _uiState.value.document
        val active = _uiState.value.activeBlockId
        return (doc.blocks.firstOrNull { it.id == active } as? DocBlock.Paragraph)
            ?: doc.blocks.firstOrNull { it is DocBlock.Paragraph } as? DocBlock.Paragraph
    }

    private fun toggleSpan(isOn: (InlineStyle) -> Boolean, set: (InlineStyle, Boolean) -> InlineStyle) {
        val p = activeParagraphOrFirst() ?: return
        val sel = _uiState.value.activeSelection
        val newSpans = RichTextHelper.toggleStyle(p.text.length, p.spans, sel, isOn, set)
        updateDocument(forceUndo = true) { doc ->
            doc.copy(
                blocks = doc.blocks.map { if (it.id == p.id && it is DocBlock.Paragraph) it.copy(spans = newSpans) else it }
            )
        }
    }

    private fun applySpanTransform(transform: (InlineStyle) -> InlineStyle) {
        val p = activeParagraphOrFirst() ?: return
        val sel = _uiState.value.activeSelection
        val newSpans = RichTextHelper.applySpanStyle(p.text.length, p.spans, sel, transform)
        updateDocument(forceUndo = true) { doc ->
            doc.copy(
                blocks = doc.blocks.map { if (it.id == p.id && it is DocBlock.Paragraph) it.copy(spans = newSpans) else it }
            )
        }
    }

    private fun updateParagraph(transform: (DocBlock.Paragraph) -> DocBlock.Paragraph) {
        val p = activeParagraphOrFirst() ?: return
        updateDocument(forceUndo = true) { doc ->
            doc.copy(
                blocks = doc.blocks.map { if (it.id == p.id && it is DocBlock.Paragraph) transform(it) else it }
            )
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
