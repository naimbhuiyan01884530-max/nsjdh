package com.example.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPasteGo
import androidx.compose.material.icons.outlined.FormatAlignRight
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DocBlock
import com.example.data.model.ParagraphKind
import com.example.data.model.TextEffectStyle
import com.example.data.model.WordDocument

enum class ParagraphSortOrder(val label: String) {
    AZ("A → Z"),
    ZA("Z → A"),
    NUM_ASC("1 → 9"),
    NUM_DESC("9 → 1"),
    REVERSE("Reverse"),
}

@Composable
fun GoToDialog(
    doc: WordDocument,
    totalPages: Int,
    onGoToPage: (Int) -> Unit,
    onGoToBlock: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    var pageInput by remember { mutableStateOf("1") }
    var lineInput by remember { mutableStateOf("1") }

    val headings = remember(doc.blocks) {
        doc.blocks.filterIsInstance<DocBlock.Paragraph>().filter {
            it.text.isNotBlank() && it.kind in setOf(
                ParagraphKind.TITLE, ParagraphKind.HEADING_1, ParagraphKind.HEADING_2, ParagraphKind.HEADING_3
            )
        }
    }
    val tables = remember(doc.blocks) {
        doc.blocks.mapIndexedNotNull { idx, b -> if (b is DocBlock.Table) idx to b else null }
    }
    val paragraphs = remember(doc.blocks) { doc.blocks.filterIsInstance<DocBlock.Paragraph>() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 24.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Navigation, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Go To", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close") }
                }
                TabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Page") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Heading") })
                    Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Objects") })
                }
                Spacer(Modifier.height(12.dp))
                when (tab) {
                    0 -> {
                        Text(
                            "Document has ${totalPages.coerceAtLeast(1)} pages and ${paragraphs.size} paragraphs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = pageInput,
                            onValueChange = { pageInput = it.filter(Char::isDigit).take(4) },
                            label = { Text("Page number (1–${totalPages.coerceAtLeast(1)})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("goto_page_input"),
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                val pg = (pageInput.toIntOrNull() ?: 1).coerceIn(1, totalPages.coerceAtLeast(1))
                                onGoToPage(pg - 1)
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth().testTag("goto_page_button"),
                        ) { Text("Jump to Page") }
                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = lineInput,
                            onValueChange = { lineInput = it.filter(Char::isDigit).take(5) },
                            label = { Text("Paragraph / Line # (1–${paragraphs.size.coerceAtLeast(1)})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val idx = ((lineInput.toIntOrNull() ?: 1) - 1).coerceIn(0, (paragraphs.size - 1).coerceAtLeast(0))
                                paragraphs.getOrNull(idx)?.let { onGoToBlock(it.id) }
                                onDismiss()
                            },
                            enabled = paragraphs.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Jump to Paragraph") }
                    }

                    1 -> {
                        if (headings.isEmpty()) {
                            Text("No headings in this document yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                                itemsIndexed(headings) { _, h ->
                                    val indent = when (h.kind) {
                                        ParagraphKind.HEADING_2 -> 16.dp
                                        ParagraphKind.HEADING_3 -> 32.dp
                                        else -> 0.dp
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onGoToBlock(h.id); onDismiss() }
                                            .padding(start = indent, top = 12.dp, bottom = 12.dp, end = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(h.kind.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(8.dp))
                                        Text(h.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    }
                                    HorizontalDivider()
                                }
                            }
                        }
                    }

                    2 -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            item {
                                Text("Bookmarks (${doc.bookmarks.size})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            if (doc.bookmarks.isEmpty()) {
                                item { Text("No bookmarks yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            } else {
                                itemsIndexed(doc.bookmarks) { _, bm ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.fillMaxWidth().clickable { onGoToBlock(bm.blockId); onDismiss() },
                                    ) {
                                        Text(bm.label, modifier = Modifier.padding(12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            item {
                                Spacer(Modifier.height(8.dp))
                                Text("Comments (${doc.comments.size})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            itemsIndexed(doc.comments) { _, c ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth().clickable { onGoToBlock(c.blockId); onDismiss() },
                                ) {
                                    Text("${c.author}: ${c.text}", modifier = Modifier.padding(12.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            item {
                                Spacer(Modifier.height(8.dp))
                                Text("Tables (${tables.size})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            itemsIndexed(tables) { n, (_, tbl) ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth().clickable { onGoToBlock(tbl.id); onDismiss() },
                                ) {
                                    Text("Table ${n + 1} (${tbl.rows.size}×${tbl.rows.firstOrNull()?.size ?: 0})", modifier = Modifier.padding(12.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ParagraphToolsDialog(
    activeBlock: DocBlock.Paragraph?,
    showFormattingMarks: Boolean,
    onToggleFormattingMarks: (Boolean) -> Unit,
    onUpdateParagraph: (DocBlock.Paragraph.() -> DocBlock.Paragraph) -> Unit,
    onToggleDoubleStrike: () -> Unit,
    onToggleCase: () -> Unit,
    onSortParagraphs: (ParagraphSortOrder) -> Unit,
    onDuplicateActiveBlock: () -> Unit,
    onPastePlainText: () -> Unit,
    onDismiss: () -> Unit,
) {
    var letterSpacing by remember(activeBlock?.id) { mutableFloatStateOf(activeBlock?.letterSpacingSp ?: 0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 24.dp),
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.FormatAlignRight, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Paragraph & Text Tools", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close") }
                }

                // Quick actions row
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onDuplicateActiveBlock(); onDismiss() }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Duplicate", maxLines = 1)
                    }
                    OutlinedButton(onClick = { onPastePlainText(); onDismiss() }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.ContentPasteGo, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Paste Plain", maxLines = 1)
                    }
                }

                // Formatting Marks (¶)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Show Formatting Marks (¶)", fontWeight = FontWeight.Medium)
                        Text("Reveal paragraph ends, spaces & tabs", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = showFormattingMarks, onCheckedChange = onToggleFormattingMarks)
                }

                if (activeBlock != null) {
                    HorizontalDivider()
                    Text("Text Effects & Case", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        TextEffectStyle.entries.forEach { fx ->
                            FilterChip(
                                selected = activeBlock.textEffect == fx,
                                onClick = { onUpdateParagraph { copy(textEffect = fx) } },
                                label = { Text(fx.label, maxLines = 1) },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onToggleDoubleStrike, modifier = Modifier.weight(1f)) {
                            Text("Double Strike", maxLines = 1)
                        }
                        OutlinedButton(onClick = onToggleCase, modifier = Modifier.weight(1f)) {
                            Text("tOGGLE cASE", maxLines = 1)
                        }
                    }

                    HorizontalDivider()
                    Text("Direction & Letter Spacing", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Right-to-Left (RTL) paragraph")
                        Switch(
                            checked = activeBlock.isRtl,
                            onCheckedChange = { v -> onUpdateParagraph { copy(isRtl = v) } },
                        )
                    }
                    Text(
                        "Letter Spacing: ${"%.1f".format(letterSpacing)} sp",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = letterSpacing,
                        onValueChange = { letterSpacing = it },
                        onValueChangeFinished = { onUpdateParagraph { copy(letterSpacingSp = letterSpacing) } },
                        valueRange = -1.0f..6.0f,
                    )

                    HorizontalDivider()
                    Text("Pagination Controls", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Keep with Next")
                            Text("Prevent orphaned headings at page bottom", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = activeBlock.keepWithNext,
                            onCheckedChange = { v -> onUpdateParagraph { copy(keepWithNext = v) } },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Page Break Before")
                            Text("Always start this paragraph on a new page", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = activeBlock.pageBreakBefore,
                            onCheckedChange = { v -> onUpdateParagraph { copy(pageBreakBefore = v) } },
                        )
                    }
                }

                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.SortByAlpha, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sort Consecutive Paragraphs / List", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    ParagraphSortOrder.entries.take(3).forEach { ord ->
                        OutlinedButton(onClick = { onSortParagraphs(ord); onDismiss() }, modifier = Modifier.weight(1f)) {
                            Text(ord.label, maxLines = 1)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    ParagraphSortOrder.entries.drop(3).forEach { ord ->
                        OutlinedButton(onClick = { onSortParagraphs(ord); onDismiss() }, modifier = Modifier.weight(1f)) {
                            Text(ord.label, maxLines = 1)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Done") }
                }
            }
        }
    }
}
