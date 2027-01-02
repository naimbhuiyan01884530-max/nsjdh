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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.outlined.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.BorderAll
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatLineSpacing
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SnippetFolder
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.Subscript
import androidx.compose.material.icons.outlined.Superscript
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.BulletGlyph
import com.example.data.model.DocAlign
import com.example.data.model.ListType
import com.example.data.model.NumberingStyle
import com.example.data.model.ParagraphBorderStyle
import com.example.data.model.ParagraphKind
import com.example.data.model.TextEffectStyle
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalUiStrings
import com.example.ui.theme.DocFontSpecs
import com.example.ui.theme.DocumentHighlightColors
import com.example.ui.theme.DocumentTextColors
import com.example.ui.theme.FontCategory
import com.example.ui.theme.resolveFontFamily

private val FontSizeOptions = listOf(8, 9, 10, 11, 12, 14, 16, 18, 20, 22, 24, 28, 32, 36, 48)
private val LineSpacingOptions = listOf(
    1.0f to "1.0",
    1.15f to "1.15",
    1.5f to "1.5",
    2.0f to "2.0",
    2.5f to "2.5",
    3.0f to "3.0",
)

@Composable
private fun CompactRibbonIconBtn(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val tint = (if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
        .copy(alpha = if (enabled) 1f else 0.35f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(32.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun DropdownChipBox(
    label: String,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null,
    active: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier
            .height(32.dp)
            .border(0.8.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(7.dp))
            .clip(RoundedCornerShape(7.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, null, tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
            }
            Text(
                label,
                fontSize = 11.5.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                modifier = if (modifier != Modifier) Modifier.weight(1f, fill = false) else Modifier,
            )
            Icon(Icons.Outlined.ArrowDropDown, null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SplitIconDropdown(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false,
    accentBarColor: Color? = null,
    openMenuOnPrimaryClick: Boolean = false,
    onPrimaryClick: () -> Unit = {},
    menuContent: @Composable (dismiss: () -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val bg = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .height(32.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(bg)
                .border(
                    width = if (active) 0.9.dp else 0.6.dp,
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(7.dp),
                ),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(26.dp)
                    .height(32.dp)
                    .clickable {
                        if (openMenuOnPrimaryClick) expanded = true else onPrimaryClick()
                    },
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        icon,
                        contentDescription,
                        tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp),
                    )
                    if (accentBarColor != null) {
                        Box(modifier = Modifier.width(14.dp).height(2.5.dp).background(accentBarColor, RoundedCornerShape(1.dp)))
                    }
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(15.dp)
                    .height(32.dp)
                    .clickable { expanded = true },
            ) {
                Icon(Icons.Outlined.ArrowDropDown, "More $contentDescription", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            menuContent { expanded = false }
        }
    }
}

/**
 * Floating MS Word-style Font Picker Dialog with search, category tabs, recent fonts, and live typeface previews.
 */
@Composable
private fun FontPickerDialog(
    currentFont: String,
    recentFonts: List<String>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalUiStrings.current
    var search by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf(FontCategory.ALL) }
    val filtered = remember(selectedCat, search) {
        DocFontSpecs.filter { spec ->
            (selectedCat == FontCategory.ALL || spec.category == selectedCat) &&
                (search.isBlank() || spec.key.contains(search.trim(), ignoreCase = true))
        }
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Fonts (${DocFontSpecs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search fonts…", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Outlined.Search, null, Modifier.size(16.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FontCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCat == cat,
                            onClick = { selectedCat = cat },
                            label = { Text(if (s.lang == AppLanguage.BN) cat.labelBn else cat.labelEn, fontSize = 11.sp) },
                        )
                    }
                }
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (search.isBlank() && selectedCat == FontCategory.ALL && recentFonts.isNotEmpty()) {
                        item(key = "hdr_rec") {
                            Text("Recently Used", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 4.dp))
                        }
                        items(recentFonts, key = { "rec_$it" }) { f ->
                            val isSel = currentFont == f
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                    .clickable { onSelect(f); onDismiss() }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(f, fontFamily = resolveFontFamily(f), fontSize = 14.sp, modifier = Modifier.weight(1f))
                                if (isSel) Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            }
                        }
                        item(key = "div_all") { HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp)) }
                    }
                    items(filtered, key = { it.key }) { spec ->
                        val isSel = currentFont == spec.key
                        val label = if (spec.supportsBengali) "${spec.key}  অআ" else spec.key
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                .clickable { onSelect(spec.key); onDismiss() }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(label, fontFamily = resolveFontFamily(spec.key), fontSize = 14.sp, modifier = Modifier.weight(1f))
                            if (isSel) Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
            }
        }
    }
}

/**
 * Floating MS Word-style Bullet Library matching the user's screenshot.
 */
@Composable
private fun BulletLibraryPopupContent(
    activeListType: ListType,
    activeBullet: BulletGlyph,
    onSelectNone: () -> Unit,
    onSelectGlyph: (BulletGlyph) -> Unit,
    onSelectChecklist: () -> Unit,
    dismiss: () -> Unit,
) {
    Column(modifier = Modifier.width(216.dp).padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Bullet Library", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        val rows = listOf(
            listOf<Triple<String, Boolean, () -> Unit>>(
                Triple("None", activeListType == ListType.NONE, onSelectNone),
                Triple(BulletGlyph.DOT.glyph, activeListType == ListType.BULLET && activeBullet == BulletGlyph.DOT) { onSelectGlyph(BulletGlyph.DOT) },
                Triple(BulletGlyph.CIRCLE.glyph, activeListType == ListType.BULLET && activeBullet == BulletGlyph.CIRCLE) { onSelectGlyph(BulletGlyph.CIRCLE) },
                Triple(BulletGlyph.SQUARE.glyph, activeListType == ListType.BULLET && activeBullet == BulletGlyph.SQUARE) { onSelectGlyph(BulletGlyph.SQUARE) },
            ),
            listOf(
                Triple(BulletGlyph.TRIANGLE.glyph, activeListType == ListType.BULLET && activeBullet == BulletGlyph.TRIANGLE) { onSelectGlyph(BulletGlyph.TRIANGLE) },
                Triple(BulletGlyph.CHECK.glyph, activeListType == ListType.BULLET && activeBullet == BulletGlyph.CHECK) { onSelectGlyph(BulletGlyph.CHECK) },
                Triple(BulletGlyph.ARROW.glyph, activeListType == ListType.BULLET && activeBullet == BulletGlyph.ARROW) { onSelectGlyph(BulletGlyph.ARROW) },
                Triple("☑", activeListType == ListType.CHECKLIST, onSelectChecklist),
            ),
        )
        rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (label, sel, act) ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .border(if (sel) 1.5.dp else 0.7.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { act(); dismiss() },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                label,
                                fontSize = if (label == "None") 10.sp else 17.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                color = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Floating MS Word-style Text Effects gallery popup matching the user's screenshot.
 */
@Composable
private fun TextEffectsPopupContent(
    activeEffect: TextEffectStyle,
    onSelectEffect: (TextEffectStyle) -> Unit,
    onOpenParaEffects: () -> Unit,
    dismiss: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    Column(modifier = Modifier.width(210.dp).padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Text Effects", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextEffectStyle.entries.forEach { fx ->
                val sel = activeEffect == fx
                val style = when (fx) {
                    TextEffectStyle.NONE -> TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    TextEffectStyle.SHADOW -> TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = primary, shadow = Shadow(Color.Gray, Offset(2f, 2f), 3f))
                    TextEffectStyle.OUTLINE -> TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F766E), shadow = Shadow(Color(0x550F766E), Offset(0f, 0f), 2f))
                    TextEffectStyle.GLOW -> TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1D4ED8), shadow = Shadow(Color(0x993B82F6), Offset(0f, 0f), 10f))
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .border(if (sel) 1.5.dp else 0.7.dp, if (sel) primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onSelectEffect(fx); dismiss() },
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text("A", style = style)
                        Text(fx.label, fontSize = 8.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
        }
        HorizontalDivider()
        TextButton(onClick = { dismiss(); onOpenParaEffects() }, modifier = Modifier.fillMaxWidth()) {
            Text("More Effects & Spacing...", fontSize = 12.sp)
        }
    }
}

/**
 * Compact vertical MS Word-style Home Ribbon.
 * Uses dropdown buttons & floating pickers so everything fits cleanly top-to-bottom without horizontal sprawl.
 */
@Composable
fun MsWordHomeRibbonContent(
    state: EditorUiState,
    viewModel: EditorViewModel,
    onOpenSnippets: () -> Unit,
    onOpenClipboard: () -> Unit,
    onOpenGoTo: () -> Unit = {},
    onOpenParaTools: () -> Unit = {},
) {
    val activeStyle = state.activeStyle
    val activeP = state.activeParagraph
    val currentFont = activeStyle.fontFamily ?: activeP?.defaultFontFamily ?: "Inter"
    val currentSize = (activeStyle.fontSizeSp ?: activeP?.defaultFontSizeSp ?: 14f).toInt()
    val currentEffect = activeP?.textEffect ?: TextEffectStyle.NONE

    var showFontDialog by remember { mutableStateOf(false) }
    var showSizeMenu by remember { mutableStateOf(false) }
    var showCaseMenu by remember { mutableStateOf(false) }
    var showEffectsMenu by remember { mutableStateOf(false) }
    var showStylesMenu by remember { mutableStateOf(false) }
    var showPasteMenu by remember { mutableStateOf(false) }
    var showSpacingMenu by remember { mutableStateOf(false) }
    var showShadingMenu by remember { mutableStateOf(false) }
    var showBordersMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var colorPaletteTarget by remember { mutableStateOf<String?>(null) } // "TEXT" or "HIGHLIGHT"

    if (showFontDialog) {
        FontPickerDialog(
            currentFont = currentFont,
            recentFonts = state.recentFonts,
            onSelect = viewModel::setFontFamily,
            onDismiss = { showFontDialog = false },
        )
    }

    when (colorPaletteTarget) {
        "TEXT" -> FullColorPaletteDialog(
            title = "Font Color",
            initialArgb = activeStyle.colorArgb ?: 0xFF1F242D.toInt(),
            showOpacitySlider = false,
            allowTransparent = false,
            onDismiss = { colorPaletteTarget = null },
            onApply = { c -> viewModel.setTextColor(c); colorPaletteTarget = null },
        )
        "HIGHLIGHT" -> FullColorPaletteDialog(
            title = "Highlight Color",
            initialArgb = activeStyle.highlightArgb ?: 0xFFFFF176.toInt(),
            showOpacitySlider = true,
            allowTransparent = true,
            onDismiss = { colorPaletteTarget = null },
            onApply = { c -> viewModel.setHighlightColor(c); colorPaletteTarget = null },
        )
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // 1. Font family, Size, Grow/Shrink, Change Case, Clear Format
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            DropdownChipBox(
                label = currentFont,
                onClick = { showFontDialog = true },
                modifier = Modifier.weight(1f),
            )
            Box {
                DropdownChipBox(label = "$currentSize", onClick = { showSizeMenu = true })
                DropdownMenu(expanded = showSizeMenu, onDismissRequest = { showSizeMenu = false }) {
                    FontSizeOptions.forEach { sz ->
                        DropdownMenuItem(
                            text = { Text((if (currentSize == sz) "✓ " else "") + "$sz pt") },
                            onClick = { viewModel.setFontSize(sz.toFloat()); showSizeMenu = false },
                        )
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.height(32.dp).clickable { viewModel.changeFontSizeBy(1f) }.padding(horizontal = 6.dp),
            ) { Box(contentAlignment = Alignment.Center) { Text("A⁺", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) } }
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.height(32.dp).clickable { viewModel.changeFontSizeBy(-1f) }.padding(horizontal = 6.dp),
            ) { Box(contentAlignment = Alignment.Center) { Text("A⁻", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) } }
            Box {
                DropdownChipBox(label = "Aa", onClick = { showCaseMenu = true })
                DropdownMenu(expanded = showCaseMenu, onDismissRequest = { showCaseMenu = false }) {
                    listOf(
                        "Sentence" to "Sentence case",
                        "lower" to "lowercase",
                        "UPPER" to "UPPERCASE",
                        "Title" to "Capitalize Each Word",
                    ).forEach { (mode, lbl) ->
                        DropdownMenuItem(text = { Text(lbl) }, onClick = { viewModel.transformCase(mode); showCaseMenu = false })
                    }
                }
            }
            CompactRibbonIconBtn(Icons.Outlined.FormatClear, "Clear formatting", onClick = viewModel::clearFormatting)
        }

        // 2. B I U S x2 x^2 | Text Effects | Highlight Color | Font Color
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                CompactRibbonIconBtn(Icons.Outlined.FormatBold, "Bold", activeStyle.bold, onClick = viewModel::toggleBold)
                CompactRibbonIconBtn(Icons.Outlined.FormatItalic, "Italic", activeStyle.italic, onClick = viewModel::toggleItalic)
                CompactRibbonIconBtn(Icons.Outlined.FormatUnderlined, "Underline", activeStyle.underline, onClick = viewModel::toggleUnderline)
                CompactRibbonIconBtn(Icons.Outlined.FormatStrikethrough, "Strike", activeStyle.strikethrough, onClick = viewModel::toggleStrikethrough)
                CompactRibbonIconBtn(Icons.Outlined.Subscript, "Subscript", activeStyle.subscript, onClick = viewModel::toggleSubscript)
                CompactRibbonIconBtn(Icons.Outlined.Superscript, "Superscript", activeStyle.superscript, onClick = viewModel::toggleSuperscript)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box {
                    DropdownChipBox(
                        label = "A",
                        active = currentEffect != TextEffectStyle.NONE,
                        onClick = { showEffectsMenu = true },
                    )
                    DropdownMenu(expanded = showEffectsMenu, onDismissRequest = { showEffectsMenu = false }) {
                        TextEffectsPopupContent(
                            activeEffect = currentEffect,
                            onSelectEffect = { fx -> viewModel.updateActiveParagraphProps { copy(textEffect = fx) } },
                            onOpenParaEffects = onOpenParaTools,
                            dismiss = { showEffectsMenu = false },
                        )
                    }
                }
                Box {
                    SplitIconDropdown(
                        icon = Icons.Outlined.FormatColorFill,
                        contentDescription = "Highlight",
                        active = activeStyle.highlightArgb != null,
                        accentBarColor = activeStyle.highlightArgb?.let { Color(it) } ?: Color(0xFFFFF176),
                        openMenuOnPrimaryClick = true,
                    ) { dismiss ->
                        Column(modifier = Modifier.width(204.dp).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Highlight Color", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            DocumentHighlightColors.chunked(5).forEach { chunk ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    chunk.forEach { argb ->
                                        val isNone = argb == 0
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(if (isNone) MaterialTheme.colorScheme.surfaceVariant else Color(argb))
                                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(5.dp))
                                                .clickable { viewModel.setHighlightColor(argb); dismiss() },
                                        ) { if (isNone) Text("×", fontSize = 14.sp) }
                                    }
                                }
                            }
                            TextButton(onClick = { dismiss(); colorPaletteTarget = "HIGHLIGHT" }) { Text("More Colors...") }
                        }
                    }
                }
                Box {
                    SplitIconDropdown(
                        icon = Icons.Outlined.FormatColorText,
                        contentDescription = "Font color",
                        active = activeStyle.colorArgb != null,
                        accentBarColor = activeStyle.colorArgb?.let { Color(it) } ?: MaterialTheme.colorScheme.primary,
                        openMenuOnPrimaryClick = true,
                    ) { dismiss ->
                        Column(modifier = Modifier.width(204.dp).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Font Color", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            DocumentTextColors.chunked(5).forEach { chunk ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    chunk.forEach { argb ->
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(Color(argb))
                                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                                .clickable { viewModel.setTextColor(argb); dismiss() },
                                        )
                                    }
                                }
                            }
                            TextButton(onClick = { dismiss(); colorPaletteTarget = "TEXT" }) { Text("More Colors...") }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        // 3. Paragraph row 1: Bullets Library, Numbering Library, Outdent/Indent, Sort, Formatting Marks
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                SplitIconDropdown(
                    icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                    contentDescription = "Bullets",
                    active = activeP?.listType == ListType.BULLET || activeP?.listType == ListType.CHECKLIST,
                    onPrimaryClick = {
                        if (activeP?.listType == ListType.BULLET) viewModel.setListType(ListType.NONE)
                        else viewModel.setBulletGlyph(activeP?.bulletGlyph ?: BulletGlyph.DOT)
                    },
                ) { dismiss ->
                    BulletLibraryPopupContent(
                        activeListType = activeP?.listType ?: ListType.NONE,
                        activeBullet = activeP?.bulletGlyph ?: BulletGlyph.DOT,
                        onSelectNone = { viewModel.setListType(ListType.NONE) },
                        onSelectGlyph = viewModel::setBulletGlyph,
                        onSelectChecklist = { viewModel.setListType(ListType.CHECKLIST) },
                        dismiss = dismiss,
                    )
                }
                SplitIconDropdown(
                    icon = Icons.Outlined.FormatListNumbered,
                    contentDescription = "Numbering",
                    active = activeP?.listType == ListType.NUMBERED,
                    onPrimaryClick = {
                        if (activeP?.listType == ListType.NUMBERED) viewModel.setListType(ListType.NONE)
                        else viewModel.setNumberingStyle(activeP?.numberingStyle ?: NumberingStyle.DECIMAL)
                    },
                ) { dismiss ->
                    DropdownMenuItem(text = { Text("None") }, onClick = { viewModel.setListType(ListType.NONE); dismiss() })
                    NumberingStyle.entries.forEach { ns ->
                        val sel = activeP?.listType == ListType.NUMBERED && activeP.numberingStyle == ns
                        DropdownMenuItem(
                            text = { Text((if (sel) "✓ " else "") + ns.label) },
                            onClick = { viewModel.setNumberingStyle(ns); dismiss() },
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                CompactRibbonIconBtn(Icons.AutoMirrored.Outlined.FormatIndentDecrease, "Decrease indent") { viewModel.changeIndent(-1) }
                CompactRibbonIconBtn(Icons.AutoMirrored.Outlined.FormatIndentIncrease, "Increase indent") { viewModel.changeIndent(1) }
                Box {
                    CompactRibbonIconBtn(Icons.Outlined.SortByAlpha, "Sort paragraphs", onClick = { showSortMenu = true })
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        ParagraphSortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = { Text("Sort ${order.label}") },
                                onClick = { viewModel.sortConsecutiveParagraphs(order); showSortMenu = false },
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = if (state.document.pageSetup.showFormattingMarks) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .clickable { viewModel.toggleFormattingMarks() },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("¶", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (state.document.pageSetup.showFormattingMarks) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        // 4. Paragraph row 2: Align L/C/R/J | Line & Paragraph Spacing | Shading | Borders
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                CompactRibbonIconBtn(Icons.AutoMirrored.Outlined.FormatAlignLeft, "Left", activeP?.align == DocAlign.LEFT) { viewModel.setAlignment(DocAlign.LEFT) }
                CompactRibbonIconBtn(Icons.Outlined.FormatAlignCenter, "Center", activeP?.align == DocAlign.CENTER) { viewModel.setAlignment(DocAlign.CENTER) }
                CompactRibbonIconBtn(Icons.AutoMirrored.Outlined.FormatAlignRight, "Right", activeP?.align == DocAlign.RIGHT) { viewModel.setAlignment(DocAlign.RIGHT) }
                CompactRibbonIconBtn(Icons.Outlined.FormatAlignJustify, "Justify", activeP?.align == DocAlign.JUSTIFY) { viewModel.setAlignment(DocAlign.JUSTIFY) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box {
                    DropdownChipBox(
                        label = LineSpacingOptions.minByOrNull { kotlin.math.abs(it.first - (activeP?.lineSpacingMultiplier ?: 1.15f)) }?.second ?: "1.15",
                        leadingIcon = Icons.Outlined.FormatLineSpacing,
                        onClick = { showSpacingMenu = true },
                    )
                    DropdownMenu(expanded = showSpacingMenu, onDismissRequest = { showSpacingMenu = false }) {
                        LineSpacingOptions.forEach { (valMult, lbl) ->
                            val sel = activeP != null && kotlin.math.abs(activeP.lineSpacingMultiplier - valMult) < 0.08f
                            DropdownMenuItem(
                                text = { Text((if (sel) "✓ " else "   ") + lbl) },
                                onClick = { viewModel.setLineSpacing(valMult); showSpacingMenu = false },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Line Spacing Options...") },
                            onClick = { showSpacingMenu = false; onOpenParaTools() },
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Add Space Before Paragraph") },
                            onClick = { viewModel.updateActiveParagraphProps { copy(spaceBeforeDp = if (spaceBeforeDp > 0f) 0f else 12f) }; showSpacingMenu = false },
                        )
                        DropdownMenuItem(
                            text = { Text(if ((activeP?.spaceAfterDp ?: 6f) > 0f) "Remove Space After Paragraph" else "Add Space After Paragraph") },
                            onClick = { viewModel.updateActiveParagraphProps { copy(spaceAfterDp = if (spaceAfterDp > 0f) 0f else 8f) }; showSpacingMenu = false },
                        )
                    }
                }
                Box {
                    CompactRibbonIconBtn(Icons.Outlined.FormatColorFill, "Shading", activeP?.shadingColorArgb != null, onClick = { showShadingMenu = true })
                    DropdownMenu(expanded = showShadingMenu, onDismissRequest = { showShadingMenu = false }) {
                        listOf(null to "No Shading", 0xFFEFF6FF.toInt() to "Soft Blue", 0xFFECFDF5.toInt() to "Soft Mint", 0xFFFEF9C3.toInt() to "Soft Cream", 0xFFFEE2E2.toInt() to "Soft Rose", 0xFFF3E8FF.toInt() to "Soft Lavender").forEach { (c, lbl) ->
                            DropdownMenuItem(
                                text = { Text(lbl) },
                                leadingIcon = {
                                    Box(Modifier.size(16.dp).clip(RoundedCornerShape(3.dp)).background(c?.let { Color(it) } ?: Color.Transparent).border(0.8.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(3.dp)))
                                },
                                onClick = { viewModel.updateActiveParagraphProps { copy(shadingColorArgb = c) }; showShadingMenu = false },
                            )
                        }
                    }
                }
                Box {
                    CompactRibbonIconBtn(Icons.Outlined.BorderAll, "Borders", activeP?.borderStyle != null && activeP.borderStyle != ParagraphBorderStyle.NONE, onClick = { showBordersMenu = true })
                    DropdownMenu(expanded = showBordersMenu, onDismissRequest = { showBordersMenu = false }) {
                        ParagraphBorderStyle.entries.forEach { bs ->
                            DropdownMenuItem(
                                text = { Text((if (activeP?.borderStyle == bs) "✓ " else "") + bs.label) },
                                onClick = { viewModel.setParagraphBorder(bs); showBordersMenu = false },
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        // 5. Styles dropdown | Paste | Format Painter | Snippets | Go To
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(modifier = Modifier.weight(1f)) {
                DropdownChipBox(
                    label = activeP?.kind?.label ?: "Normal",
                    leadingIcon = Icons.Outlined.TextFields,
                    onClick = { showStylesMenu = true },
                    modifier = Modifier.fillMaxWidth(),
                )
                DropdownMenu(expanded = showStylesMenu, onDismissRequest = { showStylesMenu = false }) {
                    ParagraphKind.entries.filter { it != ParagraphKind.CODE }.forEach { kind ->
                        val sel = activeP?.kind == kind
                        DropdownMenuItem(
                            text = {
                                Text(
                                    (if (sel) "✓ " else "") + kind.label,
                                    fontWeight = if (kind.isBoldDefault) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = kind.defaultSizeSp.coerceIn(12f, 18f).sp,
                                )
                            },
                            onClick = { viewModel.setParagraphKind(kind); showStylesMenu = false },
                        )
                    }
                }
            }
            Box {
                DropdownChipBox(label = "Paste", leadingIcon = Icons.Outlined.ContentPaste, onClick = { showPasteMenu = true })
                DropdownMenu(expanded = showPasteMenu, onDismissRequest = { showPasteMenu = false }) {
                    DropdownMenuItem(text = { Text("Paste Plain Text") }, onClick = { viewModel.pastePlainTextFromClipboard(); showPasteMenu = false })
                    DropdownMenuItem(text = { Text("Clipboard Ring") }, onClick = { onOpenClipboard(); showPasteMenu = false })
                }
            }
            CompactRibbonIconBtn(Icons.Outlined.FormatPaint, "Format painter", state.formatPainterStyle != null) { viewModel.toggleFormatPainter(false) }
            CompactRibbonIconBtn(Icons.Outlined.SnippetFolder, "Snippets", onClick = onOpenSnippets)
            CompactRibbonIconBtn(Icons.Outlined.FindReplace, "Find", state.findBarVisible) { viewModel.setFindBarVisible(!state.findBarVisible) }
        }

        // 6. Quick Paragraph Utilities row (fits comfortably vertically)
        if (activeP != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    CompactRibbonIconBtn(Icons.Outlined.ContentCopy, "Duplicate paragraph") { viewModel.duplicateBlock(activeP.id) }
                    CompactRibbonIconBtn(Icons.Outlined.ArrowUpward, "Move up") { viewModel.moveBlockUp(activeP.id) }
                    CompactRibbonIconBtn(Icons.Outlined.ArrowDownward, "Move down") { viewModel.moveBlockDown(activeP.id) }
                    CompactRibbonIconBtn(
                        if (activeP.locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                        if (activeP.locked) "Unlock" else "Lock",
                        activeP.locked,
                    ) { viewModel.toggleParagraphLock(activeP.id) }
                    CompactRibbonIconBtn(Icons.Outlined.DeleteSweep, "Clear text", enabled = !activeP.locked) { viewModel.clearParagraphText(activeP.id) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = activeP.dropCap, onClick = viewModel::toggleDropCap, label = { Text("Drop Cap", fontSize = 10.5.sp) })
                    FilterChip(selected = false, onClick = onOpenGoTo, label = { Text("Go To", fontSize = 10.5.sp) })
                }
            }
        }
    }
}
