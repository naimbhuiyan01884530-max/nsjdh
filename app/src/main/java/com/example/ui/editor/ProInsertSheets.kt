package com.example.ui.editor

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import com.example.data.local.SignatureEntity
import com.example.data.model.ChartType
import com.example.data.model.CoverStyle
import com.example.data.model.DiagramType
import com.example.data.model.DocBlock
import com.example.data.model.OverlayKind
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChartEditorDialog(
    initial: DocBlock.Chart? = null,
    onDismiss: () -> Unit,
    onSave: (ChartType, String, List<String>, List<Float>, Boolean) -> Unit,
) {
    var type by remember { mutableStateOf(initial?.chartType ?: ChartType.BAR) }
    var title by remember { mutableStateOf(initial?.title ?: "Quarterly Summary") }
    var labelsText by remember { mutableStateOf(initial?.labels?.joinToString(", ") ?: "Q1, Q2, Q3, Q4") }
    var valuesText by remember { mutableStateOf(initial?.series?.firstOrNull()?.values?.joinToString(", ") { if (it % 1f == 0f) it.toInt().toString() else it.toString() } ?: "28, 45, 38, 62") }
    var showLegend by remember { mutableStateOf(initial?.showLegend ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Insert Chart" else "Edit Chart") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChartType.entries.forEach { ct ->
                        FilterChip(selected = type == ct, onClick = { type = ct }, label = { Text(ct.label, fontSize = 11.5.sp) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = labelsText, onValueChange = { labelsText = it }, label = { Text("Labels (comma)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = valuesText, onValueChange = { valuesText = it }, label = { Text("Values (comma)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Legend", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = showLegend, onCheckedChange = { showLegend = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val labels = labelsText.split(',').map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("A", "B", "C") }
                val values = valuesText.split(',').mapNotNull { it.trim().toFloatOrNull() }.ifEmpty { listOf(20f, 40f, 30f) }
                onSave(type, title.trim(), labels, values, showLegend)
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun DiagramEditorDialog(
    initial: DocBlock.Diagram? = null,
    onDismiss: () -> Unit,
    onSave: (DiagramType, String, List<String>) -> Unit,
) {
    var type by remember { mutableStateOf(initial?.diagramType ?: DiagramType.PROCESS) }
    var title by remember { mutableStateOf(initial?.title ?: "Workflow") }
    var nodesText by remember { mutableStateOf(initial?.nodes?.joinToString(", ") ?: "Plan, Build, Review, Ship") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Insert Diagram" else "Edit Diagram") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DiagramType.entries.forEach { dt ->
                        FilterChip(selected = type == dt, onClick = { type = dt }, label = { Text(dt.label, fontSize = 11.5.sp) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = nodesText, onValueChange = { nodesText = it }, label = { Text("Steps (comma)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                val nodes = nodesText.split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(6).ifEmpty { listOf("A", "B", "C") }
                onSave(type, title.trim(), nodes)
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun EquationBuilderDialog(
    initial: DocBlock.Equation? = null,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var tfv by remember {
        val initText = initial?.formula ?: "x = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}"
        mutableStateOf(
            androidx.compose.ui.text.input.TextFieldValue(
                text = initText,
                selection = androidx.compose.ui.text.TextRange(initText.length),
            )
        )
    }
    var label by remember { mutableStateOf(initial?.label ?: "") }
    var fracNum by remember { mutableStateOf("") }
    var fracDen by remember { mutableStateOf("") }
    var showFracHelper by remember { mutableStateOf(false) }

    fun insertAtCursor(snippet: String) {
        val text = tfv.text
        val start = minOf(tfv.selection.start, tfv.selection.end).coerceIn(0, text.length)
        val end = maxOf(tfv.selection.start, tfv.selection.end).coerceIn(start, text.length)
        val updated = text.substring(0, start) + snippet + text.substring(end)
        val newPos = start + snippet.length
        tfv = androidx.compose.ui.text.input.TextFieldValue(
            text = updated,
            selection = androidx.compose.ui.text.TextRange(newPos),
        )
    }

    val structures = listOf(
        "লব/হর" to "\\frac{a}{b}",
        "∑ Sum" to "\\sum_{i=1}^{n} ",
        "∫ Int" to "\\int_{a}^{b} f(x) dx",
        "∏ Prod" to "\\prod_{k=1}^{n} ",
        "lim" to "\\lim_{x \\to 0} ",
        "√ Root" to "\\sqrt{x}",
        "ⁿ√" to "\\sqrt[3]{x}",
        "d/dx" to "\\frac{d}{dx}",
        "xⁿ" to "^{2}",
        "xᵢ" to "_{i}",
        "2×2 Mat" to "\\mat{a,b;c,d}",
        "3×3 Mat" to "\\mat{1,0,0;0,1,0;0,0,1}",
        "প্রশ্ন:" to "প্রশ্ন ১: মান নির্ণয় কর:\n",
        "↵ Line" to "\n",
    )

    val templates = listOf(
        "Quadratic" to "x = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}",
        "Integral" to "\\int_{0}^{1} \\frac{x^2 + 1}{x + 1} dx",
        "Sum Series" to "\\sum_{k=1}^{n} k = \\frac{n(n+1)}{2}",
        "Limit" to "\\lim_{x \\to 0} \\frac{\\sin x}{x} = 1",
        "Matrix" to "A = \\mat{2,-1;3,4}",
        "বাংলা প্রশ্ন" to "প্রশ্ন ১: সমাধান কর:\n\\int_{0}^{\\pi} \\sin x dx = 2",
    )

    val symbols = listOf(
        "α", "β", "γ", "θ", "λ", "μ", "π", "σ", "φ", "ω", "Δ", "Ω",
        "±", "×", "÷", "≠", "≤", "≥", "≈", "∞", "∂", "∇", "∈", "∉",
        "∪", "∩", "→", "⇒", "∠", "°", "∴", "∵",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Equation Builder")
                FilterChip(
                    selected = showFracHelper,
                    onClick = { showFracHelper = !showFracHelper },
                    label = { Text("লব/হর", fontSize = 11.sp) },
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Live textbook preview box (matches exported PDF 1:1!)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(10.dp)),
                ) {
                    Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                        MathEquationView(
                            formula = tfv.text.ifBlank { "E = mc^2" },
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSizeSp = 17f,
                            centerHorizontally = !tfv.text.contains('\n'),
                        )
                    }
                }

                // Quick phone-friendly লব/হর fill-in helper
                if (showFracHelper) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = fracNum,
                            onValueChange = { fracNum = it },
                            label = { Text("লব (Top)", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = fracDen,
                            onValueChange = { fracDen = it },
                            label = { Text("হর (Bottom)", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    TextButton(
                        onClick = {
                            val n = fracNum.ifBlank { "a" }
                            val d = fracDen.ifBlank { "b" }
                            insertAtCursor("\\frac{$n}{$d}")
                            fracNum = ""
                            fracDen = ""
                            showFracHelper = false
                        },
                        modifier = Modifier.align(Alignment.End),
                    ) { Text("Insert লব/হর") }
                }

                OutlinedTextField(
                    value = tfv,
                    onValueChange = { tfv = it },
                    label = { Text("Formula / Question") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("STRUCTURES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    structures.forEach { (chipLabel, code) ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.clickable { insertAtCursor(code) },
                        ) {
                            Text(
                                text = chipLabel,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }
                }

                Text("TEMPLATES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    templates.forEach { (name, tpl) ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                tfv = androidx.compose.ui.text.input.TextFieldValue(
                                    text = tpl,
                                    selection = androidx.compose.ui.text.TextRange(tpl.length),
                                )
                            },
                            label = { Text(name, fontSize = 11.5.sp) },
                        )
                    }
                }

                Text("SYMBOLS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    symbols.forEach { sym ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable { insertAtCursor(sym) },
                        ) {
                            Text(sym, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp))
                        }
                    }
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Number / Marks (e.g. (1) or [5])") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(tfv.text.trim(), label.trim()); onDismiss() }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun QrBarcodeDialog(
    onDismiss: () -> Unit,
    onInsert: (payload: String, isQr: Boolean, caption: String) -> Unit,
) {
    var isQr by remember { mutableStateOf(true) }
    var payload by remember { mutableStateOf("") }
    var caption by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("QR & Barcode") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = isQr, onClick = { isQr = true }, label = { Text("QR Code") })
                    FilterChip(selected = !isQr, onClick = { isQr = false }, label = { Text("Code 128") })
                }
                OutlinedTextField(value = payload, onValueChange = { payload = it }, label = { Text("Content") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = caption, onValueChange = { caption = it }, label = { Text("Caption") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(enabled = payload.isNotBlank(), onClick = { onInsert(payload.trim(), isQr, caption.trim()); onDismiss() }) { Text("Insert") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun CoverPageDialog(
    initial: DocBlock.CoverPage? = null,
    onDismiss: () -> Unit,
    onSave: (CoverStyle, String, String, String, String) -> Unit,
) {
    var style by remember { mutableStateOf(initial?.style ?: CoverStyle.MODERN_SLATE) }
    var title by remember { mutableStateOf(initial?.title ?: "Document Title") }
    var subtitle by remember { mutableStateOf(initial?.subtitle ?: "Subtitle") }
    var author by remember { mutableStateOf(initial?.author ?: "") }
    var dateText by remember { mutableStateOf(initial?.dateText?.ifBlank { null } ?: SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(Date())) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cover Page") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CoverStyle.entries.forEach { st ->
                        FilterChip(selected = style == st, onClick = { style = st }, label = { Text(st.label, fontSize = 11.5.sp) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("Subtitle") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = author, onValueChange = { author = it }, label = { Text("Author") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dateText, onValueChange = { dateText = it }, label = { Text("Date") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { Button(onClick = { onSave(style, title.trim(), subtitle.trim(), author.trim(), dateText.trim()); onDismiss() }) { Text("Apply") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ShapesAndStampsDialog(
    onDismiss: () -> Unit,
    onInsertOverlay: (kind: OverlayKind, text: String, strokeArgb: Int, fillArgb: Int) -> Unit,
) {
    var noteText by remember { mutableStateOf("") }
    val shapes = listOf(
        OverlayKind.RECT, OverlayKind.ROUNDED_RECT, OverlayKind.CIRCLE,
        OverlayKind.TRIANGLE, OverlayKind.DIAMOND, OverlayKind.STAR,
        OverlayKind.HEART, OverlayKind.HEXAGON, OverlayKind.BANNER,
        OverlayKind.BRACKET, OverlayKind.ARROW, OverlayKind.LINE,
        OverlayKind.CALLOUT,
    )
    val accent = MaterialTheme.colorScheme.primary
    val fillTint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Shapes & Text Boxes") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("SHAPES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                shapes.chunked(4).forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { k ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                    .clickable {
                                        val defFill = if (k == OverlayKind.ARROW || k == OverlayKind.LINE || k == OverlayKind.BRACKET) 0x00000000 else 0xFFDBEAFE.toInt()
                                        onInsertOverlay(k, "", 0xFF2B579A.toInt(), defFill)
                                        onDismiss()
                                    },
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    ShapeMiniVectorPreview(
                                        kind = k,
                                        strokeColor = accent,
                                        fillColor = fillTint,
                                        modifier = Modifier.size(30.dp),
                                    )
                                    Text(
                                        text = k.label,
                                        fontSize = 9.5.sp,
                                        maxLines = 1,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Text("TEXT BOX / NOTE / REDACT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(value = noteText, onValueChange = { noteText = it }, label = { Text("Text (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { onInsertOverlay(OverlayKind.TEXT_BOX, noteText.ifBlank { "Text Box" }, 0xFF2B579A.toInt(), 0xFFFFFFFF.toInt()); onDismiss() }, modifier = Modifier.weight(1f)) { Text("Box", fontSize = 11.sp) }
                    OutlinedButton(onClick = { onInsertOverlay(OverlayKind.STICKY_NOTE, noteText.ifBlank { "Note" }, 0xFFC4A025.toInt(), 0xFFFFF4B8.toInt()); onDismiss() }, modifier = Modifier.weight(1f)) { Text("Note", fontSize = 11.sp) }
                    OutlinedButton(onClick = { onInsertOverlay(OverlayKind.REDACTION, "", 0xFF000000.toInt(), 0xFF000000.toInt()); onDismiss() }, modifier = Modifier.weight(1f)) { Text("Redact", fontSize = 11.sp) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
internal fun ShapeMiniVectorPreview(
    kind: OverlayKind,
    strokeColor: Color,
    fillColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val pad = 3.dp.toPx()
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val iw = w - pad * 2
        val ih = h - pad * 2

        when (kind) {
            OverlayKind.RECT -> {
                drawRect(fillColor, Offset(pad, pad + ih * 0.14f), androidx.compose.ui.geometry.Size(iw, ih * 0.72f))
                drawRect(strokeColor, Offset(pad, pad + ih * 0.14f), androidx.compose.ui.geometry.Size(iw, ih * 0.72f), style = stroke)
            }
            OverlayKind.ROUNDED_RECT -> {
                val cr = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx(), 6.dp.toPx())
                drawRoundRect(fillColor, Offset(pad, pad + ih * 0.14f), androidx.compose.ui.geometry.Size(iw, ih * 0.72f), cr)
                drawRoundRect(strokeColor, Offset(pad, pad + ih * 0.14f), androidx.compose.ui.geometry.Size(iw, ih * 0.72f), cr, style = stroke)
            }
            OverlayKind.CIRCLE -> {
                drawOval(fillColor, Offset(pad, pad), androidx.compose.ui.geometry.Size(iw, ih))
                drawOval(strokeColor, Offset(pad, pad), androidx.compose.ui.geometry.Size(iw, ih), style = stroke)
            }
            OverlayKind.TRIANGLE -> {
                val p = Path().apply {
                    moveTo(w / 2f, pad)
                    lineTo(w - pad, h - pad)
                    lineTo(pad, h - pad)
                    close()
                }
                drawPath(p, fillColor)
                drawPath(p, strokeColor, style = stroke)
            }
            OverlayKind.DIAMOND -> {
                val p = Path().apply {
                    moveTo(w / 2f, pad)
                    lineTo(w - pad, h / 2f)
                    lineTo(w / 2f, h - pad)
                    lineTo(pad, h / 2f)
                    close()
                }
                drawPath(p, fillColor)
                drawPath(p, strokeColor, style = stroke)
            }
            OverlayKind.STAR -> {
                val cx = w / 2f; val cy = h / 2f
                val rOut = minOf(iw, ih) * 0.48f
                val rIn = rOut * 0.45f
                val p = Path()
                for (i in 0 until 10) {
                    val ang = Math.toRadians((i * 36 - 90).toDouble())
                    val r = if (i % 2 == 0) rOut else rIn
                    val x = cx + (r * kotlin.math.cos(ang)).toFloat()
                    val y = cy + (r * kotlin.math.sin(ang)).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                drawPath(p, fillColor)
                drawPath(p, strokeColor, style = stroke)
            }
            OverlayKind.HEART -> {
                val p = Path().apply {
                    moveTo(w * 0.5f, h * 0.86f)
                    cubicTo(w * 0.1f, h * 0.58f, w * 0.08f, h * 0.18f, w * 0.34f, h * 0.22f)
                    cubicTo(w * 0.44f, h * 0.24f, w * 0.5f, h * 0.34f, w * 0.5f, h * 0.34f)
                    cubicTo(w * 0.5f, h * 0.34f, w * 0.56f, h * 0.24f, w * 0.66f, h * 0.22f)
                    cubicTo(w * 0.92f, h * 0.18f, w * 0.9f, h * 0.58f, w * 0.5f, h * 0.86f)
                    close()
                }
                drawPath(p, fillColor)
                drawPath(p, strokeColor, style = stroke)
            }
            OverlayKind.HEXAGON -> {
                val p = Path().apply {
                    moveTo(pad + iw * 0.25f, pad + ih * 0.1f)
                    lineTo(pad + iw * 0.75f, pad + ih * 0.1f)
                    lineTo(w - pad, h / 2f)
                    lineTo(pad + iw * 0.75f, h - pad - ih * 0.1f)
                    lineTo(pad + iw * 0.25f, h - pad - ih * 0.1f)
                    lineTo(pad, h / 2f)
                    close()
                }
                drawPath(p, fillColor)
                drawPath(p, strokeColor, style = stroke)
            }
            OverlayKind.BANNER -> {
                val p = Path().apply {
                    moveTo(pad, pad + ih * 0.22f)
                    lineTo(w - pad, pad + ih * 0.22f)
                    lineTo(w - pad - iw * 0.16f, h / 2f)
                    lineTo(w - pad, h - pad - ih * 0.22f)
                    lineTo(pad, h - pad - ih * 0.22f)
                    lineTo(pad + iw * 0.16f, h / 2f)
                    close()
                }
                drawPath(p, fillColor)
                drawPath(p, strokeColor, style = stroke)
            }
            OverlayKind.BRACKET -> {
                val p = Path().apply {
                    moveTo(w * 0.62f, pad)
                    cubicTo(w * 0.35f, pad, w * 0.52f, h * 0.42f, w * 0.32f, h * 0.5f)
                    cubicTo(w * 0.52f, h * 0.58f, w * 0.35f, h - pad, w * 0.62f, h - pad)
                }
                drawPath(p, strokeColor, style = stroke)
            }
            OverlayKind.ARROW -> {
                val cy = h / 2f
                drawLine(strokeColor, Offset(pad, cy), Offset(w - pad, cy), strokeWidth = sw, cap = StrokeCap.Round)
                val head = Path().apply {
                    moveTo(w - pad - 6.dp.toPx(), cy - 5.dp.toPx())
                    lineTo(w - pad, cy)
                    lineTo(w - pad - 6.dp.toPx(), cy + 5.dp.toPx())
                }
                drawPath(head, strokeColor, style = stroke)
            }
            OverlayKind.LINE -> {
                drawLine(strokeColor, Offset(pad, h - pad - 2f), Offset(w - pad, pad + 2f), strokeWidth = sw, cap = StrokeCap.Round)
            }
            OverlayKind.CALLOUT -> {
                val p = Path().apply {
                    moveTo(pad, pad + ih * 0.1f)
                    lineTo(w - pad, pad + ih * 0.1f)
                    lineTo(w - pad, h * 0.68f)
                    lineTo(w * 0.45f, h * 0.68f)
                    lineTo(w * 0.25f, h - pad)
                    lineTo(w * 0.28f, h * 0.68f)
                    lineTo(pad, h * 0.68f)
                    close()
                }
                drawPath(p, fillColor)
                drawPath(p, strokeColor, style = stroke)
            }
            else -> {
                drawRect(fillColor, Offset(pad, pad), androidx.compose.ui.geometry.Size(iw, ih))
                drawRect(strokeColor, Offset(pad, pad), androidx.compose.ui.geometry.Size(iw, ih), style = stroke)
            }
        }
    }
}

@Composable
fun SignaturesDialog(
    saved: List<SignatureEntity>,
    onInsertSaved: (SignatureEntity, asOverlay: Boolean) -> Unit,
    onDeleteSaved: (String) -> Unit,
    onCreateAndInsert: (label: String, bitmap: Bitmap, asOverlay: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var label by remember { mutableStateOf("") }
    var canvasSize by remember { mutableStateOf(IntSize(800, 300)) }

    fun renderSig(): Bitmap {
        val w = canvasSize.width.coerceAtLeast(300)
        val h = canvasSize.height.coerceAtLeast(140)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(bmp)
        val p = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1A2540.toInt()
            strokeWidth = 6f
            style = AndroidPaint.Style.STROKE
            strokeCap = AndroidPaint.Cap.ROUND
            strokeJoin = AndroidPaint.Join.ROUND
        }
        strokes.forEach { pts ->
            if (pts.size >= 2) {
                val path = android.graphics.Path().apply { moveTo(pts.first().x, pts.first().y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
                c.drawPath(path, p)
            }
        }
        return bmp
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Signatures", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { strokes.clear() }) { Text("Clear") }
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close") }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFFAFBFD))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { current = listOf(it) },
                                onDrag = { ch, _ -> ch.consume(); current = current + ch.position },
                                onDragEnd = { if (current.size >= 2) strokes.add(current); current = emptyList() },
                            )
                        },
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        (strokes + listOf(current)).forEach { pts ->
                            if (pts.size >= 2) {
                                val path = Path().apply { moveTo(pts.first().x, pts.first().y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
                                drawPath(path, Color(0xFF1A2540), style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            }
                        }
                    }
                }
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    OutlinedButton(enabled = strokes.isNotEmpty(), onClick = { onCreateAndInsert(label.ifBlank { "Signature" }, renderSig(), false); onDismiss() }) { Text("Inline") }
                    Button(enabled = strokes.isNotEmpty(), onClick = { onCreateAndInsert(label.ifBlank { "Signature" }, renderSig(), true); onDismiss() }) { Text("Overlay") }
                }
                if (saved.isNotEmpty()) {
                    LazyColumn(modifier = Modifier.height(110.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(saved, key = { it.id }) { sig ->
                            Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(sig.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { onInsertSaved(sig, true); onDismiss() }) { Text("Overlay") }
                                    TextButton(onClick = { onInsertSaved(sig, false); onDismiss() }) { Text("Inline") }
                                    IconButton(onClick = { onDeleteSaved(sig.id) }) { Icon(Icons.Outlined.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
