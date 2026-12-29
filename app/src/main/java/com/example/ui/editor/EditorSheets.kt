package com.example.ui.editor

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.local.ExportFormat
import com.example.data.local.RevisionEntity
import com.example.data.model.DocBlock
import com.example.data.model.DocComment
import com.example.data.model.DocumentStats
import com.example.data.model.PageSetup
import com.example.data.model.ParagraphKind
import com.example.data.model.ProofIssue
import com.example.data.model.TableStylePreset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TablePickerDialog(
    onDismiss: () -> Unit,
    onInsert: (rows: Int, cols: Int, preset: TableStylePreset) -> Unit,
) {
    var rows by remember { mutableIntStateOf(3) }
    var cols by remember { mutableIntStateOf(3) }
    var preset by remember { mutableStateOf(TableStylePreset.BLUE_HEADER) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insert Table") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("$rows × $cols", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 1..6) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (c in 1..6) {
                                val selected = r <= rows && c <= cols
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .border(
                                            width = 0.8.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outline,
                                            shape = RoundedCornerShape(4.dp),
                                        )
                                        .clickable {
                                            rows = r
                                            cols = c
                                        },
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(TableStylePreset.BLUE_HEADER, TableStylePreset.CLASSIC, TableStylePreset.STRIPED).forEach { p ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (preset == p) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable { preset = p },
                        ) {
                            Text(
                                text = p.label,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onInsert(rows, cols, preset); onDismiss() }) { Text("Insert") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private data class DrawStroke(val points: List<Offset>, val colorArgb: Int, val widthPx: Float)

@Composable
fun DrawingCanvasDialog(
    onDismiss: () -> Unit,
    onSave: (Bitmap) -> Unit,
) {
    val strokes = remember { mutableStateListOf<DrawStroke>() }
    var currentPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var activeColor by remember { mutableIntStateOf(0xFF1F242D.toInt()) }
    var activeWidth by remember { mutableStateOf(6f) }
    var canvasSize by remember { mutableStateOf(IntSize(900, 560)) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Draw", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { strokes.clear() }) { Text("Clear") }
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, contentDescription = "Close") }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFFAFBFD))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(activeColor, activeWidth) {
                            detectDragGestures(
                                onDragStart = { start -> currentPoints = listOf(start) },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentPoints = currentPoints + change.position
                                },
                                onDragEnd = {
                                    if (currentPoints.size >= 2) {
                                        strokes.add(DrawStroke(currentPoints, activeColor, activeWidth))
                                    }
                                    currentPoints = emptyList()
                                },
                            )
                        },
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        for (s in strokes) {
                            if (s.points.size < 2) continue
                            val path = Path().apply {
                                moveTo(s.points.first().x, s.points.first().y)
                                s.points.drop(1).forEach { lineTo(it.x, it.y) }
                            }
                            drawPath(
                                path = path,
                                color = Color(s.colorArgb),
                                style = Stroke(width = s.widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }
                        if (currentPoints.size >= 2) {
                            val path = Path().apply {
                                moveTo(currentPoints.first().x, currentPoints.first().y)
                                currentPoints.drop(1).forEach { lineTo(it.x, it.y) }
                            }
                            drawPath(
                                path = path,
                                color = Color(activeColor),
                                style = Stroke(width = activeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(0xFF1F242D.toInt(), 0xFF2B579A.toInt(), 0xFF9E3B3B.toInt(), 0xFF2E6B47.toInt(), 0xFFF2C94C.toInt()).forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(
                                    width = if (activeColor == c) 2.5.dp else 1.dp,
                                    color = if (activeColor == c) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape,
                                )
                                .clickable { activeColor = c },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    listOf(4f to "S", 9f to "M", 18f to "L").forEach { (w, lbl) ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (activeWidth == w) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable { activeWidth = w },
                        ) {
                            Text(lbl, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = strokes.isNotEmpty(),
                        onClick = {
                            val w = canvasSize.width.coerceAtLeast(300)
                            val h = canvasSize.height.coerceAtLeast(200)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            val c = AndroidCanvas(bmp)
                            c.drawColor(android.graphics.Color.WHITE)
                            for (s in strokes) {
                                val p = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                                    color = s.colorArgb
                                    strokeWidth = s.widthPx
                                    style = AndroidPaint.Style.STROKE
                                    strokeCap = AndroidPaint.Cap.ROUND
                                    strokeJoin = AndroidPaint.Join.ROUND
                                }
                                val path = android.graphics.Path().apply {
                                    moveTo(s.points.first().x, s.points.first().y)
                                    s.points.drop(1).forEach { lineTo(it.x, it.y) }
                                }
                                c.drawPath(path, p)
                            }
                            onSave(bmp)
                            onDismiss()
                        },
                    ) { Text("Insert") }
                }
            }
        }
    }
}

@Composable
fun LinkDialog(onDismiss: () -> Unit, onInsert: (String) -> Unit) {
    var url by remember { mutableStateOf("https://") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insert Link") },
        text = {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = { onInsert(url); onDismiss() }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun SymbolsDialog(onDismiss: () -> Unit, onSelect: (String) -> Unit) {
    val symbols = listOf("©", "®", "™", "§", "¶", "•", "—", "–", "…", "°", "±", "×", "÷", "≠", "≤", "≥", "∞", "√", "∑", "π", "→", "←", "↑", "↓", "✓", "★", "৳", "$", "€", "£")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Symbols") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                symbols.chunked(6).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { sym ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clickable {
                                        onSelect(sym)
                                        onDismiss()
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(sym, fontSize = 18.sp)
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
fun HeaderFooterDialog(
    pageSetup: PageSetup,
    onDismiss: () -> Unit,
    onSave: (header: String, footer: String, watermark: String, showPageNum: Boolean) -> Unit,
) {
    var header by remember { mutableStateOf(pageSetup.headerText) }
    var footer by remember { mutableStateOf(pageSetup.footerText) }
    var watermark by remember { mutableStateOf(pageSetup.watermarkText) }
    var showNum by remember { mutableStateOf(pageSetup.showPageNumbers) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Header, Footer & Watermark") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = header, onValueChange = { header = it }, label = { Text("Header") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = footer, onValueChange = { footer = it }, label = { Text("Footer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = watermark, onValueChange = { watermark = it }, label = { Text("Watermark") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Page Numbers", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = showNum, onCheckedChange = { showNum = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(header.trim(), footer.trim(), watermark.trim(), showNum); onDismiss() }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun StatsReviewDialog(
    stats: DocumentStats,
    proofIssues: List<ProofIssue>,
    onJumpToBlock: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Word Count & Proofing") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatRow("Words", stats.words.toString())
                StatRow("Characters", stats.characters.toString())
                StatRow("No spaces", stats.charactersNoSpaces.toString())
                StatRow("Paragraphs", stats.paragraphs.toString())
                StatRow("Sentences", stats.sentences.toString())
                StatRow("Pages", stats.estimatedPages.toString())
                StatRow("Reading time", "${stats.readingMinutes} min")
                if (stats.tables > 0) StatRow("Tables", stats.tables.toString())
                if (stats.images > 0) StatRow("Images", stats.images.toString())

                if (proofIssues.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Review (${proofIssues.size})", style = MaterialTheme.typography.titleSmall)
                    LazyColumn(modifier = Modifier.height(140.dp)) {
                        items(proofIssues) { issue ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onJumpToBlock(issue.blockId)
                                        onDismiss()
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(issue.kind, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(issue.snippet, style = MaterialTheme.typography.bodySmall, maxLines = 1)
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
private fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
fun CommentsDialog(
    comments: List<DocComment>,
    onAdd: (String) -> Unit,
    onToggleResolve: (String) -> Unit,
    onDelete: (String) -> Unit,
    onJump: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Comments") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Add comment") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        enabled = draft.isNotBlank(),
                        onClick = { onAdd(draft); draft = "" },
                    ) { Text("Add") }
                }
                if (comments.isNotEmpty()) {
                    LazyColumn(modifier = Modifier.height(210.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(comments, key = { it.id }) { c ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (c.resolved) 0.4f else 0.85f),
                                modifier = Modifier.fillMaxWidth().clickable { onJump(c.blockId); onDismiss() },
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(c.text, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(c.timestamp)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { onToggleResolve(c.id) }) {
                                        Icon(
                                            Icons.Outlined.CheckCircle,
                                            contentDescription = "Resolve",
                                            tint = if (c.resolved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { onDelete(c.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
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
fun RevisionHistoryDialog(
    revisions: List<RevisionEntity>,
    onSaveSnapshot: (String) -> Unit,
    onRestore: (RevisionEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    var label by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Version History") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        placeholder = { Text("Snapshot name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = {
                        onSaveSnapshot(label.ifBlank { "Snapshot" })
                        label = ""
                    }) { Text("Save") }
                }
                if (revisions.isNotEmpty()) {
                    LazyColumn(modifier = Modifier.height(210.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(revisions, key = { it.id }) { rev ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rev.label, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${rev.wordCount} words  •  " +
                                                SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(rev.createdAt)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { onRestore(rev); onDismiss() }) {
                                        Icon(Icons.Outlined.Restore, contentDescription = "Restore", tint = MaterialTheme.colorScheme.primary)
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
fun OutlinePaneDialog(
    blocks: List<DocBlock>,
    onJump: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val headings = remember(blocks) {
        blocks.filterIsInstance<DocBlock.Paragraph>().filter {
            it.text.isNotBlank() && it.kind in setOf(
                ParagraphKind.TITLE,
                ParagraphKind.HEADING_1,
                ParagraphKind.HEADING_2,
                ParagraphKind.HEADING_3,
            )
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Outline") },
        text = {
            if (headings.isEmpty()) {
                Text("No headings", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    items(headings, key = { it.id }) { h ->
                        val indent = when (h.kind) {
                            ParagraphKind.HEADING_2 -> 14.dp
                            ParagraphKind.HEADING_3 -> 28.dp
                            else -> 0.dp
                        }
                        Text(
                            text = h.text,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (h.kind == ParagraphKind.TITLE || h.kind == ParagraphKind.HEADING_1) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onJump(h.id); onDismiss() }
                                .padding(start = indent, top = 8.dp, bottom = 8.dp),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun ExportShareDialog(
    onSaveAs: (ExportFormat) -> Unit,
    onShare: (ExportFormat) -> Unit,
    onPrint: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export & Share") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExportFormat.entries.forEach { format ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(format.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            TextButton(onClick = { onSaveAs(format); onDismiss() }) { Text("Save") }
                            IconButton(onClick = { onShare(format); onDismiss() }) {
                                Icon(Icons.Outlined.Share, contentDescription = "Share ${format.label}", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { onPrint(); onDismiss() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Print")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
