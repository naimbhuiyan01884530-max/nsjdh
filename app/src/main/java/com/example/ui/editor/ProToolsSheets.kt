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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CitationEntity
import com.example.data.local.SnippetEntity
import com.example.data.model.BookmarkItem
import com.example.data.model.CitationStyle
import com.example.data.model.DiffKind
import com.example.data.model.DiffLine
import com.example.data.model.FootnoteItem
import com.example.data.model.PageBorderStyle
import com.example.data.model.PageNumberFormat
import com.example.data.model.PageSetup
import com.example.data.model.StationeryStyle

data class CommandEntry(val title: String, val category: String, val action: () -> Unit)

@Composable
fun SnippetsDialog(
    snippets: List<SnippetEntity>,
    onAdd: (title: String, content: String) -> Unit,
    onDelete: (String) -> Unit,
    onInsert: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Snippets / Macros") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Text") }, modifier = Modifier.fillMaxWidth())
                Button(enabled = content.isNotBlank(), onClick = { onAdd(title.trim(), content); title = ""; content = "" }, modifier = Modifier.fillMaxWidth()) { Text("Save Snippet") }
                if (snippets.isNotEmpty()) {
                    LazyColumn(modifier = Modifier.height(180.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(snippets, key = { it.id }) { s ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().clickable { onInsert(s.content); onDismiss() },
                            ) {
                                Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(s.title, style = MaterialTheme.typography.labelLarge)
                                        Text(s.content, style = MaterialTheme.typography.bodySmall, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { onDelete(s.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun CitationsDialog(
    citations: List<CitationEntity>,
    onAdd: (author: String, year: String, title: String, source: String, url: String) -> Unit,
    onDelete: (String) -> Unit,
    onCite: (CitationEntity, CitationStyle) -> Unit,
    onInsertBibliography: (CitationStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    var style by remember { mutableStateOf(CitationStyle.APA) }
    var author by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("2026") }
    var title by remember { mutableStateOf("") }
    var source by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Citations & Bibliography") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CitationStyle.entries.forEach { st ->
                        FilterChip(selected = style == st, onClick = { style = st }, label = { Text(st.label, fontSize = 11.5.sp) })
                    }
                }
                OutlinedTextField(value = author, onValueChange = { author = it }, label = { Text("Author") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Year") }, singleLine = true, modifier = Modifier.width(84.dp))
                    OutlinedTextField(value = source, onValueChange = { source = it }, label = { Text("Journal/Book") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(enabled = author.isNotBlank() && title.isNotBlank(), onClick = {
                        onAdd(author, year, title, source, "")
                        author = ""; title = ""; source = ""
                    }, modifier = Modifier.weight(1f)) { Text("Add") }
                    TextButton(onClick = { onInsertBibliography(style); onDismiss() }) { Text("Insert Refs") }
                }
                citations.forEach { c ->
                    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f).clickable { onCite(c, style); onDismiss() }) {
                                Text("${c.author} (${c.year})", style = MaterialTheme.typography.labelMedium)
                                Text(c.title, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            }
                            IconButton(onClick = { onDelete(c.id) }) { Icon(Icons.Outlined.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp)) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun FootnotesBookmarksDialog(
    footnotes: List<FootnoteItem>,
    bookmarks: List<BookmarkItem>,
    onAddFootnote: (text: String, isEndnote: Boolean) -> Unit,
    onDeleteFootnote: (String) -> Unit,
    onAddBookmark: (label: String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onJump: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    var draft by remember { mutableStateOf("") }
    var isEndnote by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Notes & Bookmarks") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Notes (${footnotes.size})") })
                    FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Bookmarks (${bookmarks.size})") })
                }
                if (tab == 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = !isEndnote, onClick = { isEndnote = false }, label = { Text("Footnote") })
                        FilterChip(selected = isEndnote, onClick = { isEndnote = true }, label = { Text("Endnote") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = draft, onValueChange = { draft = it }, placeholder = { Text("Note text") }, singleLine = true, modifier = Modifier.weight(1f))
                        Button(enabled = draft.isNotBlank(), onClick = { onAddFootnote(draft, isEndnote); draft = "" }) { Text("Add") }
                    }
                    footnotes.forEach { fn ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (fn.isEndnote) "[e${fn.index}]" else "[${fn.index}]", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp))
                            Text(fn.text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 2)
                            IconButton(onClick = { onDeleteFootnote(fn.id) }) { Icon(Icons.Outlined.DeleteOutline, "Delete", modifier = Modifier.size(16.dp)) }
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = draft, onValueChange = { draft = it }, placeholder = { Text("Bookmark") }, singleLine = true, modifier = Modifier.weight(1f))
                        Button(enabled = draft.isNotBlank(), onClick = { onAddBookmark(draft); draft = "" }) { Text("Add") }
                    }
                    bookmarks.forEach { bm ->
                        Row(modifier = Modifier.fillMaxWidth().clickable { onJump(bm.blockId); onDismiss() }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(bm.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onDeleteBookmark(bm.id) }) { Icon(Icons.Outlined.DeleteOutline, "Delete", modifier = Modifier.size(16.dp)) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun CustomMarginsBorderDialog(
    pageSetup: PageSetup,
    onApply: (PageSetup) -> Unit,
    onDismiss: () -> Unit,
) {
    var top by remember { mutableFloatStateOf(pageSetup.effTopPt()) }
    var bottom by remember { mutableFloatStateOf(pageSetup.effBottomPt()) }
    var left by remember { mutableFloatStateOf(pageSetup.effLeftPt()) }
    var right by remember { mutableFloatStateOf(pageSetup.effRightPt()) }
    var borderStyle by remember { mutableStateOf(pageSetup.pageBorderStyle) }
    var borderColor by remember { mutableIntStateOf(pageSetup.pageBorderColorArgb) }
    var borderWidth by remember { mutableFloatStateOf(pageSetup.pageBorderWidthPt) }
    var columns by remember { mutableIntStateOf(pageSetup.columns) }
    var stationery by remember { mutableStateOf(pageSetup.stationery) }
    var lineNums by remember { mutableStateOf(pageSetup.showLineNumbers) }
    var diffFirst by remember { mutableStateOf(pageSetup.differentFirstPage) }
    var grid by remember { mutableStateOf(pageSetup.showGridlines) }
    var numFmt by remember { mutableStateOf(pageSetup.pageNumberFormat) }
    var wmOpacity by remember { mutableFloatStateOf(pageSetup.watermarkOpacity) }
    var wmAngle by remember { mutableFloatStateOf(pageSetup.watermarkAngleDeg) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Margins, Border & Paper") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Margins (pt): T ${top.toInt()}  B ${bottom.toInt()}  L ${left.toInt()}  R ${right.toInt()}", style = MaterialTheme.typography.labelMedium)
                Slider(value = top, onValueChange = { top = it }, valueRange = 18f..120f)
                Slider(value = bottom, onValueChange = { bottom = it }, valueRange = 18f..120f)
                Slider(value = left, onValueChange = { left = it }, valueRange = 18f..120f)
                Slider(value = right, onValueChange = { right = it }, valueRange = 18f..120f)

                Text("Page Border", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PageBorderStyle.entries.forEach { bs ->
                        FilterChip(selected = borderStyle == bs, onClick = { borderStyle = bs }, label = { Text(bs.label, fontSize = 11.sp) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0xFF2B579A.toInt(), 0xFF1F242D.toInt(), 0xFF9E3B3B.toInt(), 0xFF2E6B47.toInt(), 0xFF7B6347.toInt()).forEach { c ->
                        Box(
                            modifier = Modifier.size(26.dp).clip(CircleShape).background(Color(c))
                                .border(if (borderColor == c) 2.5.dp else 1.dp, if (borderColor == c) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                                .clickable { borderColor = c },
                        )
                    }
                }
                Slider(value = borderWidth, onValueChange = { borderWidth = it }, valueRange = 0.8f..4f)

                Text("Columns", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 2, 3).forEach { col ->
                        FilterChip(selected = columns == col, onClick = { columns = col }, label = { Text("$col Col") })
                    }
                }

                Text("Stationery Paper", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StationeryStyle.entries.forEach { st ->
                        FilterChip(selected = stationery == st, onClick = { stationery = st }, label = { Text(st.label, fontSize = 11.sp) })
                    }
                }

                Text("Page # Format", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PageNumberFormat.entries.forEach { fmt ->
                        FilterChip(selected = numFmt == fmt, onClick = { numFmt = fmt }, label = { Text(fmt.label, fontSize = 11.sp) })
                    }
                }

                Text("Watermark Opacity ${(wmOpacity * 100).toInt()}%  •  Angle ${wmAngle.toInt()}°", style = MaterialTheme.typography.labelSmall)
                Slider(value = wmOpacity, onValueChange = { wmOpacity = it }, valueRange = 0.03f..0.3f)
                Slider(value = wmAngle, onValueChange = { wmAngle = it }, valueRange = -60f..60f)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Line Numbers", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = lineNums, onCheckedChange = { lineNums = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Gridlines", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = grid, onCheckedChange = { grid = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Different First Page H/F", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = diffFirst, onCheckedChange = { diffFirst = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onApply(
                    pageSetup.copy(
                        useCustomMargins = true,
                        marginTopPt = top, marginBottomPt = bottom, marginLeftPt = left, marginRightPt = right,
                        pageBorderStyle = borderStyle, pageBorderColorArgb = borderColor, pageBorderWidthPt = borderWidth,
                        columns = columns, stationery = stationery, showLineNumbers = lineNums,
                        differentFirstPage = diffFirst, showGridlines = grid, pageNumberFormat = numFmt,
                        watermarkOpacity = wmOpacity, watermarkAngleDeg = wmAngle,
                    )
                )
                onDismiss()
            }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun DiffCompareDialog(diffLines: List<DiffLine>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compare Changes") },
        text = {
            if (diffLines.isEmpty()) Text("No differences", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                items(diffLines) { line ->
                    val bg = when (line.kind) {
                        DiffKind.ADDED -> Color(0x282E6B47)
                        DiffKind.REMOVED -> Color(0x289E3B3B)
                        DiffKind.SAME -> Color.Transparent
                    }
                    val prefix = when (line.kind) { DiffKind.ADDED -> "+ "; DiffKind.REMOVED -> "- "; DiffKind.SAME -> "  " }
                    Text(
                        prefix + line.text,
                        fontSize = 12.sp,
                        modifier = Modifier.fillMaxWidth().background(bg, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 3.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun ClipboardHistoryDialog(
    items: List<String>,
    onPaste: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Clipboard Ring", modifier = Modifier.weight(1f))
                if (items.isNotEmpty()) TextButton(onClick = onClear) { Text("Clear") }
            }
        },
        text = {
            if (items.isEmpty()) Text("Empty", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else LazyColumn(modifier = Modifier.height(240.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(items) { snippet ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth().clickable { onPaste(snippet); onDismiss() },
                    ) {
                        Text(snippet, maxLines = 2, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun CommandPaletteDialog(
    commands: List<CommandEntry>,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, commands) {
        if (query.isBlank()) commands
        else commands.filter { it.title.contains(query, ignoreCase = true) || it.category.contains(query, ignoreCase = true) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Commands") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search tools...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(modifier = Modifier.height(310.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(filtered) { cmd ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth().clickable { onDismiss(); cmd.action() },
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(cmd.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                Text(cmd.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun PinLockDialog(
    title: String,
    isRemovingAllowed: Boolean = false,
    errorText: String? = null,
    onSubmit: (String) -> Unit,
    onRemove: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 6) pin = it.filter(Char::isDigit) },
                    label = { Text("4–6 digits") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (errorText != null) Text(errorText, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                if (isRemovingAllowed && onRemove != null) {
                    TextButton(onClick = { onRemove(); onDismiss() }) { Text("Remove PIN", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            Button(enabled = pin.length >= 4, onClick = { onSubmit(pin) }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun PdfImportChoiceDialog(
    fileName: String,
    onAnnotate: () -> Unit,
    onExtractText: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(fileName, maxLines = 1) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onAnnotate(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Annotate / Organize PDF")
                }
                HorizontalDivider()
                Button(onClick = { onExtractText(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Extract Editable Text")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
