package com.example.ui.editor

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.LocalPostOffice
import androidx.compose.material.icons.outlined.NavigateBefore
import androidx.compose.material.icons.outlined.NavigateNext
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.UploadFile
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DocBlock
import com.example.data.model.PageSetup
import com.example.data.model.WordDocument

@Composable
fun ImmersiveReaderDialog(
    doc: WordDocument,
    onDismiss: () -> Unit,
) {
    var toneIdx by remember { mutableIntStateOf(1) } // 0=Paper, 1=Sepia, 2=Dark
    var widthIdx by remember { mutableIntStateOf(1) } // 0=Narrow, 1=Medium, 2=Wide
    var fontSizeSp by remember { mutableFloatStateOf(18f) }
    var focusLines by remember { mutableIntStateOf(0) } // 0=Off, 1=1-line, 3=3-line
    var focusFraction by remember { mutableFloatStateOf(0.42f) }

    val bg = when (toneIdx) {
        0 -> Color(0xFFFFFFFF)
        1 -> Color(0xFFF6EEDB)
        else -> Color(0xFF14181F)
    }
    val fg = when (toneIdx) {
        0 -> Color(0xFF1B2028)
        1 -> Color(0xFF3E3122)
        else -> Color(0xFFE6EAF0)
    }
    val maxW = when (widthIdx) {
        0 -> 420.dp
        1 -> 600.dp
        else -> 820.dp
    }
    val paragraphs = remember(doc.blocks) {
        doc.blocks.filterIsInstance<DocBlock.Paragraph>().filter { it.text.isNotBlank() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(color = bg, modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.AutoStories, null, tint = fg, modifier = Modifier.padding(start = 8.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        doc.title.ifBlank { "Immersive Reader" },
                        color = fg,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close", tint = fg) }
                }

                // Body with optional draggable Line Focus ruler
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(focusLines) {
                            if (focusLines > 0) {
                                detectVerticalDragGestures { change, dragAmount ->
                                    change.consume()
                                    val h = size.height.coerceAtLeast(1).toFloat()
                                    focusFraction = (focusFraction + dragAmount / h).coerceIn(0.12f, 0.88f)
                                }
                            }
                        },
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = maxW)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (paragraphs.isEmpty()) {
                            Text("Nothing to read yet.", color = fg.copy(alpha = 0.65f), fontSize = fontSizeSp.sp)
                        } else {
                            paragraphs.forEach { p ->
                                val isHeading = p.kind.isBoldDefault
                                Text(
                                    text = p.text,
                                    color = fg,
                                    fontSize = if (isHeading) (fontSizeSp + 5f).sp else fontSizeSp.sp,
                                    fontWeight = if (isHeading) FontWeight.Bold else FontWeight.Normal,
                                    lineHeight = (fontSizeSp * 1.65f).sp,
                                )
                            }
                        }
                        Spacer(Modifier.height(120.dp))
                    }

                    // Line focus mask overlay
                    if (focusLines > 0) {
                        val bandHeight = if (focusLines == 1) 0.10f else 0.24f
                        val topEnd = (focusFraction - bandHeight / 2f).coerceIn(0f, 0.9f)
                        val botStart = (focusFraction + bandHeight / 2f).coerceIn(topEnd, 1f)
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.fillMaxWidth().weight(topEnd.coerceAtLeast(0.01f)).background(Color.Black.copy(alpha = 0.56f)))
                            Box(modifier = Modifier.fillMaxWidth().weight((botStart - topEnd).coerceAtLeast(0.05f)))
                            Box(modifier = Modifier.fillMaxWidth().weight((1f - botStart).coerceAtLeast(0.01f)).background(Color.Black.copy(alpha = 0.56f)))
                        }
                    }
                }

                // Controls footer
                Surface(
                    color = fg.copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf("Light", "Sepia", "Dark").forEachIndexed { i, lbl ->
                                FilterChip(selected = toneIdx == i, onClick = { toneIdx = i }, label = { Text(lbl) })
                            }
                            Spacer(Modifier.weight(1f))
                            listOf("S", "M", "L").forEachIndexed { i, lbl ->
                                FilterChip(selected = widthIdx == i, onClick = { widthIdx = i }, label = { Text(lbl) })
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Size", color = fg, style = MaterialTheme.typography.labelSmall)
                            Slider(value = fontSizeSp, onValueChange = { fontSizeSp = it }, valueRange = 13f..30f, modifier = Modifier.weight(1f))
                            listOf(0 to "Off", 1 to "1L", 3 to "3L").forEach { (lines, lbl) ->
                                FilterChip(selected = focusLines == lines, onClick = { focusLines = lines }, label = { Text(lbl) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MailMergeLiteDialog(
    doc: WordDocument,
    onInsertToken: (String) -> Unit,
    onExportMergedPdf: (List<WordDocument>, Uri) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var headers by remember { mutableStateOf<List<String>>(emptyList()) }
    var rows by remember { mutableStateOf<List<List<String>>>(emptyList()) }
    var previewIdx by remember { mutableIntStateOf(0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.readText().orEmpty()
            val parsed = parseCsvLines(raw)
            if (parsed.size < 2) {
                errorMsg = "CSV needs a header row and at least 1 recipient row."
            } else {
                headers = parsed.first().map { it.trim() }
                rows = parsed.drop(1)
                previewIdx = 0
                errorMsg = null
            }
        }.onFailure { errorMsg = it.message ?: "Could not read CSV" }
    }

    val mergedDocs = remember(doc, headers, rows) {
        if (headers.isEmpty() || rows.isEmpty()) emptyList()
        else rows.map { row -> applyMergeRow(doc, headers, row) }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null && mergedDocs.isNotEmpty()) {
            onExportMergedPdf(mergedDocs, uri)
            onDismiss()
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Email, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Mail Merge Lite", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close") }
                }
                Text(
                    "Import a local CSV list, insert {Field} tokens in your document, preview records, and export one merged PDF.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = { csvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.UploadFile, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (rows.isEmpty()) "Choose CSV Recipient List" else "CSV Loaded (${rows.size} recipients)")
                }
                errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

                if (headers.isNotEmpty()) {
                    Text("Tap a token to insert into active paragraph:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        headers.forEach { h ->
                            FilterChip(
                                selected = false,
                                onClick = { onInsertToken("{$h}") },
                                label = { Text("{$h}") },
                            )
                        }
                    }
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        IconButton(onClick = { previewIdx = (previewIdx - 1).coerceAtLeast(0) }, enabled = previewIdx > 0) {
                            Icon(Icons.Outlined.NavigateBefore, "Previous record")
                        }
                        Text(
                            "Record ${previewIdx + 1} / ${rows.size}",
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { previewIdx = (previewIdx + 1).coerceAtMost(rows.size - 1) }, enabled = previewIdx < rows.lastIndex) {
                            Icon(Icons.Outlined.NavigateNext, "Next record")
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp),
                    ) {
                        Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
                            val previewDoc = mergedDocs.getOrNull(previewIdx)
                            val previewText = previewDoc?.blocks
                                ?.filterIsInstance<DocBlock.Paragraph>()
                                ?.joinToString("\n") { it.text }
                                ?.take(600)
                                .orEmpty()
                            Text(previewText.ifBlank { "(Document has no paragraphs yet)" }, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Button(
                        onClick = { exportLauncher.launch("${doc.title.ifBlank { "Merged" }}_MailMerge.pdf") },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Merged PDF (${rows.size} records)")
                    }
                }
            }
        }
    }
}

@Composable
fun EnvelopesAndLabelsDialog(
    onApplyEnvelope: (String, String, PageSetup) -> Unit,
    onInsertLabelSheet: (String, Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Envelope, 1 = Labels
    var sizeIdx by remember { mutableIntStateOf(0) }
    var fromAddr by remember { mutableStateOf("") }
    var toAddr by remember { mutableStateOf("") }
    var labelText by remember { mutableStateOf("Name / Address\nStreet, City\nPhone:") }

    val envSizes = listOf(
        Triple("DL (220×110 mm)", 624, 312),
        Triple("#10 (241×105 mm)", 684, 297),
        Triple("C5 (229×162 mm)", 649, 459),
    )
    val labelGrids = listOf(
        Triple("2×4 (8 Labels)", 2, 4),
        Triple("2×5 (10 Labels)", 2, 5),
        Triple("3×7 (21 Labels)", 3, 7),
    )

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.LocalPostOffice, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Envelopes & Labels", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = mode == 0, onClick = { mode = 0; sizeIdx = 0 }, label = { Text("Envelope") })
                    FilterChip(selected = mode == 1, onClick = { mode = 1; sizeIdx = 0 }, label = { Text("Label Sheet") })
                }

                if (mode == 0) {
                    envSizes.forEachIndexed { idx, (lbl, _, _) ->
                        FilterChip(selected = sizeIdx == idx, onClick = { sizeIdx = idx }, label = { Text(lbl) })
                    }
                    OutlinedTextField(
                        value = fromAddr,
                        onValueChange = { fromAddr = it },
                        label = { Text("Return Address (Sender)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = toAddr,
                        onValueChange = { toAddr = it },
                        label = { Text("Delivery Address (Recipient)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            val (_, w, h) = envSizes[sizeIdx]
                            val setup = PageSetup(
                                useCustomSize = true,
                                customWidthPt = w,
                                customHeightPt = h,
                                useCustomMargins = true,
                                marginTopPt = 24f,
                                marginBottomPt = 24f,
                                marginLeftPt = 32f,
                                marginRightPt = 32f,
                                showPageNumbers = false,
                            )
                            onApplyEnvelope(fromAddr.trim(), toAddr.trim(), setup)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Create Envelope Layout") }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        labelGrids.forEachIndexed { idx, (lbl, _, _) ->
                            FilterChip(selected = sizeIdx == idx, onClick = { sizeIdx = idx }, label = { Text(lbl.substringBefore(" ")) })
                        }
                    }
                    OutlinedTextField(
                        value = labelText,
                        onValueChange = { labelText = it },
                        label = { Text("Label Content (repeated on sheet)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            val (_, cols, rows) = labelGrids[sizeIdx]
                            onInsertLabelSheet(labelText.trim(), cols, rows)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Insert Label Grid") }
                }
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                }
            }
        }
    }
}

private fun parseCsvLines(raw: String): List<List<String>> {
    return raw.lineSequence()
        .map { it.trimEnd('\r') }
        .filter { it.isNotBlank() }
        .map { line ->
            val out = mutableListOf<String>()
            val cur = StringBuilder()
            var inQuotes = false
            var i = 0
            while (i < line.length) {
                val ch = line[i]
                when {
                    ch == '"' -> {
                        if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                            cur.append('"'); i++
                        } else inQuotes = !inQuotes
                    }
                    ch == ',' && !inQuotes -> { out.add(cur.toString()); cur.clear() }
                    else -> cur.append(ch)
                }
                i++
            }
            out.add(cur.toString())
            out
        }
        .toList()
}

private fun applyMergeRow(doc: WordDocument, headers: List<String>, row: List<String>): WordDocument {
    fun sub(s: String): String {
        var r = s
        headers.forEachIndexed { idx, h ->
            r = r.replace("{$h}", row.getOrElse(idx) { "" })
        }
        return r
    }
    return doc.copy(
        blocks = doc.blocks.map { b ->
            when (b) {
                is DocBlock.Paragraph -> b.copy(text = sub(b.text), spans = emptyList())
                is DocBlock.Table -> b.copy(rows = b.rows.map { rowCells -> rowCells.map { it.copy(text = sub(it.text)) } })
                is DocBlock.WordArt -> b.copy(text = sub(b.text))
                is DocBlock.FormField -> b.copy(value = sub(b.value))
                else -> b
            }
        }
    )
}
