package com.example.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertComment
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.NoteAlt
import androidx.compose.material.icons.outlined.Numbers
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CoverStyle
import com.example.data.model.DividerStyle
import com.example.data.model.OverlayKind
import com.example.data.model.PageNumberAlign
import com.example.data.model.TableStylePreset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun InsertSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 9.5.sp,
            letterSpacing = 0.7.sp,
            fontWeight = FontWeight.Bold,
        ),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
        modifier = Modifier.padding(top = 2.dp, bottom = 1.dp),
    )
}

@Composable
private fun InsertGridBtn(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    hasDropdown: Boolean = false,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = modifier
            .height(36.dp)
            .minimumInteractiveComponentSize()
            .border(
                width = if (active) 1.dp else 0.6.dp,
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                shape = RoundedCornerShape(8.dp),
            )
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                icon,
                null,
                tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                label,
                fontSize = 11.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            )
            if (hasDropdown) {
                Icon(Icons.Outlined.ArrowDropDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
            }
        }
    }
}

/**
 * Strictly vertical top-to-bottom MS Word-style Insert ribbon with floating dropdown galleries.
 * Every control maps to a real, offline-working WordDoc capability.
 */
@Composable
fun MsWordInsertRibbonContent(
    state: EditorUiState,
    viewModel: EditorViewModel,
    onPickImage: () -> Unit,
    onOpenTablePicker: () -> Unit,
    onOpenDrawing: () -> Unit,
    onOpenShapes: () -> Unit,
    onOpenSignatures: () -> Unit,
    onOpenEquation: () -> Unit,
    onOpenCover: () -> Unit,
    onOpenFootnotes: () -> Unit,
    onOpenSnippets: () -> Unit,
    onOpenLink: () -> Unit,
    onOpenSymbols: () -> Unit,
    onOpenHeaderFooter: () -> Unit,
    onOpenComments: () -> Unit,
    onAddBlankPage: () -> Unit,
) {
    val setup = state.document.pageSetup

    // Dropdown menu states
    var showCoverMenu by remember { mutableStateOf(false) }
    var showTableMenu by remember { mutableStateOf(false) }
    var showShapesMenu by remember { mutableStateOf(false) }
    var showHeaderMenu by remember { mutableStateOf(false) }
    var showFooterMenu by remember { mutableStateOf(false) }
    var showPageNumMenu by remember { mutableStateOf(false) }
    var showQuickPartsMenu by remember { mutableStateOf(false) }
    var showEquationMenu by remember { mutableStateOf(false) }

    // Dialog states owned cleanly inside Insert ribbon
    var showCustomTableDialog by remember { mutableStateOf(false) }
    var showSmartArtDialog by remember { mutableStateOf(false) }
    var showChartDialog by remember { mutableStateOf(false) }
    var showWordArtDialog by remember { mutableStateOf(false) }
    var showCrossRefDialog by remember { mutableStateOf(false) }
    var showDateTimeDialog by remember { mutableStateOf(false) }
    var showPageNumFormatDialog by remember { mutableStateOf(false) }

    var hoverRows by remember { mutableIntStateOf(3) }
    var hoverCols by remember { mutableIntStateOf(4) }

    if (showCustomTableDialog) {
        InsertTableCustomDialog(
            onDismiss = { showCustomTableDialog = false },
            onInsert = { r, c, preset -> viewModel.insertTable(r, c, preset) },
            onImportCsv = onOpenTablePicker,
        )
    }
    if (showSmartArtDialog) {
        SmartArtGalleryDialog(
            onDismiss = { showSmartArtDialog = false },
            onInsert = { type, title, nodes -> viewModel.insertDiagram(type, title, nodes) },
        )
    }
    if (showChartDialog) {
        InsertChartGalleryDialog(
            onDismiss = { showChartDialog = false },
            onInsert = { type, title, labels, values, legend -> viewModel.insertChart(type, title, labels, values, legend) },
        )
    }
    if (showWordArtDialog) {
        WordArtPickerDialog(
            onDismiss = { showWordArtDialog = false },
            onInsertInline = viewModel::insertWordArtInline,
            onInsertFloating = viewModel::insertWordArtOverlay,
        )
    }
    if (showCrossRefDialog) {
        CrossRefDialog(
            blocks = state.document.blocks,
            onDismiss = { showCrossRefDialog = false },
            onInsert = viewModel::insertCrossRef,
        )
    }
    if (showDateTimeDialog) {
        DateTimePickerDialog(
            onDismiss = { showDateTimeDialog = false },
            onInsert = viewModel::insertTextAtCursor,
        )
    }
    if (showPageNumFormatDialog) {
        PageNumberFormatDialog(
            pageSetup = setup,
            onDismiss = { showPageNumFormatDialog = false },
            onApply = { fmt, startAt, align, inHdr, enabled ->
                viewModel.updatePageSetup {
                    it.copy(
                        showPageNumbers = enabled,
                        pageNumberFormat = fmt,
                        pageNumberStartAt = startAt,
                        pageNumberAlign = align,
                        pageNumberInHeader = inHdr,
                    )
                }
            },
        )
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        // 1. PAGES
        InsertSectionHeader("PAGES")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(modifier = Modifier.weight(1f)) {
                InsertGridBtn(Icons.Outlined.Article, "Cover Page", Modifier.fillMaxWidth(), hasDropdown = true) { showCoverMenu = true }
                DropdownMenu(expanded = showCoverMenu, onDismissRequest = { showCoverMenu = false }) {
                    CoverStyle.entries.forEach { cs ->
                        DropdownMenuItem(
                            text = { Text("${cs.label} Cover") },
                            onClick = {
                                val today = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(Date())
                                viewModel.insertCoverPage(
                                    cs,
                                    state.document.title.ifBlank { "Document Title" },
                                    "Subtitle",
                                    state.document.metadata.author,
                                    today,
                                )
                                showCoverMenu = false
                            },
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Customize Cover Page...") },
                        onClick = { showCoverMenu = false; onOpenCover() },
                    )
                }
            }
            InsertGridBtn(Icons.Outlined.Article, "Blank Page", Modifier.weight(1f), onClick = onAddBlankPage)
            InsertGridBtn(Icons.Outlined.InsertPageBreak, "Page Break", Modifier.weight(1f), onClick = viewModel::insertPageBreak)
        }

        // 2. TABLES
        InsertSectionHeader("TABLES")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(modifier = Modifier.weight(1f)) {
                InsertGridBtn(Icons.Outlined.TableChart, "Table", Modifier.fillMaxWidth(), hasDropdown = true) { showTableMenu = true }
                DropdownMenu(expanded = showTableMenu, onDismissRequest = { showTableMenu = false }) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Insert Table ($hoverRows × $hoverCols)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        for (r in 1..6) {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                for (c in 1..8) {
                                    val sel = r <= hoverRows && c <= hoverCols
                                    Box(
                                        modifier = Modifier
                                            .size(21.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                            .border(0.8.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(3.dp))
                                            .clickable {
                                                hoverRows = r; hoverCols = c
                                                viewModel.insertTable(r, c, TableStylePreset.BLUE_HEADER)
                                                showTableMenu = false
                                            },
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("Insert Table...") }, onClick = { showTableMenu = false; showCustomTableDialog = true })
                    DropdownMenuItem(text = { Text("Table Grid & CSV...") }, onClick = { showTableMenu = false; onOpenTablePicker() })
                    DropdownMenuItem(text = { Text("Quick: 4×3 Comparison") }, onClick = { viewModel.insertTable(4, 3, TableStylePreset.EMERALD_HEADER); showTableMenu = false })
                    DropdownMenuItem(text = { Text("Quick: 5×4 Schedule") }, onClick = { viewModel.insertTable(5, 4, TableStylePreset.BLUE_HEADER); showTableMenu = false })
                    DropdownMenuItem(text = { Text("Quick: 3×2 Booktabs") }, onClick = { viewModel.insertTable(3, 2, TableStylePreset.BOOKTABS); showTableMenu = false })
                }
            }
            InsertGridBtn(Icons.Outlined.Draw, "Draw Pad", Modifier.weight(1f), onClick = onOpenDrawing)
            InsertGridBtn(Icons.Outlined.Title, "Type Any", Modifier.weight(1f), active = state.freeTextMode, onClick = viewModel::toggleFreeTextMode)
        }

        // 3. ILLUSTRATIONS
        InsertSectionHeader("ILLUSTRATIONS")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            InsertGridBtn(Icons.Outlined.Image, "Pictures", Modifier.weight(1f), onClick = onPickImage)
            Box(modifier = Modifier.weight(1f)) {
                InsertGridBtn(Icons.Outlined.Category, "Shapes", Modifier.fillMaxWidth(), hasDropdown = true) { showShapesMenu = true }
                DropdownMenu(expanded = showShapesMenu, onDismissRequest = { showShapesMenu = false }) {
                    val accent = MaterialTheme.colorScheme.primary
                    val fillTint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    val categories = listOf(
                        "Lines & Arrows" to listOf(OverlayKind.LINE, OverlayKind.ARROW),
                        "Rectangles" to listOf(OverlayKind.RECT, OverlayKind.ROUNDED_RECT, OverlayKind.TEXT_BOX),
                        "Basic Shapes" to listOf(OverlayKind.CIRCLE, OverlayKind.TRIANGLE, OverlayKind.DIAMOND, OverlayKind.HEXAGON, OverlayKind.HEART, OverlayKind.BRACKET),
                        "Stars & Banners" to listOf(OverlayKind.STAR, OverlayKind.BANNER, OverlayKind.CALLOUT, OverlayKind.STICKY_NOTE),
                    )
                    Column(
                        modifier = Modifier.width(236.dp).padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        categories.forEach { (catTitle, kinds) ->
                            Text(catTitle, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            kinds.chunked(4).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    row.forEach { kind ->
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                                .border(0.6.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                                                .clickable {
                                                    val fill = when (kind) {
                                                        OverlayKind.LINE, OverlayKind.ARROW, OverlayKind.BRACKET -> 0x00000000
                                                        OverlayKind.TEXT_BOX -> 0xFFFFFFFF.toInt()
                                                        OverlayKind.STICKY_NOTE -> 0xFFFFF4B8.toInt()
                                                        else -> 0xFFDBEAFE.toInt()
                                                    }
                                                    val stroke = if (kind == OverlayKind.STICKY_NOTE) 0xFFC4A025.toInt() else 0xFF2B579A.toInt()
                                                    val txt = if (kind == OverlayKind.STICKY_NOTE) "Note" else ""
                                                    viewModel.addOverlay(kind, txt, stroke, fill)
                                                    showShapesMenu = false
                                                }
                                                .padding(vertical = 5.dp, horizontal = 2.dp),
                                        ) {
                                            ShapeMiniVectorPreview(
                                                kind = kind,
                                                strokeColor = accent,
                                                fillColor = fillTint,
                                                modifier = Modifier.size(26.dp),
                                            )
                                            Text(kind.label, fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                        HorizontalDivider()
                        TextButton(onClick = { showShapesMenu = false; onOpenShapes() }, modifier = Modifier.fillMaxWidth()) {
                            Text("All Shapes & Text Boxes...", fontSize = 11.5.sp)
                        }
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            InsertGridBtn(Icons.Outlined.AccountTree, "SmartArt", Modifier.weight(1f)) { showSmartArtDialog = true }
            InsertGridBtn(Icons.Outlined.BarChart, "Chart", Modifier.weight(1f)) { showChartDialog = true }
        }

        // 4. LINKS & COMMENTS
        InsertSectionHeader("LINKS & COMMENTS")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            InsertGridBtn(Icons.Outlined.Link, "Link", Modifier.weight(1f), onClick = onOpenLink)
            InsertGridBtn(Icons.Outlined.BookmarkBorder, "Bookmark", Modifier.weight(1f), onClick = onOpenFootnotes)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            InsertGridBtn(Icons.Outlined.CompareArrows, "Cross-ref", Modifier.weight(1f)) { showCrossRefDialog = true }
            InsertGridBtn(Icons.AutoMirrored.Outlined.InsertComment, "Comment", Modifier.weight(1f), onClick = onOpenComments)
        }

        // 5. HEADER & FOOTER
        InsertSectionHeader("HEADER & FOOTER")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(modifier = Modifier.weight(1f)) {
                InsertGridBtn(Icons.Outlined.ViewAgenda, "Header", Modifier.fillMaxWidth(), hasDropdown = true, active = setup.headerText.isNotBlank()) { showHeaderMenu = true }
                DropdownMenu(expanded = showHeaderMenu, onDismissRequest = { showHeaderMenu = false }) {
                    DropdownMenuItem(text = { Text("Title Header") }, onClick = { viewModel.updatePageSetup { it.copy(headerText = state.document.title.ifBlank { "Document Title" }) }; showHeaderMenu = false })
                    DropdownMenuItem(text = { Text("Author & Date") }, onClick = {
                        val today = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date())
                        viewModel.updatePageSetup { it.copy(headerText = listOf(state.document.metadata.author, today).filter { s -> s.isNotBlank() }.joinToString("  •  ")) }
                        showHeaderMenu = false
                    })
                    DropdownMenuItem(text = { Text((if (setup.differentFirstPage) "✓ " else "") + "Different First Page") }, onClick = { viewModel.updatePageSetup { it.copy(differentFirstPage = !it.differentFirstPage) }; showHeaderMenu = false })
                    DropdownMenuItem(text = { Text((if (setup.differentOddEvenHeaders) "✓ " else "") + "Different Odd & Even") }, onClick = { viewModel.updatePageSetup { it.copy(differentOddEvenHeaders = !it.differentOddEvenHeaders) }; showHeaderMenu = false })
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("Edit Header...") }, onClick = { showHeaderMenu = false; onOpenHeaderFooter() })
                    DropdownMenuItem(text = { Text("Remove Header") }, onClick = { viewModel.updatePageSetup { it.copy(headerText = "", evenHeaderText = "") }; showHeaderMenu = false })
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                InsertGridBtn(Icons.Outlined.ViewAgenda, "Footer", Modifier.fillMaxWidth(), hasDropdown = true, active = setup.footerText.isNotBlank()) { showFooterMenu = true }
                DropdownMenu(expanded = showFooterMenu, onDismissRequest = { showFooterMenu = false }) {
                    DropdownMenuItem(text = { Text("Confidential Footer") }, onClick = { viewModel.updatePageSetup { it.copy(footerText = "Confidential") }; showFooterMenu = false })
                    DropdownMenuItem(text = { Text("Document Title Footer") }, onClick = { viewModel.updatePageSetup { it.copy(footerText = state.document.title.ifBlank { "Untitled" }) }; showFooterMenu = false })
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("Edit Footer...") }, onClick = { showFooterMenu = false; onOpenHeaderFooter() })
                    DropdownMenuItem(text = { Text("Remove Footer") }, onClick = { viewModel.updatePageSetup { it.copy(footerText = "", evenFooterText = "") }; showFooterMenu = false })
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                InsertGridBtn(Icons.Outlined.Numbers, "Page No.", Modifier.fillMaxWidth(), hasDropdown = true, active = setup.showPageNumbers) { showPageNumMenu = true }
                DropdownMenu(expanded = showPageNumMenu, onDismissRequest = { showPageNumMenu = false }) {
                    DropdownMenuItem(text = { Text("Top of Page (Right)") }, onClick = { viewModel.updatePageSetup { it.copy(showPageNumbers = true, pageNumberInHeader = true, pageNumberAlign = PageNumberAlign.RIGHT) }; showPageNumMenu = false })
                    DropdownMenuItem(text = { Text("Bottom of Page (Center)") }, onClick = { viewModel.updatePageSetup { it.copy(showPageNumbers = true, pageNumberInHeader = false, pageNumberAlign = PageNumberAlign.CENTER) }; showPageNumMenu = false })
                    DropdownMenuItem(text = { Text("Bottom of Page (Right)") }, onClick = { viewModel.updatePageSetup { it.copy(showPageNumbers = true, pageNumberInHeader = false, pageNumberAlign = PageNumberAlign.RIGHT) }; showPageNumMenu = false })
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("Format Page Numbers...") }, onClick = { showPageNumMenu = false; showPageNumFormatDialog = true })
                    DropdownMenuItem(text = { Text("Remove Page Numbers") }, onClick = { viewModel.updatePageSetup { it.copy(showPageNumbers = false) }; showPageNumMenu = false })
                }
            }
        }

        // 6. TEXT
        InsertSectionHeader("TEXT")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            InsertGridBtn(Icons.Outlined.NoteAlt, "Text Box", Modifier.weight(1f)) {
                viewModel.addOverlay(
                    kind = OverlayKind.TEXT_BOX,
                    text = "",
                    strokeArgb = 0xFF2B579A.toInt(),
                    fillArgb = 0xFFFFFFFF.toInt(),
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                InsertGridBtn(Icons.Outlined.AutoAwesome, "Quick Parts", Modifier.fillMaxWidth(), hasDropdown = true) { showQuickPartsMenu = true }
                DropdownMenu(expanded = showQuickPartsMenu, onDismissRequest = { showQuickPartsMenu = false }) {
                    DropdownMenuItem(text = { Text("Table of Contents") }, onClick = { viewModel.insertToc(); showQuickPartsMenu = false })
                    DropdownMenuItem(text = { Text("Footnote") }, onClick = { showQuickPartsMenu = false; onOpenFootnotes() })
                    DropdownMenuItem(text = { Text("Quote Block") }, onClick = { viewModel.insertQuote(); showQuickPartsMenu = false })
                    DropdownMenuItem(text = { Text("Callout Box") }, onClick = { viewModel.insertCallout(); showQuickPartsMenu = false })
                    DropdownMenuItem(text = { Text("Horizontal Divider") }, onClick = { viewModel.insertDivider(DividerStyle.SOLID); showQuickPartsMenu = false })
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("Field: Document Title") }, onClick = { viewModel.insertTextAtCursor(state.document.title.ifBlank { "Untitled" }); showQuickPartsMenu = false })
                    if (state.document.metadata.author.isNotBlank()) {
                        DropdownMenuItem(text = { Text("Field: Author") }, onClick = { viewModel.insertTextAtCursor(state.document.metadata.author); showQuickPartsMenu = false })
                    }
                    DropdownMenuItem(text = { Text("Saved Snippets...") }, onClick = { showQuickPartsMenu = false; onOpenSnippets() })
                }
            }
            InsertGridBtn(Icons.Outlined.TextFields, "WordArt", Modifier.weight(1f)) { showWordArtDialog = true }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            InsertGridBtn(Icons.Outlined.FormatQuote, "Drop Cap", Modifier.weight(1f), active = state.activeParagraph?.dropCap == true, onClick = viewModel::toggleDropCap)
            InsertGridBtn(Icons.Outlined.Brush, "Signature", Modifier.weight(1f), onClick = onOpenSignatures)
            InsertGridBtn(Icons.Outlined.CalendarToday, "Date/Time", Modifier.weight(1f)) { showDateTimeDialog = true }
        }

        // 7. SYMBOLS
        InsertSectionHeader("SYMBOLS")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(modifier = Modifier.weight(1f)) {
                InsertGridBtn(Icons.Outlined.Functions, "Equation", Modifier.fillMaxWidth(), hasDropdown = true, active = state.equationModeEnabled) { showEquationMenu = true }
                DropdownMenu(expanded = showEquationMenu, onDismissRequest = { showEquationMenu = false }) {
                    Text(
                        "Built-In",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                    MsWordBuiltInEquations.forEach { eq ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(eq.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text(eq.preview, fontSize = 11.sp, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                            onClick = { viewModel.insertEquation(eq.formula, eq.title); showEquationMenu = false },
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("Insert New Equation (Studio)...") }, onClick = { showEquationMenu = false; onOpenEquation() })
                    DropdownMenuItem(text = { Text(if (state.equationModeEnabled) "✓ Equation Mode ON" else "Equation Mode OFF") }, onClick = { viewModel.toggleEquationMode(); showEquationMenu = false })
                    DropdownMenuItem(text = { Text("Convert All LaTeX in Doc") }, onClick = { viewModel.convertAllLatexInDocument(); showEquationMenu = false })
                }
            }
            InsertGridBtn(Icons.Outlined.Functions, "Symbol Ω", Modifier.weight(1f), onClick = onOpenSymbols)
        }
    }
}
