package com.example.ui.editor

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.automirrored.outlined.InsertComment
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.Subscript
import androidx.compose.material.icons.outlined.Superscript
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Toc
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.ViewHeadline
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppThemeMode
import com.example.data.model.DividerStyle
import com.example.data.model.DocAlign
import com.example.data.model.EditorViewMode
import com.example.data.model.ListType
import com.example.data.model.PageMarginsPreset
import com.example.data.model.PageOrientation
import com.example.data.model.PageSizePreset
import com.example.data.model.ParagraphKind
import com.example.data.model.RibbonTab
import com.example.ui.theme.AvailableDocFonts
import com.example.ui.theme.DocumentHighlightColors
import com.example.ui.theme.DocumentTextColors
import com.example.ui.theme.PagePaperColors
import com.example.ui.theme.resolveFontFamily

@Composable
fun WordRibbonContainer(
    state: EditorUiState,
    themeMode: AppThemeMode,
    viewModel: EditorViewModel,
    onPickImage: () -> Unit,
    onOpenTablePicker: () -> Unit,
    onOpenDrawing: () -> Unit,
    onOpenLink: () -> Unit,
    onOpenSymbols: () -> Unit,
    onOpenHeaderFooter: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenComments: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenOutline: () -> Unit,
) {
    val activeStyle = state.activeStyle
    val activeP = state.activeParagraph

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outline)

            // Quick Formatting Bar (Word Mobile strip above keyboard)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QuickIconToggle(
                        icon = Icons.Outlined.FormatBold,
                        desc = "Bold",
                        selected = activeStyle.bold,
                        onClick = viewModel::toggleBold,
                    )
                    QuickIconToggle(
                        icon = Icons.Outlined.FormatItalic,
                        desc = "Italic",
                        selected = activeStyle.italic,
                        onClick = viewModel::toggleItalic,
                    )
                    QuickIconToggle(
                        icon = Icons.Outlined.FormatUnderlined,
                        desc = "Underline",
                        selected = activeStyle.underline,
                        onClick = viewModel::toggleUnderline,
                    )
                    QuickIconToggle(
                        icon = Icons.Outlined.FormatStrikethrough,
                        desc = "Strikethrough",
                        selected = activeStyle.strikethrough,
                        onClick = viewModel::toggleStrikethrough,
                    )
                    VerticalMiniDivider()
                    QuickIconToggle(
                        icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                        desc = "Bullets",
                        selected = activeP?.listType == ListType.BULLET,
                        onClick = { viewModel.setListType(ListType.BULLET) },
                    )
                    QuickIconToggle(
                        icon = Icons.Outlined.FormatListNumbered,
                        desc = "Numbered list",
                        selected = activeP?.listType == ListType.NUMBERED,
                        onClick = { viewModel.setListType(ListType.NUMBERED) },
                    )
                    QuickIconToggle(
                        icon = Icons.Outlined.CheckBox,
                        desc = "Checklist",
                        selected = activeP?.listType == ListType.CHECKLIST,
                        onClick = { viewModel.setListType(ListType.CHECKLIST) },
                    )
                    VerticalMiniDivider()
                    QuickIconToggle(
                        icon = Icons.Outlined.Image,
                        desc = "Insert image",
                        selected = false,
                        onClick = onPickImage,
                    )
                    QuickIconToggle(
                        icon = Icons.Outlined.TableChart,
                        desc = "Insert table",
                        selected = false,
                        onClick = onOpenTablePicker,
                    )
                    QuickIconToggle(
                        icon = Icons.AutoMirrored.Outlined.InsertComment,
                        desc = "Comments",
                        selected = false,
                        onClick = onOpenComments,
                    )
                    QuickIconToggle(
                        icon = Icons.AutoMirrored.Outlined.Undo,
                        desc = "Undo",
                        selected = false,
                        enabled = state.canUndo,
                        onClick = viewModel::undo,
                    )
                    QuickIconToggle(
                        icon = Icons.AutoMirrored.Outlined.Redo,
                        desc = "Redo",
                        selected = false,
                        enabled = state.canRedo,
                        onClick = viewModel::redo,
                    )
                }

                // Expand / Collapse Word Ribbon button
                IconButton(
                    onClick = { viewModel.setRibbonExpanded(!state.ribbonExpanded) },
                    modifier = Modifier.testTag("toggle_ribbon_button"),
                ) {
                    Icon(
                        imageVector = if (state.ribbonExpanded) Icons.Outlined.KeyboardArrowDown else Icons.Outlined.KeyboardArrowUp,
                        contentDescription = if (state.ribbonExpanded) "Collapse ribbon" else "Expand ribbon",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            // Expandable Full Microsoft Word Ribbon Drawer
            AnimatedVisibility(
                visible = state.ribbonExpanded,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant)

                    // Ribbon Tab Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        RibbonTab.entries.forEach { tab ->
                            val selected = state.activeRibbonTab == tab
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { viewModel.setRibbonTab(tab) }
                                    .testTag("ribbon_tab_${tab.name.lowercase()}"),
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant)

                    // Ribbon Tab Content
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(236.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        when (state.activeRibbonTab) {
                            RibbonTab.HOME -> HomeRibbonContent(state, viewModel)
                            RibbonTab.INSERT -> InsertRibbonContent(
                                viewModel = viewModel,
                                onPickImage = onPickImage,
                                onOpenTablePicker = onOpenTablePicker,
                                onOpenDrawing = onOpenDrawing,
                                onOpenLink = onOpenLink,
                                onOpenSymbols = onOpenSymbols,
                                onOpenComments = onOpenComments,
                            )
                            RibbonTab.LAYOUT -> LayoutRibbonContent(state, viewModel, onOpenHeaderFooter)
                            RibbonTab.REVIEW -> ReviewRibbonContent(
                                state = state,
                                viewModel = viewModel,
                                onOpenStats = onOpenStats,
                                onOpenComments = onOpenComments,
                                onOpenHistory = onOpenHistory,
                            )
                            RibbonTab.VIEW -> ViewRibbonContent(
                                state = state,
                                themeMode = themeMode,
                                viewModel = viewModel,
                                onOpenOutline = onOpenOutline,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeRibbonContent(state: EditorUiState, viewModel: EditorViewModel) {
    val activeStyle = state.activeStyle
    val activeP = state.activeParagraph
    val currentFont = activeStyle.fontFamily ?: activeP?.defaultFontFamily ?: "Inter"
    val currentSize = (activeStyle.fontSizeSp ?: activeP?.defaultFontSizeSp ?: 14f).toInt()

    // Font family row
    RibbonSectionLabel("Font")
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AvailableDocFonts.forEach { font ->
            FilterChip(
                selected = currentFont == font,
                onClick = { viewModel.setFontFamily(font) },
                label = {
                    Text(
                        text = font,
                        fontFamily = resolveFontFamily(font),
                        fontSize = 12.5.sp,
                    )
                },
            )
        }
    }

    // Font size & character style row
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.changeFontSizeBy(-1f) }) {
                    Icon(Icons.Outlined.Remove, contentDescription = "Decrease font size", modifier = Modifier.size(18.dp))
                }
                Text(
                    text = "$currentSize",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                IconButton(onClick = { viewModel.changeFontSizeBy(1f) }) {
                    Icon(Icons.Outlined.Add, contentDescription = "Increase font size", modifier = Modifier.size(18.dp))
                }
            }
        }
        QuickIconToggle(Icons.Outlined.Superscript, "Superscript", activeStyle.superscript, onClick = viewModel::toggleSuperscript)
        QuickIconToggle(Icons.Outlined.Subscript, "Subscript", activeStyle.subscript, onClick = viewModel::toggleSubscript)
        QuickIconToggle(
            Icons.Outlined.FormatPaint,
            "Format painter",
            state.formatPainterStyle != null,
            onClick = viewModel::toggleFormatPainter,
        )
        QuickIconToggle(Icons.Outlined.FormatClear, "Clear formatting", false, onClick = viewModel::clearFormatting)
        QuickIconToggle(Icons.Outlined.FindReplace, "Find and replace", state.findBarVisible) {
            viewModel.setFindBarVisible(!state.findBarVisible)
        }
    }

    // Case transform chips
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("UPPER", "lower", "Title").forEach { mode ->
            FilterChip(
                selected = false,
                onClick = { viewModel.transformCase(mode) },
                label = { Text(mode, fontSize = 12.sp) },
            )
        }
    }

    // Text Color
    RibbonSectionLabel("Font Color")
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.FormatColorText, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        DocumentTextColors.forEach { argb ->
            val selected = activeStyle.colorArgb == argb
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (selected) 2.5.dp else 0.8.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = CircleShape,
                    )
                    .clickable { viewModel.setTextColor(argb) },
            )
        }
    }

    // Highlight Color
    RibbonSectionLabel("Highlight")
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.FormatColorFill, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        DocumentHighlightColors.forEach { argb ->
            val isNone = argb == 0
            val selected = if (isNone) activeStyle.highlightArgb == null else activeStyle.highlightArgb == argb
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (isNone) MaterialTheme.colorScheme.surfaceVariant else Color(argb))
                    .border(
                        width = if (selected) 2.5.dp else 0.8.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = CircleShape,
                    )
                    .clickable { viewModel.setHighlightColor(argb) },
                contentAlignment = Alignment.Center,
            ) {
                if (isNone) Text("×", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    // Alignment & Indent
    RibbonSectionLabel("Paragraph")
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QuickIconToggle(Icons.AutoMirrored.Outlined.FormatAlignLeft, "Align left", activeP?.align == DocAlign.LEFT) { viewModel.setAlignment(DocAlign.LEFT) }
        QuickIconToggle(Icons.Outlined.FormatAlignCenter, "Align center", activeP?.align == DocAlign.CENTER) { viewModel.setAlignment(DocAlign.CENTER) }
        QuickIconToggle(Icons.AutoMirrored.Outlined.FormatAlignRight, "Align right", activeP?.align == DocAlign.RIGHT) { viewModel.setAlignment(DocAlign.RIGHT) }
        QuickIconToggle(Icons.Outlined.FormatAlignJustify, "Justify", activeP?.align == DocAlign.JUSTIFY) { viewModel.setAlignment(DocAlign.JUSTIFY) }
        VerticalMiniDivider()
        QuickIconToggle(Icons.AutoMirrored.Outlined.FormatIndentDecrease, "Decrease indent", false) { viewModel.changeIndent(-1) }
        QuickIconToggle(Icons.AutoMirrored.Outlined.FormatIndentIncrease, "Increase indent", false) { viewModel.changeIndent(1) }
    }

    // Line spacing
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(1.1f to "1.0", 1.35f to "1.15", 1.6f to "1.5", 2.0f to "2.0").forEach { (value, label) ->
            FilterChip(
                selected = activeP != null && kotlin.math.abs(activeP.lineSpacingMultiplier - value) < 0.08f,
                onClick = { viewModel.setLineSpacing(value) },
                label = { Text(label, fontSize = 12.sp) },
            )
        }
    }

    // Heading Styles
    RibbonSectionLabel("Styles")
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ParagraphKind.entries.forEach { kind ->
            FilterChip(
                selected = activeP?.kind == kind,
                onClick = { viewModel.setParagraphKind(kind) },
                label = { Text(kind.label, fontSize = 12.sp) },
            )
        }
    }
}

@Composable
private fun InsertRibbonContent(
    viewModel: EditorViewModel,
    onPickImage: () -> Unit,
    onOpenTablePicker: () -> Unit,
    onOpenDrawing: () -> Unit,
    onOpenLink: () -> Unit,
    onOpenSymbols: () -> Unit,
    onOpenComments: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RibbonActionTile(Icons.Outlined.InsertPageBreak, "Page Break", Modifier.weight(1f), viewModel::insertPageBreak)
            RibbonActionTile(Icons.Outlined.TableChart, "Table", Modifier.weight(1f), onOpenTablePicker)
            RibbonActionTile(Icons.Outlined.Image, "Picture", Modifier.weight(1f), onPickImage)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RibbonActionTile(Icons.Outlined.Draw, "Draw", Modifier.weight(1f), onOpenDrawing)
            RibbonActionTile(Icons.Outlined.Link, "Link", Modifier.weight(1f), onOpenLink)
            RibbonActionTile(Icons.AutoMirrored.Outlined.InsertComment, "Comment", Modifier.weight(1f), onOpenComments)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RibbonActionTile(Icons.Outlined.HorizontalRule, "Line", Modifier.weight(1f)) { viewModel.insertDivider(DividerStyle.SOLID) }
            RibbonActionTile(Icons.Outlined.FormatQuote, "Quote", Modifier.weight(1f), viewModel::insertQuote)
            RibbonActionTile(Icons.Outlined.Title, "Callout", Modifier.weight(1f), viewModel::insertCallout)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RibbonActionTile(Icons.Outlined.CalendarToday, "Date", Modifier.weight(1f), viewModel::insertDateStamp)
            RibbonActionTile(Icons.Outlined.Schedule, "Time", Modifier.weight(1f), viewModel::insertTimeStamp)
            RibbonActionTile(Icons.Outlined.Functions, "Symbol", Modifier.weight(1f), onOpenSymbols)
        }
    }
}

@Composable
private fun LayoutRibbonContent(
    state: EditorUiState,
    viewModel: EditorViewModel,
    onOpenHeaderFooter: () -> Unit,
) {
    val setup = state.document.pageSetup

    RibbonSectionLabel("Margins")
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PageMarginsPreset.entries.forEach { preset ->
            FilterChip(
                selected = setup.margins == preset,
                onClick = { viewModel.updatePageSetup { it.copy(margins = preset) } },
                label = { Text(preset.label, fontSize = 12.sp) },
            )
        }
    }

    RibbonSectionLabel("Orientation")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PageOrientation.entries.forEach { o ->
            FilterChip(
                selected = setup.orientation == o,
                onClick = { viewModel.updatePageSetup { it.copy(orientation = o) } },
                label = { Text(o.label, fontSize = 12.sp) },
            )
        }
    }

    RibbonSectionLabel("Size")
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PageSizePreset.entries.forEach { s ->
            FilterChip(
                selected = setup.pageSize == s,
                onClick = { viewModel.updatePageSetup { it.copy(pageSize = s) } },
                label = { Text(s.label, fontSize = 12.sp) },
            )
        }
    }

    RibbonSectionLabel("Page Color")
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = setup.pageColorArgb == null,
            onClick = { viewModel.updatePageSetup { it.copy(pageColorArgb = null) } },
            label = { Text("Auto", fontSize = 12.sp) },
        )
        PagePaperColors.forEach { argb ->
            val selected = setup.pageColorArgb == argb
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (selected) 2.5.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = CircleShape,
                    )
                    .clickable { viewModel.updatePageSetup { it.copy(pageColorArgb = argb) } },
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RibbonActionTile(Icons.Outlined.TextFields, "Header / Footer", Modifier.weight(1f), onOpenHeaderFooter)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.weight(1f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Page #", style = MaterialTheme.typography.labelMedium)
                Switch(
                    checked = setup.showPageNumbers,
                    onCheckedChange = { checked -> viewModel.updatePageSetup { it.copy(showPageNumbers = checked) } },
                )
            }
        }
    }
}

@Composable
private fun ReviewRibbonContent(
    state: EditorUiState,
    viewModel: EditorViewModel,
    onOpenStats: () -> Unit,
    onOpenComments: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RibbonActionTile(Icons.Outlined.Spellcheck, "Word Count", Modifier.weight(1f)) {
                viewModel.runProofingCheck()
                onOpenStats()
            }
            RibbonActionTile(Icons.Outlined.VolumeUp, if (state.isSpeaking) "Stop Audio" else "Read Aloud", Modifier.weight(1f), viewModel::toggleReadAloud)
            RibbonActionTile(Icons.Outlined.Search, "Find", Modifier.weight(1f)) { viewModel.setFindBarVisible(true) }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RibbonActionTile(Icons.AutoMirrored.Outlined.InsertComment, "Comments (${state.document.comments.size})", Modifier.weight(1f), onOpenComments)
            RibbonActionTile(Icons.Outlined.History, "History", Modifier.weight(1f), onOpenHistory)
            RibbonActionTile(
                Icons.Outlined.TrackChanges,
                if (state.document.trackChangesEnabled) "Tracking On" else "Track Off",
                Modifier.weight(1f),
                viewModel::toggleTrackChanges,
            )
        }
    }
}

@Composable
private fun ViewRibbonContent(
    state: EditorUiState,
    themeMode: AppThemeMode,
    viewModel: EditorViewModel,
    onOpenOutline: () -> Unit,
) {
    RibbonSectionLabel("Layout Mode")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        EditorViewMode.entries.forEach { mode ->
            val icon = when (mode) {
                EditorViewMode.MOBILE -> Icons.Outlined.ViewHeadline
                EditorViewMode.PRINT -> Icons.Outlined.Toc
                EditorViewMode.READING -> Icons.Outlined.MenuBook
            }
            FilterChip(
                selected = state.viewMode == mode,
                onClick = { viewModel.setViewMode(mode) },
                leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text(mode.label, fontSize = 12.sp) },
            )
        }
    }

    RibbonSectionLabel("Reading Theme")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
            AppThemeMode.LIGHT to Icons.Outlined.LightMode,
            AppThemeMode.SEPIA to Icons.Outlined.WbSunny,
            AppThemeMode.DARK to Icons.Outlined.DarkMode,
        ).forEach { (mode, icon) ->
            FilterChip(
                selected = themeMode == mode,
                onClick = { viewModel.setThemeMode(mode) },
                leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text(mode.label, fontSize = 12.sp) },
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Zoom ${(state.zoomPercent * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
        Slider(
            value = state.zoomPercent,
            onValueChange = viewModel::setZoom,
            valueRange = 0.75f..1.5f,
            modifier = Modifier.weight(1f),
        )
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RibbonActionTile(
            Icons.Outlined.Straighten,
            if (state.document.pageSetup.showRuler) "Hide Ruler" else "Show Ruler",
            Modifier.weight(1f),
        ) { viewModel.updatePageSetup { it.copy(showRuler = !it.showRuler) } }
        RibbonActionTile(Icons.Outlined.Toc, "Outline", Modifier.weight(1f), onOpenOutline)
    }
}

@Composable
private fun QuickIconToggle(
    icon: ImageVector,
    desc: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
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
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun RibbonActionTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(PaddingValues(horizontal = 10.dp, vertical = 10.dp)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
private fun RibbonSectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun VerticalMiniDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .width(1.dp)
            .height(22.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}
