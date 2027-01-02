package com.example.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.outlined.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.InsertComment
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.BorderOuter
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NoteAlt
import androidx.compose.material.icons.outlined.Preview
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SnippetFolder
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.Subscript
import androidx.compose.material.icons.outlined.Superscript
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Toc
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.ViewHeadline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppThemeMode
import com.example.data.model.BulletGlyph
import com.example.data.model.CitationStyle
import com.example.data.model.DividerStyle
import com.example.data.model.DocAlign
import com.example.data.model.EditorToolMode
import com.example.data.model.EditorViewMode
import com.example.data.model.InkTool
import com.example.data.model.ListType
import com.example.data.model.NumberingStyle
import com.example.data.model.PageMarginsPreset
import com.example.data.model.PageNumberAlign
import com.example.data.model.PageOrientation
import com.example.data.model.PageSizePreset
import com.example.data.model.ParagraphBorderStyle
import com.example.data.model.ParagraphKind
import com.example.data.model.RibbonTab
import com.example.data.model.StationeryStyle
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Palette
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalUiStrings
import com.example.ui.theme.DocFontSpecs
import com.example.ui.theme.DocumentHighlightColors
import com.example.ui.theme.DocumentTextColors
import com.example.ui.theme.FontCategory
import com.example.ui.theme.PagePaperColors
import com.example.ui.theme.resolveFontFamily

private val RubberSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioMediumBouncy,
    stiffness = Spring.StiffnessMediumLow,
)

@Composable
fun WordRibbonContainer(
    state: EditorUiState,
    themeMode: AppThemeMode,
    viewModel: EditorViewModel,
    onPickImage: () -> Unit,
    onOpenTablePicker: () -> Unit,
    onOpenDrawing: () -> Unit,
    onOpenShapes: () -> Unit,
    onOpenSignatures: () -> Unit,
    onOpenChart: () -> Unit,
    onOpenDiagram: () -> Unit,
    onOpenEquation: () -> Unit,
    onOpenCover: () -> Unit,
    onOpenFootnotes: () -> Unit,
    onOpenSnippets: () -> Unit,
    onOpenClipboard: () -> Unit,
    onOpenLink: () -> Unit,
    onOpenSymbols: () -> Unit,
    onOpenHeaderFooter: () -> Unit,
    onOpenCustomLayout: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenComments: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenOutline: () -> Unit,
    onOpenLayers: () -> Unit,
    onStartDictation: () -> Unit,
    onOpenThemes: () -> Unit = {},
    onOpenWatermark: () -> Unit = {},
    onOpenGoTo: () -> Unit = {},
    onOpenParaTools: () -> Unit = {},
    onOpenReviewingPane: () -> Unit = {},
    onOpenImmersiveReader: () -> Unit = {},
    onExportGalleryBatch: () -> Unit = {},
    onOpenQuickTools: () -> Unit = {},
    onOpenCalculator: () -> Unit = {},
    onOpenScratchpad: () -> Unit = {},
    onOpenBackups: () -> Unit = {},
    onExportInkPng: () -> Unit = {},
    onOpenInkColorPalette: () -> Unit = {},
    onRepairAiMath: () -> Unit = {},
    onAddBlankPage: () -> Unit = {},
    onOpenPageDesign: () -> Unit = {},
) {
    val activeStyle = state.activeStyle
    val activeP = state.activeParagraph
    val s = LocalUiStrings.current

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outlineVariant)

            // Quick Formatting Bar (above keyboard — elastic active feedback!)
            Row(
                modifier = Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QuickIconToggle(
                        icon = Icons.Outlined.Draw,
                        desc = s.inkMode,
                        selected = state.toolMode == EditorToolMode.INK,
                        onClick = {
                            viewModel.setToolMode(if (state.toolMode == EditorToolMode.INK) EditorToolMode.TEXT else EditorToolMode.INK)
                        },
                    )
                    QuickIconToggle(
                        icon = Icons.Outlined.Layers,
                        desc = "Layers",
                        selected = false,
                        onClick = onOpenLayers,
                    )
                    VerticalMiniDivider()
                    QuickIconToggle(Icons.Outlined.FormatBold, "Bold", activeStyle.bold, onClick = viewModel::toggleBold)
                    QuickIconToggle(Icons.Outlined.FormatItalic, "Italic", activeStyle.italic, onClick = viewModel::toggleItalic)
                    QuickIconToggle(Icons.Outlined.FormatUnderlined, "Underline", activeStyle.underline, onClick = viewModel::toggleUnderline)
                    QuickIconToggle(Icons.Outlined.FormatStrikethrough, "Strike", activeStyle.strikethrough, onClick = viewModel::toggleStrikethrough)
                    VerticalMiniDivider()
                    QuickIconToggle(Icons.AutoMirrored.Outlined.FormatListBulleted, "Bullets", activeP?.listType == ListType.BULLET) { viewModel.setListType(ListType.BULLET) }
                    QuickIconToggle(Icons.Outlined.FormatListNumbered, "Numbers", activeP?.listType == ListType.NUMBERED) { viewModel.setListType(ListType.NUMBERED) }
                    QuickIconToggle(Icons.Outlined.CheckBox, "Checklist", activeP?.listType == ListType.CHECKLIST) { viewModel.setListType(ListType.CHECKLIST) }
                    VerticalMiniDivider()
                    QuickIconToggle(Icons.Outlined.Category, s.shape, false, onClick = onOpenShapes)
                    QuickIconToggle(Icons.Outlined.Image, s.picture, false, onClick = onPickImage)
                    QuickIconToggle(Icons.Outlined.TableChart, s.table, false, onClick = onOpenTablePicker)
                    QuickIconToggle(Icons.AutoMirrored.Outlined.InsertComment, s.comments, false, onClick = onOpenComments)
                    QuickIconToggle(Icons.AutoMirrored.Outlined.Undo, s.undo, false, enabled = state.canUndo, onClick = viewModel::undo)
                    QuickIconToggle(Icons.AutoMirrored.Outlined.Redo, s.redo, false, enabled = state.canRedo, onClick = viewModel::redo)
                }

                IconButton(
                    onClick = { viewModel.setRibbonExpanded(!state.ribbonExpanded) },
                    modifier = Modifier.testTag("toggle_ribbon_button"),
                ) {
                    val rot by animateFloatAsState(
                        targetValue = if (state.ribbonExpanded) 180f else 0f,
                        animationSpec = RubberSpring,
                        label = "ribbon_chevron_rot",
                    )
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowUp,
                        contentDescription = if (state.ribbonExpanded) "Collapse ribbon" else "Expand ribbon",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.graphicsLayer { rotationZ = rot },
                    )
                }
            }

            // Smooth spring-damped expandable drawer (decoupled from imePadding fighting!)
            AnimatedVisibility(
                visible = state.ribbonExpanded,
                enter = expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)),
                exit = shrinkVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant)

                    // Rubber-elastic Ribbon Tab Strip
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        RibbonTab.entries.forEach { tab ->
                            val selected = state.activeRibbonTab == tab
                            val lbl = when (tab) {
                                RibbonTab.HOME -> s.tabHome
                                RibbonTab.INSERT -> s.tabInsert
                                RibbonTab.DRAW -> s.tabDraw
                                RibbonTab.LAYOUT -> s.tabLayout
                                RibbonTab.REVIEW -> s.tabReview
                                RibbonTab.VIEW -> s.tabView
                            }
                            val bgColor by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "tab_bg",
                            )
                            val txtColor by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                label = "tab_txt",
                            )
                            val tabScale by animateFloatAsState(
                                targetValue = if (selected) 1.05f else 0.96f,
                                animationSpec = RubberSpring,
                                label = "tab_scale",
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = bgColor,
                                modifier = Modifier
                                    .graphicsLayer {
                                        scaleX = tabScale
                                        scaleY = tabScale
                                    }
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { viewModel.setRibbonTab(tab) }
                                    .testTag("ribbon_tab_${tab.name.lowercase()}"),
                            ) {
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                                    color = txtColor,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(178.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        when (state.activeRibbonTab) {
                            RibbonTab.HOME -> MsWordHomeRibbonContent(state, viewModel, onOpenSnippets, onOpenClipboard, onOpenGoTo, onOpenParaTools)
                            RibbonTab.INSERT -> MsWordInsertRibbonContent(
                                state = state,
                                viewModel = viewModel,
                                onPickImage = onPickImage,
                                onOpenTablePicker = onOpenTablePicker,
                                onOpenDrawing = onOpenDrawing,
                                onOpenShapes = onOpenShapes,
                                onOpenSignatures = onOpenSignatures,
                                onOpenEquation = onOpenEquation,
                                onOpenCover = onOpenCover,
                                onOpenFootnotes = onOpenFootnotes,
                                onOpenSnippets = onOpenSnippets,
                                onOpenLink = onOpenLink,
                                onOpenSymbols = onOpenSymbols,
                                onOpenHeaderFooter = onOpenHeaderFooter,
                                onOpenComments = onOpenComments,
                                onAddBlankPage = onAddBlankPage,
                            )
                            RibbonTab.DRAW -> DrawRibbonContent(state, viewModel, onOpenDrawing, onOpenShapes, onOpenSignatures, onOpenLayers, onExportInkPng, onOpenInkColorPalette)
                            RibbonTab.LAYOUT -> MsWordLayoutRibbonContent(
                                state = state,
                                viewModel = viewModel,
                                onOpenHeaderFooter = onOpenHeaderFooter,
                                onOpenCustomLayout = onOpenCustomLayout,
                                onOpenThemes = onOpenThemes,
                                onOpenWatermark = onOpenWatermark,
                                onOpenPageDesign = onOpenPageDesign,
                                onOpenLayers = onOpenLayers,
                                onOpenParaTools = onOpenParaTools,
                                onAddBlankPage = onAddBlankPage,
                            )
                            RibbonTab.REVIEW -> ReviewRibbonContent(state, viewModel, onOpenStats, onOpenComments, onOpenHistory, onOpenFootnotes, onStartDictation, onOpenReviewingPane, onOpenQuickTools, onOpenCalculator, onOpenScratchpad, onOpenBackups, onRepairAiMath)
                            RibbonTab.VIEW -> ViewRibbonContent(state, themeMode, viewModel, onOpenOutline, onOpenLayers, onOpenImmersiveReader, onExportGalleryBatch)
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun DrawRibbonContent(
    state: EditorUiState,
    viewModel: EditorViewModel,
    onOpenDrawing: () -> Unit,
    onOpenShapes: () -> Unit,
    onOpenSignatures: () -> Unit,
    onOpenLayers: () -> Unit,
    onExportInkPng: () -> Unit = {},
    onOpenInkColorPalette: () -> Unit = {},
) {
    val s = LocalUiStrings.current
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected = state.toolMode == EditorToolMode.TEXT, onClick = { viewModel.setToolMode(EditorToolMode.TEXT) }, label = { Text(s.textMode) })
        FilterChip(selected = state.toolMode == EditorToolMode.INK, onClick = { viewModel.setToolMode(EditorToolMode.INK) }, label = { Text(s.inkMode) })
        FilterChip(selected = state.toolMode == EditorToolMode.OVERLAY, onClick = { viewModel.setToolMode(EditorToolMode.OVERLAY) }, label = { Text(s.overlayMode) })
    }
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(
            selected = state.straightLineSnap,
            onClick = viewModel::toggleStraightLineSnap,
            leadingIcon = { Icon(Icons.Outlined.HorizontalRule, null, Modifier.size(15.dp)) },
            label = { Text("Line Snap", fontSize = 11.5.sp) },
        )
        InkTool.entries.forEach { tool ->
            FilterChip(
                selected = state.toolMode == EditorToolMode.INK && state.activeInkTool == tool,
                onClick = { viewModel.setActiveInkTool(tool) },
                label = { Text(tool.label, fontSize = 11.5.sp) },
            )
        }
    }
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FilterChip(
            selected = false,
            onClick = onOpenInkColorPalette,
            leadingIcon = { Icon(Icons.Outlined.Palette, null, Modifier.size(15.dp)) },
            label = { Text("Palette", fontSize = 11.sp) },
        )
        listOf(0xFF1F242D.toInt(), 0xFF2B579A.toInt(), 0xFF9E3B3B.toInt(), 0xFF2E6B47.toInt(), 0xFFF2C94C.toInt(), 0xFF7B4DA0.toInt(), 0xFFE67E22.toInt()).forEach { c ->
            Box(
                modifier = Modifier.minimumInteractiveComponentSize().size(28.dp).clip(CircleShape).background(Color(c))
                    .border(if (state.activeInkColor == c) 2.5.dp else 1.dp, if (state.activeInkColor == c) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                    .clickable { viewModel.setActiveInkColor(c) },
            )
        }
    }
    // Brush width presets + continuous thickness slider
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Brush:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        listOf(2f, 4f, 8f, 16f, 24f).forEach { w ->
            val sel = kotlin.math.abs(state.activeInkWidth - w) < 0.8f
            FilterChip(
                selected = sel,
                onClick = { viewModel.setActiveInkWidth(w) },
                label = { Text("${w.toInt()}pt", fontSize = 11.sp) },
            )
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("W ${state.activeInkWidth.toInt()}", style = MaterialTheme.typography.labelSmall)
        Slider(value = state.activeInkWidth, onValueChange = viewModel::setActiveInkWidth, valueRange = 1.5f..36f, modifier = Modifier.weight(1f))
        Text("${(state.activeInkOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
        Slider(value = state.activeInkOpacity, onValueChange = viewModel::setActiveInkOpacity, valueRange = 0.1f..1f, modifier = Modifier.weight(1f))
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        RibbonActionTile(Icons.AutoMirrored.Outlined.Undo, s.undo, Modifier.weight(1f), viewModel::undoLastStroke)
        RibbonActionTile(Icons.Outlined.FormatClear, s.clear, Modifier.weight(1f)) { viewModel.clearPageInk(state.activePdfPageIndex) }
        RibbonActionTile(Icons.Outlined.Layers, "Layers", Modifier.weight(1f), onOpenLayers)
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        RibbonActionTile(Icons.Outlined.Draw, s.drawPad, Modifier.weight(1f), onOpenDrawing)
        RibbonActionTile(Icons.Outlined.Category, s.shape, Modifier.weight(1f), onOpenShapes)
        RibbonActionTile(Icons.Outlined.Brush, s.signature, Modifier.weight(1f), onOpenSignatures)
        RibbonActionTile(Icons.Outlined.Image, "Ink PNG", Modifier.weight(1f), onExportInkPng)
    }
}


@Composable
private fun ReviewRibbonContent(
    state: EditorUiState,
    viewModel: EditorViewModel,
    onOpenStats: () -> Unit,
    onOpenComments: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenFootnotes: () -> Unit,
    onStartDictation: () -> Unit,
    onOpenReviewingPane: () -> Unit = {},
    onOpenQuickTools: () -> Unit = {},
    onOpenCalculator: () -> Unit = {},
    onOpenScratchpad: () -> Unit = {},
    onOpenBackups: () -> Unit = {},
    onRepairAiMath: () -> Unit = {},
) {
    val s = LocalUiStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RibbonActionTile(Icons.Outlined.Spellcheck, s.wordCount, Modifier.weight(1f)) { viewModel.runProofingCheck(); onOpenStats() }
            RibbonActionTile(Icons.Outlined.Search, s.findReplace, Modifier.weight(1f)) { viewModel.setFindBarVisible(true) }
            RibbonActionTile(Icons.Outlined.Functions, "AI Clean", Modifier.weight(1f), onRepairAiMath)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RibbonActionTile(Icons.AutoMirrored.Outlined.InsertComment, "${s.comments} (${state.document.comments.size})", Modifier.weight(1f), onOpenComments)
            RibbonActionTile(Icons.Outlined.TrackChanges, if (state.document.trackChangesEnabled) s.trackOn else s.trackOff, Modifier.weight(1f), viewModel::toggleTrackChanges)
            RibbonActionTile(Icons.Outlined.History, s.history, Modifier.weight(1f), onOpenHistory)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RibbonActionTile(Icons.Outlined.VolumeUp, if (state.isSpeaking) s.stopAudio else s.readAloud, Modifier.weight(1f), viewModel::toggleReadAloud)
            RibbonActionTile(Icons.Outlined.Mic, s.dictate, Modifier.weight(1f), onStartDictation)
            RibbonActionTile(Icons.Outlined.Calculate, "Calculator", Modifier.weight(1f), onOpenCalculator)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RibbonActionTile(Icons.Outlined.BookmarkBorder, s.bookmarks, Modifier.weight(1f), onOpenFootnotes)
            RibbonActionTile(Icons.Outlined.EditNote, "Scratchpad", Modifier.weight(1f), onOpenScratchpad)
            RibbonActionTile(
                if (state.document.markedAsFinal) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                if (state.document.markedAsFinal) "Final On" else "Mark Final",
                Modifier.weight(1f),
            ) { viewModel.setMarkedAsFinal(!state.document.markedAsFinal) }
        }
    }
}

@Composable
private fun ViewRibbonContent(
    state: EditorUiState,
    themeMode: AppThemeMode,
    viewModel: EditorViewModel,
    onOpenOutline: () -> Unit,
    onOpenLayers: () -> Unit,
    onOpenImmersiveReader: () -> Unit = {},
    onExportGalleryBatch: () -> Unit = {},
) {
    val s = LocalUiStrings.current
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        // VIEWS (matching MS Word: Read Mode, Print Layout, Web Layout, Outline, Preview)
        RibbonSectionLabel("VIEWS")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            FilterChip(
                selected = state.viewMode == EditorViewMode.READING,
                onClick = { viewModel.setViewMode(EditorViewMode.READING) },
                leadingIcon = { Icon(Icons.Outlined.MenuBook, null, Modifier.size(15.dp)) },
                label = { Text("Read", fontSize = 11.sp) },
                modifier = Modifier.weight(1f),
            )
            FilterChip(
                selected = state.viewMode == EditorViewMode.PRINT,
                onClick = { viewModel.setViewMode(EditorViewMode.PRINT) },
                leadingIcon = { Icon(Icons.Outlined.Toc, null, Modifier.size(15.dp)) },
                label = { Text("Print", fontSize = 11.sp) },
                modifier = Modifier.weight(1f),
            )
            FilterChip(
                selected = state.viewMode == EditorViewMode.MOBILE,
                onClick = { viewModel.setViewMode(EditorViewMode.MOBILE) },
                leadingIcon = { Icon(Icons.Outlined.ViewHeadline, null, Modifier.size(15.dp)) },
                label = { Text("Web", fontSize = 11.sp) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            RibbonActionTile(Icons.Outlined.Toc, "Outline", Modifier.weight(1f), onOpenOutline)
            RibbonActionTile(Icons.Outlined.Preview, s.preview, Modifier.weight(1f)) { viewModel.setShowPreviewScreen(true) }
            if (state.document.sourcePdfFile != null) {
                RibbonActionTile(Icons.Outlined.ViewColumn, s.pageOrganizer, Modifier.weight(1f)) { viewModel.setShowOrganizerScreen(true) }
            }
        }

        // IMMERSIVE (Focus + Immersive Reader)
        RibbonSectionLabel("IMMERSIVE")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            RibbonActionTile(Icons.Outlined.Visibility, if (state.focusMode) "Exit Focus" else "Focus Mode", Modifier.weight(1f), viewModel::toggleFocusMode)
            RibbonActionTile(Icons.Outlined.MenuBook, "Immersive Reader", Modifier.weight(1f), onOpenImmersiveReader)
        }

        // PAGE MOVEMENT (Vertical vs Single Page)
        RibbonSectionLabel("PAGE MOVEMENT")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            FilterChip(
                selected = !state.singlePageMode,
                onClick = { viewModel.setSinglePageMode(false) },
                label = { Text("Vertical Scroll", fontSize = 11.sp) },
                modifier = Modifier.weight(1f),
            )
            FilterChip(
                selected = state.singlePageMode,
                onClick = { viewModel.setSinglePageMode(true) },
                label = { Text("Single Page", fontSize = 11.sp) },
                modifier = Modifier.weight(1f),
            )
        }

        // SHOW (Ruler, Gridlines, Navigation Pane, Layers checkboxes — matching MS Word screenshot!)
        RibbonSectionLabel("SHOW")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            FilterChip(
                selected = state.document.pageSetup.showRuler,
                onClick = { viewModel.updatePageSetup { it.copy(showRuler = !it.showRuler) } },
                leadingIcon = { Icon(Icons.Outlined.Straighten, null, Modifier.size(15.dp)) },
                label = { Text(s.ruler, fontSize = 11.sp) },
                modifier = Modifier.weight(1f),
            )
            FilterChip(
                selected = state.document.pageSetup.showGridlines,
                onClick = { viewModel.updatePageSetup { it.copy(showGridlines = !it.showGridlines) } },
                leadingIcon = { Icon(Icons.Outlined.GridOn, null, Modifier.size(15.dp)) },
                label = { Text(s.gridlines, fontSize = 11.sp) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            RibbonActionTile(Icons.Outlined.Toc, "Nav Pane", Modifier.weight(1f), onOpenOutline)
            RibbonActionTile(Icons.Outlined.Layers, "Layers", Modifier.weight(1f), onOpenLayers)
            RibbonActionTile(Icons.Outlined.Image, "Save PNGs", Modifier.weight(1f), onExportGalleryBatch)
        }

        // ZOOM (100%, One Page, Page Width + continuous slider + presets)
        RibbonSectionLabel("${s.zoom} (${(state.zoomPercent * 100).toInt()}%)")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            FilterChip(selected = kotlin.math.abs(state.zoomPercent - 1f) < 0.04f, onClick = { viewModel.setZoom(1f) }, label = { Text("100%", fontSize = 11.sp) }, modifier = Modifier.weight(1f))
            FilterChip(selected = kotlin.math.abs(state.zoomPercent - 0.75f) < 0.04f, onClick = { viewModel.setZoom(0.75f) }, label = { Text("One Page", fontSize = 11.sp) }, modifier = Modifier.weight(1f))
            FilterChip(selected = kotlin.math.abs(state.zoomPercent - 1.25f) < 0.04f, onClick = { viewModel.setZoom(1.25f) }, label = { Text("Page Width", fontSize = 11.sp) }, modifier = Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Slider(value = state.zoomPercent, onValueChange = viewModel::setZoom, valueRange = 0.5f..2.0f, modifier = Modifier.weight(1f))
            TextButton(onClick = { viewModel.setZoom(1f) }) {
                Icon(Icons.Outlined.FitScreen, null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(3.dp))
                Text("Fit", fontSize = 11.sp)
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { z ->
                FilterChip(
                    selected = kotlin.math.abs(state.zoomPercent - z) < 0.04f,
                    onClick = { viewModel.setZoom(z) },
                    label = { Text("${(z * 100).toInt()}%", fontSize = 11.sp) },
                )
            }
        }

        // APPEARANCE & LANGUAGE
        RibbonSectionLabel("${s.theme} & ${s.language}")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(AppThemeMode.LIGHT to Icons.Outlined.LightMode, AppThemeMode.SEPIA to Icons.Outlined.WbSunny, AppThemeMode.DARK to Icons.Outlined.DarkMode).forEach { (mode, icon) ->
                FilterChip(selected = themeMode == mode, onClick = { viewModel.setThemeMode(mode) }, leadingIcon = { Icon(icon, null, modifier = Modifier.size(15.dp)) }, label = { Text(mode.label, fontSize = 10.5.sp) }, modifier = Modifier.weight(1f))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AppLanguage.entries.forEach { lang ->
                FilterChip(
                    selected = s.lang == lang,
                    onClick = { viewModel.setLanguage(lang) },
                    leadingIcon = { Icon(Icons.Outlined.Language, null, modifier = Modifier.size(15.dp)) },
                    label = { Text(lang.label, fontSize = 11.5.sp) },
                )
            }
        }
    }
}

@Composable
private fun QuickIconToggle(icon: ImageVector, desc: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "qt_bg",
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = RubberSpring,
        label = "qt_scale",
    )
    val tint = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .padding(2.dp)
            .size(36.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = tint, modifier = Modifier.size(20.dp)) }
}

@Composable
private fun RibbonActionTile(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = modifier.minimumInteractiveComponentSize().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick),
    ) {
        Row(modifier = Modifier.padding(PaddingValues(horizontal = 8.dp, vertical = 9.dp)), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun RibbonSectionLabel(text: String) {
    Text(text = text.uppercase(), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun VerticalMiniDivider() {
    Box(modifier = Modifier.padding(horizontal = 4.dp).width(1.dp).height(22.dp).background(MaterialTheme.colorScheme.outlineVariant))
}
