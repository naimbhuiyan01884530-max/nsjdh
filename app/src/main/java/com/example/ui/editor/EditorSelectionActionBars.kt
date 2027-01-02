package com.example.ui.editor

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.model.DocBlock
import com.example.data.model.EditorViewMode
import com.example.data.model.EquationBoxStyle
import com.example.data.model.OverlayKind
import com.example.data.model.PageOverlayItem
import com.example.ui.i18n.LocalUiStrings

/**
 * Extracted contextual action mini-bars (overlay / image / equation / table) and Go-To-Page dialog.
 * Keeping these outside EditorScreen prevents JVM MethodTooLargeException.
 */
@Composable
fun EditorSelectionActionBars(
    state: EditorUiState,
    viewModel: EditorViewModel,
    context: Context,
    selectedOverlay: PageOverlayItem?,
    selectedInlineImage: DocBlock.Image?,
    selectedInlineEquation: DocBlock.Equation?,
    selectedInlineTable: DocBlock.Table?,
    onCropOverlay: (PageOverlayItem) -> Unit,
    onEditEquationOverlay: (PageOverlayItem) -> Unit,
    onOpenStrokePalette: () -> Unit,
    onOpenFillPalette: () -> Unit,
    onCropImageBlock: (DocBlock.Image) -> Unit,
    onEditEquationBlock: (DocBlock.Equation) -> Unit,
    onOpenEquationInkPalette: () -> Unit,
) {
    if (state.viewMode == EditorViewMode.READING) return

    if (selectedOverlay != null) {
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
            onCrop = if (selectedOverlay.kind == OverlayKind.IMAGE && selectedOverlay.fileName != null) {
                { onCropOverlay(selectedOverlay) }
            } else null,
            onEditEquationOverlay = if (selectedOverlay.kind == OverlayKind.EQUATION) {
                { onEditEquationOverlay(selectedOverlay) }
            } else null,
            onPinEquationToFlow = if (selectedOverlay.kind == OverlayKind.EQUATION) {
                { viewModel.pinEquationOverlayToFlow(selectedOverlay.id) }
            } else null,
            onAutoFitEquation = if (selectedOverlay.kind == OverlayKind.EQUATION) {
                { viewModel.autoFitEquationOverlay(selectedOverlay.id) }
            } else null,
            onAlignToPage = { mode -> viewModel.alignOverlayToPage(selectedOverlay.id, mode) },
            hasCopiedOverlayStyle = state.copiedOverlayStyle != null,
            onCopyStyle = { viewModel.copyOverlayStyle(selectedOverlay) },
            onPasteStyle = { viewModel.pasteOverlayStyle(selectedOverlay.id) },
            onOpenStrokePalette = onOpenStrokePalette,
            onOpenFillPalette = onOpenFillPalette,
            modifier = Modifier.testTag("overlay_action_mini_bar"),
        )
    } else if (selectedInlineImage != null) {
        InlineImageActionPanel(
            block = selectedInlineImage,
            onWidthChange = { viewModel.updateImageWidth(selectedInlineImage.id, it) },
            onCaptionChange = { viewModel.updateImageCaption(selectedInlineImage.id, it) },
            onAlignChange = { viewModel.updateImageAlign(selectedInlineImage.id, it) },
            onFilterChange = { viewModel.updateImageFilter(selectedInlineImage.id, it) },
            onRotate90 = { viewModel.rotateImage90(selectedInlineImage.id) },
            onToggleBorder = { viewModel.toggleImageBorder(selectedInlineImage.id) },
            onFrameStyleChange = { fs -> viewModel.setImageFrameStyle(selectedInlineImage.id, fs) },
            onToggleAutoFigure = { viewModel.toggleImageAutoFigure(selectedInlineImage.id) },
            onFloatAsOverlay = { viewModel.convertImageBlockToOverlay(selectedInlineImage.id) },
            onCrop = { onCropImageBlock(selectedInlineImage) },
            onDelete = { viewModel.deleteBlock(selectedInlineImage.id) },
            onClose = viewModel::clearActiveBlock,
            onMaskChange = { ms -> viewModel.setImageMaskShape(selectedInlineImage.id, ms) },
            onResetOffset = { viewModel.updateImageTransform(selectedInlineImage.id, 0f, 0f, selectedInlineImage.widthFraction) },
            modifier = Modifier.testTag("inline_image_action_panel"),
        )
    } else if (selectedInlineEquation != null) {
        val clip = LocalClipboardManager.current
        EquationActionPanel(
            block = selectedInlineEquation,
            onUpdate = viewModel::updateEquationBlock,
            onEditLatex = { onEditEquationBlock(selectedInlineEquation) },
            onFloatOnPage = { viewModel.floatEquationBlock(selectedInlineEquation.id) },
            onDuplicate = { viewModel.duplicateEquation(selectedInlineEquation.id) },
            onCopyLatex = { clip.setText(AnnotatedString(selectedInlineEquation.formula)) },
            onCopyUnicode = { clip.setText(AnnotatedString(latexToUnicodePlain(selectedInlineEquation.formula))) },
            onExportPng = {
                viewModel.exportEquationPng(selectedInlineEquation) { file ->
                    runCatching {
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share Equation PNG"))
                    }
                }
            },
            onDelete = { viewModel.deleteBlock(selectedInlineEquation.id) },
            onClose = viewModel::clearActiveBlock,
            isPinnedFormula = state.pinnedFormulas.contains(selectedInlineEquation.formula.trim()),
            onTogglePinFormula = { viewModel.togglePinFormula(selectedInlineEquation.formula) },
            onOpenInkPalette = onOpenEquationInkPalette,
            onApplyStyleToAll = viewModel::applyEquationStyleToAll,
            modifier = Modifier.testTag("equation_action_panel"),
        )
    } else if (selectedInlineTable != null) {
        TableQuickBar(
            block = selectedInlineTable,
            onAddRow = { viewModel.addTableRow(selectedInlineTable.id) },
            onRemoveRow = { viewModel.removeTableRow(selectedInlineTable.id) },
            onAddCol = { viewModel.addTableColumn(selectedInlineTable.id) },
            onRemoveCol = { viewModel.removeTableColumn(selectedInlineTable.id) },
            onMergeCells = { viewModel.tableMergeLastDataRow(selectedInlineTable.id) },
            onUnmergeAll = { viewModel.tableUnmergeAllRows(selectedInlineTable.id) },
            onRowHeightChange = { h -> viewModel.tableSetRowHeight(selectedInlineTable.id, h) },
            onBorderWidthChange = { w -> viewModel.tableSetBorderWidth(selectedInlineTable.id, w) },
            onToggleZebra = { viewModel.tableToggleZebra(selectedInlineTable.id) },
            onSelectStyle = { p -> viewModel.setTableStyle(selectedInlineTable.id, p) },
            onSelectBorderStyle = { bs -> viewModel.setTableBorderStyle(selectedInlineTable.id, bs) },
            onToggleHeaderRow = { viewModel.toggleTableHeaderRow(selectedInlineTable.id) },
            onToggleTotalRow = { viewModel.toggleTableTotalRow(selectedInlineTable.id) },
            onToggleBandedCols = { viewModel.toggleTableBandedColumns(selectedInlineTable.id) },
            onToggleFirstCol = { viewModel.toggleTableFirstCol(selectedInlineTable.id) },
            onCycleStyle = { viewModel.cycleTableStyle(selectedInlineTable.id) },
            onSortCol = { viewModel.sortTable(selectedInlineTable.id, 0, true) },
            onInsertFormula = { fn -> viewModel.tableInsertFormulaIntoLastRow(selectedInlineTable.id, fn) },
            onDeleteTable = { viewModel.deleteBlock(selectedInlineTable.id) },
            onClose = viewModel::clearActiveBlock,
            modifier = Modifier.testTag("table_quick_bar"),
        )
    }
}

@Composable
fun EquationOverlayEditorDialogHost(
    overlay: PageOverlayItem,
    onDismiss: () -> Unit,
    onSaveOverlay: (PageOverlayItem) -> Unit,
) {
    EquationStudioDialog(
        initial = null,
        initialFormulaOverride = overlay.text,
        onDismiss = onDismiss,
        onSave = { eq ->
            val fill = when (eq.boxStyle) {
                EquationBoxStyle.SOFT_CARD -> 0x102B579A
                EquationBoxStyle.HIGHLIGHT_TINT -> 0x1C2B579A
                EquationBoxStyle.DARK_NOTE -> 0xFF101319.toInt()
                EquationBoxStyle.SEPIA_BOOK -> 0xFFF8F1E1.toInt()
                else -> 0x00000000
            }
            val sw = when (eq.boxStyle) {
                EquationBoxStyle.THIN_BORDER,
                EquationBoxStyle.HIGHLIGHT_TINT,
                EquationBoxStyle.DARK_NOTE,
                EquationBoxStyle.SEPIA_BOOK -> 1f
                else -> 0f
            }
            val nextInk = resolveEquationInkColor(eq.boxStyle, eq.variant, eq.inkColorArgb ?: overlay.textColorArgb)
            onSaveOverlay(
                overlay.copy(
                    text = eq.formula,
                    textColorArgb = nextInk,
                    fillArgb = fill,
                    strokeWidthDp = sw,
                    equationVariant = eq.variant,
                ),
            )
        },
    )
}

@Composable
fun JumpToPageDialogHost(
    clampedActivePageIdx: Int,
    unifiedTotalPages: Int,
    singlePageMode: Boolean,
    showThumbnailStrip: Boolean,
    showStripToggle: Boolean,
    onToggleSinglePage: () -> Unit,
    onToggleStrip: () -> Unit,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalUiStrings.current
    var pageInput by remember(clampedActivePageIdx) { mutableStateOf("${clampedActivePageIdx + 1}") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Go to Page (1–$unifiedTotalPages)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pageInput,
                    onValueChange = { raw -> pageInput = raw.filter { it.isDigit() } },
                    label = { Text("Page number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("jump_page_number_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = singlePageMode,
                        onClick = onToggleSinglePage,
                        label = { Text(if (singlePageMode) "Single Page ✓" else "Single Page", fontSize = 12.sp) },
                    )
                    if (showStripToggle) {
                        FilterChip(
                            selected = showThumbnailStrip,
                            onClick = onToggleStrip,
                            label = { Text("Pages Strip", fontSize = 12.sp) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val n = (pageInput.toIntOrNull() ?: (clampedActivePageIdx + 1)).coerceIn(1, unifiedTotalPages)
                    onJump(n)
                    onDismiss()
                },
                modifier = Modifier.testTag("jump_page_confirm_button"),
            ) { Text("Jump") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        },
    )
}
