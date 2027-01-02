package com.example.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.LineWeight
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.ViewStream
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DocBlock
import com.example.data.model.TableStylePreset
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Universal thickness control combining 5 visual dot presets AND a continuous slider.
 */
@Composable
fun ThicknessControlRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float> = 0f..14f,
    presets: List<Float> = listOf(0.5f, 1.5f, 3f, 6f, 10f),
    unitSuffix: String = "pt",
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Outlined.LineWeight, label, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = if (value < 10f) "${((value * 10).roundToInt() / 10f)}$unitSuffix" else "${value.roundToInt()}$unitSuffix",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.width(38.dp),
            )
            presets.forEach { p ->
                val isSel = abs(value - p) < 0.35f
                val dotSize = (p * 1.4f + 4f).coerceIn(5f, 18f).dp
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (isSel) primary.copy(alpha = 0.16f) else Color.Transparent)
                        .border(if (isSel) 1.5.dp else 0.7.dp, if (isSel) primary else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        .clickable { onValueChange(p) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(dotSize)
                            .clip(CircleShape)
                            .background(if (isSel) primary else MaterialTheme.colorScheme.onSurface),
                    )
                }
            }
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
        )
    }
}

/**
 * Independent 0%-100% Fill Opacity slider with quick 0%, 50%, 100% chips.
 */
@Composable
fun FillOpacityControlRow(
    fillArgb: Int,
    onFillArgbChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val alphaInt = (fillArgb ushr 24) and 0xFF
    val alphaPct = ((alphaInt / 255f) * 100f).roundToInt()
    val r = android.graphics.Color.red(fillArgb)
    val g = android.graphics.Color.green(fillArgb)
    val b = android.graphics.Color.blue(fillArgb)
    val baseRgbPresent = (fillArgb and 0x00FFFFFF) != 0

    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Outlined.Opacity, "Fill Opacity", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Fill $alphaPct%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(52.dp))
        Slider(
            value = alphaInt / 255f,
            onValueChange = { frac ->
                val newA = (frac.coerceIn(0f, 1f) * 255f).roundToInt()
                val newRgb = if (!baseRgbPresent && newA > 0) 0x2B579A else (fillArgb and 0x00FFFFFF)
                onFillArgbChange((newA shl 24) or newRgb)
            },
            valueRange = 0f..1f,
            modifier = Modifier.weight(1f),
        )
        listOf(0, 50, 100).forEach { pct ->
            val targetA = (pct * 255 / 100)
            val isSel = abs(alphaPct - pct) <= 2
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        val rgb = if (!baseRgbPresent && pct > 0) 0x2B579A else (fillArgb and 0x00FFFFFF)
                        onFillArgbChange((targetA shl 24) or rgb)
                    },
            ) {
                Text(
                    "$pct%",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/**
 * Docked MS Word Table Design & Layout contextual toolbar shown above the ribbon
 * whenever a DocBlock.Table is selected.
 */
@Composable
fun TableStylePreviewSwatch(
    preset: TableStylePreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = remember(preset) { com.example.data.util.TableStylePalette.of(preset) }
    val hdrColor = theme.headerBgArgb?.let { Color(it) } ?: Color.Transparent
    val bandColor = Color(theme.bandRowBgArgb)
    val bdrColor = Color(theme.borderArgb)
    val primary = MaterialTheme.colorScheme.primary
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .border(if (selected) 1.5.dp else 0.7.dp, if (selected) primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp),
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.size(width = 38.dp, height = 22.dp)) {
            val w = size.width
            val h = size.height
            val rh = h / 3f
            drawRect(Color.White)
            if (theme.headerBgArgb != null) {
                drawRect(hdrColor, size = androidx.compose.ui.geometry.Size(w, rh))
            }
            if (preset == TableStylePreset.STRIPED || theme.isDarkHeader) {
                drawRect(bandColor, topLeft = androidx.compose.ui.geometry.Offset(0f, rh), size = androidx.compose.ui.geometry.Size(w, rh))
            }
            if (preset == TableStylePreset.BOOKTABS) {
                drawLine(bdrColor, androidx.compose.ui.geometry.Offset(0f, 1f), androidx.compose.ui.geometry.Offset(w, 1f), 2.2f)
                drawLine(bdrColor, androidx.compose.ui.geometry.Offset(0f, rh), androidx.compose.ui.geometry.Offset(w, rh), 1.1f)
                drawLine(bdrColor, androidx.compose.ui.geometry.Offset(0f, h - 1f), androidx.compose.ui.geometry.Offset(w, h - 1f), 2.2f)
            } else if (preset == TableStylePreset.MINIMAL) {
                drawLine(bdrColor, androidx.compose.ui.geometry.Offset(0f, rh), androidx.compose.ui.geometry.Offset(w, rh), 1.2f)
                drawLine(bdrColor.copy(alpha = 0.45f), androidx.compose.ui.geometry.Offset(0f, rh * 2f), androidx.compose.ui.geometry.Offset(w, rh * 2f), 0.7f)
            } else {
                drawRect(bdrColor, style = androidx.compose.ui.graphics.drawscope.Stroke(1f))
                drawLine(bdrColor, androidx.compose.ui.geometry.Offset(0f, rh), androidx.compose.ui.geometry.Offset(w, rh), 0.9f)
                drawLine(bdrColor, androidx.compose.ui.geometry.Offset(0f, rh * 2f), androidx.compose.ui.geometry.Offset(w, rh * 2f), 0.8f)
                drawLine(bdrColor, androidx.compose.ui.geometry.Offset(w / 2f, 0f), androidx.compose.ui.geometry.Offset(w / 2f, h), 0.8f)
            }
        }
        Text(
            preset.label,
            fontSize = 9.5.sp,
            maxLines = 1,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun TableQuickBar(
    block: DocBlock.Table,
    onAddRow: () -> Unit,
    onRemoveRow: () -> Unit = {},
    onAddCol: () -> Unit,
    onRemoveCol: () -> Unit = {},
    onMergeCells: () -> Unit,
    onUnmergeAll: () -> Unit,
    onRowHeightChange: (Float) -> Unit,
    onBorderWidthChange: (Float) -> Unit,
    onToggleZebra: () -> Unit,
    onSelectStyle: (TableStylePreset) -> Unit = {},
    onSelectBorderStyle: (com.example.data.model.TableBorderStyle) -> Unit = {},
    onToggleHeaderRow: () -> Unit = {},
    onToggleTotalRow: () -> Unit = {},
    onToggleBandedCols: () -> Unit = {},
    onToggleFirstCol: () -> Unit = {},
    onCycleStyle: () -> Unit,
    onSortCol: () -> Unit,
    onInsertFormula: (String) -> Unit,
    onDeleteTable: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = block.rows.size
    val cols = block.rows.maxOfOrNull { it.size } ?: 0
    var activeTab by remember(block.id) { mutableStateOf(0) } // 0 = Design, 1 = Layout
    Surface(
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 268.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            "${rows}×$cols",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    FilterChip(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        label = { Text("Design", fontSize = 11.sp) },
                    )
                    FilterChip(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        label = { Text("Layout", fontSize = 11.sp) },
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDeleteTable) {
                        Icon(Icons.Outlined.DeleteOutline, "Delete table", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Outlined.Close, "Close", modifier = Modifier.size(20.dp))
                    }
                }
            }

            if (activeTab == 0) {
                // Visual MS Word Table Style Gallery
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TableStylePreset.entries.forEach { preset ->
                        TableStylePreviewSwatch(
                            preset = preset,
                            selected = block.stylePreset == preset,
                            onClick = { onSelectStyle(preset) },
                        )
                    }
                }

                // MS Word Table Style Options
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(selected = block.hasHeaderRow, onClick = onToggleHeaderRow, label = { Text("Header", fontSize = 11.sp) })
                    FilterChip(selected = block.hasTotalRow, onClick = onToggleTotalRow, label = { Text("Total Row", fontSize = 11.sp) })
                    FilterChip(selected = block.bandedRows || block.stylePreset == TableStylePreset.STRIPED, onClick = onToggleZebra, label = { Text("Banded Rows", fontSize = 11.sp) })
                    FilterChip(selected = block.bandedColumns, onClick = onToggleBandedCols, label = { Text("Banded Cols", fontSize = 11.sp) })
                    FilterChip(selected = block.highlightFirstCol, onClick = onToggleFirstCol, label = { Text("First Col", fontSize = 11.sp) })
                }

                // Border Style Selector
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Borders:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    com.example.data.model.TableBorderStyle.entries.forEach { bs ->
                        FilterChip(
                            selected = block.borderStyle == bs,
                            onClick = { onSelectBorderStyle(bs) },
                            label = { Text(bs.label, fontSize = 11.sp) },
                        )
                    }
                }

                ThicknessControlRow(
                    label = "Width:",
                    value = block.borderWidthPt,
                    valueRange = 0.3f..4.0f,
                    presets = listOf(0.5f, 1.0f, 1.5f, 2.5f),
                    unitSuffix = "pt",
                    onValueChange = onBorderWidthChange,
                )
            } else {
                // Row / Column Structure + Merge / Split / Sort
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(selected = false, onClick = onAddRow, leadingIcon = { Icon(Icons.Outlined.Add, null, Modifier.size(15.dp)) }, label = { Text("Row", fontSize = 11.sp) })
                    FilterChip(selected = false, onClick = onRemoveRow, label = { Text("−Row", fontSize = 11.sp) })
                    FilterChip(selected = false, onClick = onAddCol, leadingIcon = { Icon(Icons.Outlined.Add, null, Modifier.size(15.dp)) }, label = { Text("Col", fontSize = 11.sp) })
                    FilterChip(selected = false, onClick = onRemoveCol, label = { Text("−Col", fontSize = 11.sp) })
                    FilterChip(selected = false, onClick = onMergeCells, leadingIcon = { Icon(Icons.Outlined.MergeType, null, Modifier.size(15.dp)) }, label = { Text("Merge Row", fontSize = 11.sp) })
                    FilterChip(selected = false, onClick = onUnmergeAll, label = { Text("Unmerge", fontSize = 11.sp) })
                    FilterChip(selected = false, onClick = onSortCol, leadingIcon = { Icon(Icons.Outlined.SortByAlpha, null, Modifier.size(15.dp)) }, label = { Text("Sort", fontSize = 11.sp) })
                }

                // Formula helper chips
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Functions, "Formula", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    listOf("=SUM", "=AVG", "=MIN", "=MAX", "=COUNT").forEach { fn ->
                        TextButton(onClick = { onInsertFormula(fn) }) { Text(fn, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }

                // Row Height presets
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.ViewStream, "Row height", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Height:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf("Auto" to 0f, "28" to 28f, "38" to 38f, "50" to 50f, "68" to 68f).forEach { (lbl, h) ->
                        FilterChip(
                            selected = abs(block.rowHeightDp - h) < 1f,
                            onClick = { onRowHeightChange(h) },
                            label = { Text(lbl, fontSize = 11.sp) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Isolated composable host for the Studio Pro dialogs (Full Color Palette, Offline Calculator,
 * Smart Quick Tools, Scratchpad Notes, and Offline Backup & Restore Points).
 * Extracted from EditorScreen to keep composable method bytecode compact and fast to compose.
 */
@Composable
fun StudioProDialogsHost(
    state: EditorUiState,
    viewModel: EditorViewModel,
    paletteDialogMode: String?,
    onDismissPalette: () -> Unit,
    showCalculator: Boolean,
    onDismissCalculator: () -> Unit,
    showQuickTools: Boolean,
    onDismissQuickTools: () -> Unit,
    onOpenCalculatorFromTools: () -> Unit,
    onOpenSnippetsFromTools: () -> Unit,
    onOpenScratchpadFromTools: () -> Unit,
    onOpenBackupsFromTools: () -> Unit,
    showScratchpad: Boolean,
    onDismissScratchpad: () -> Unit,
    showBackups: Boolean,
    onDismissBackups: () -> Unit,
) {
    val activeOverlayForPalette = state.document.overlays.firstOrNull { it.id == state.selectedOverlayId }
    val activeEqForPalette = state.document.blocks.firstOrNull { it.id == state.activeBlockId } as? DocBlock.Equation
    when (paletteDialogMode) {
        "STROKE" -> if (activeOverlayForPalette != null) {
            FullColorPaletteDialog(
                title = "Stroke / Text Color",
                initialArgb = activeOverlayForPalette.strokeArgb,
                showOpacitySlider = false,
                allowTransparent = false,
                onDismiss = onDismissPalette,
                onApply = { c ->
                    viewModel.updateOverlay(activeOverlayForPalette.copy(strokeArgb = c, textColorArgb = c))
                    onDismissPalette()
                },
            )
        }
        "FILL" -> if (activeOverlayForPalette != null) {
            FullColorPaletteDialog(
                title = "Fill Color & Opacity (0–100%)",
                initialArgb = activeOverlayForPalette.fillArgb,
                showOpacitySlider = true,
                allowTransparent = true,
                onDismiss = onDismissPalette,
                onApply = { c ->
                    viewModel.updateOverlay(activeOverlayForPalette.copy(fillArgb = c))
                    onDismissPalette()
                },
            )
        }
        "EQ_INK" -> if (activeEqForPalette != null) {
            FullColorPaletteDialog(
                title = "Equation Ink Color",
                initialArgb = activeEqForPalette.inkColorArgb ?: 0xFF1F242D.toInt(),
                showOpacitySlider = false,
                allowTransparent = false,
                onDismiss = onDismissPalette,
                onApply = { c ->
                    viewModel.updateEquationBlock(activeEqForPalette.copy(inkColorArgb = c))
                    onDismissPalette()
                },
            )
        }
        "PEN" -> FullColorPaletteDialog(
            title = "Drawing Ink Color",
            initialArgb = state.activeInkColor,
            showOpacitySlider = false,
            allowTransparent = false,
            onDismiss = onDismissPalette,
            onApply = { c ->
                viewModel.setActiveInkColor(c)
                onDismissPalette()
            },
        )
    }

    if (showCalculator) {
        OfflineCalculatorDialog(
            onDismiss = onDismissCalculator,
            onInsertResult = { res ->
                viewModel.insertTextAtCursor(res)
                onDismissCalculator()
            },
        )
    }

    if (showQuickTools) {
        val clip = androidx.compose.ui.platform.LocalClipboardManager.current
        SmartQuickToolsDialog(
            doc = state.document,
            activeParagraphText = state.activeParagraph?.text,
            onTransformActiveParagraph = { transform, label -> viewModel.applySmartTransformToActiveParagraph(transform, label) },
            onConvertAllDocDigits = { toBn -> viewModel.convertAllDocumentDigits(toBn) },
            onCleanEntireDocument = viewModel::cleanDocumentTypography,
            onPastePlainText = {
                clip.getText()?.text?.takeIf { it.isNotEmpty() }?.let { viewModel.insertTextAtCursor(it) }
            },
            onOpenCalculator = onOpenCalculatorFromTools,
            onOpenTemplates = onOpenSnippetsFromTools,
            onOpenScratchpad = onOpenScratchpadFromTools,
            onOpenBackups = onOpenBackupsFromTools,
            onDismiss = onDismissQuickTools,
        )
    }

    if (showScratchpad) {
        QuickScratchpadDialog(
            notes = state.document.scratchpadNotes,
            onSave = viewModel::updateScratchpadNotes,
            onInsertIntoDoc = { txt ->
                viewModel.insertTextAtCursor(txt)
                onDismissScratchpad()
            },
            onDismiss = onDismissScratchpad,
        )
    }

    if (showBackups) {
        BackupRestoreDialog(
            backups = state.backupSnapshots,
            onCreateBackup = { label -> viewModel.createBackupSnapshot(label) },
            onRestoreBackup = { id -> viewModel.restoreBackupSnapshot(id); onDismissBackups() },
            onDeleteBackup = { id -> viewModel.deleteBackupSnapshot(id) },
            onDismiss = onDismissBackups,
        )
    }
}

