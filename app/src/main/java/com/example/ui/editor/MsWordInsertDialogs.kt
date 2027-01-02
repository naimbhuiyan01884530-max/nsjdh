package com.example.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.ChartType
import com.example.data.model.DiagramType
import com.example.data.model.DocBlock
import com.example.data.model.PageNumberAlign
import com.example.data.model.PageNumberFormat
import com.example.data.model.PageSetup
import com.example.data.model.ParagraphKind
import com.example.data.model.TableStylePreset
import com.example.data.model.WordArtStyle
import com.example.data.model.formatPageNumberLabel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BuiltInEquationPreset(
    val title: String,
    val formula: String,
    val preview: String,
)

val MsWordBuiltInEquations = listOf(
    BuiltInEquationPreset("Area of Circle", "A = \\pi r^2", "A = πr²"),
    BuiltInEquationPreset("Binomial Theorem", "(x + a)^n = \\sum_{k=0}^n \\binom{n}{k} x^k a^{n-k}", "(x+a)ⁿ = Σ C(n,k) xᵏ aⁿ⁻ᵏ"),
    BuiltInEquationPreset("Expansion of a Sum", "(1 + x)^n = 1 + \\frac{nx}{1!} + \\frac{n(n-1)x^2}{2!} + \\cdots", "(1+x)ⁿ = 1 + nx/1! + …"),
    BuiltInEquationPreset("Fourier Series", "f(x) = a_0 + \\sum_{n=1}^{\\infty} (a_n \\cos\\frac{n\\pi x}{L} + b_n \\sin\\frac{n\\pi x}{L})", "f(x) = a₀ + Σ (aₙ cos + bₙ sin)"),
    BuiltInEquationPreset("Pythagorean Theorem", "a^2 + b^2 = c^2", "a² + b² = c²"),
    BuiltInEquationPreset("Quadratic Formula", "x = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}", "x = (−b ± √(b²−4ac)) / 2a"),
)

/**
 * MS Word-style Page Number Format dialog (matches desktop screenshot).
 */
@Composable
fun PageNumberFormatDialog(
    pageSetup: PageSetup,
    onDismiss: () -> Unit,
    onApply: (format: PageNumberFormat, startAt: Int, align: PageNumberAlign, inHeader: Boolean, enabled: Boolean) -> Unit,
) {
    var enabled by remember { mutableStateOf(pageSetup.showPageNumbers) }
    var format by remember { mutableStateOf(pageSetup.pageNumberFormat) }
    var startAt by remember { mutableIntStateOf(pageSetup.pageNumberStartAt.coerceAtLeast(1)) }
    var align by remember { mutableStateOf(pageSetup.pageNumberAlign) }
    var inHeader by remember { mutableStateOf(pageSetup.pageNumberInHeader) }
    var showFmtMenu by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Page Number Format", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Show page numbers", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }

                // Number format dropdown
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Number format:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Box {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                .clickable { showFmtMenu = true },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(format.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Icon(Icons.Outlined.ArrowDropDown, null)
                            }
                        }
                        DropdownMenu(expanded = showFmtMenu, onDismissRequest = { showFmtMenu = false }) {
                            PageNumberFormat.entries.forEach { fmt ->
                                DropdownMenuItem(
                                    text = { Text((if (fmt == format) "✓ " else "   ") + fmt.label) },
                                    onClick = { format = fmt; showFmtMenu = false },
                                )
                            }
                        }
                    }
                }

                // Position: Top vs Bottom
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Position:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = inHeader, onClick = { inHeader = true; enabled = true }, label = { Text("Top of Page", fontSize = 12.sp) })
                        FilterChip(selected = !inHeader, onClick = { inHeader = false; enabled = true }, label = { Text("Bottom of Page", fontSize = 12.sp) })
                    }
                }

                // Alignment
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Alignment:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PageNumberAlign.entries.forEach { al ->
                            FilterChip(selected = align == al, onClick = { align = al; enabled = true }, label = { Text(al.label, fontSize = 12.sp) })
                        }
                    }
                }

                // Start at stepper
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Start at:", style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(onClick = { if (startAt > 1) startAt-- }) { Icon(Icons.Outlined.Remove, "Decrease") }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.width(48.dp).border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp)),
                        ) {
                            Text(
                                "$startAt",
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(vertical = 6.dp),
                            )
                        }
                        IconButton(onClick = { if (startAt < 999) startAt++ }) { Icon(Icons.Outlined.Add, "Increase") }
                    }
                }

                // Live preview
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val sample = formatPageNumberLabel(1, 5, format, startAt)
                    val sample2 = formatPageNumberLabel(2, 5, format, startAt)
                    Text(
                        "Preview: $sample, $sample2  •  ${if (inHeader) "Top" else "Bottom"} ${align.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(10.dp),
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { onApply(format, startAt, align, inHeader, enabled); onDismiss() }) { Text("OK") }
                }
            }
        }
    }
}

/**
 * MS Word-style custom Insert Table dialog (rows/cols steppers, AutoFit options, styles & CSV import).
 */
@Composable
fun InsertTableCustomDialog(
    onDismiss: () -> Unit,
    onInsert: (rows: Int, cols: Int, preset: TableStylePreset) -> Unit,
    onImportCsv: () -> Unit,
) {
    var cols by remember { mutableIntStateOf(4) }
    var rows by remember { mutableIntStateOf(3) }
    var autoFitMode by remember { mutableIntStateOf(0) } // 0=Fixed, 1=Contents, 2=Window
    var preset by remember { mutableStateOf(TableStylePreset.BLUE_HEADER) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Insert Table", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Table size", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Number of columns:", style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (cols > 1) cols-- }) { Icon(Icons.Outlined.Remove, "Less columns") }
                        Text("$cols", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(26.dp), textAlign = TextAlign.Center)
                        IconButton(onClick = { if (cols < 10) cols++ }) { Icon(Icons.Outlined.Add, "More columns") }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Number of rows:", style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (rows > 1) rows-- }) { Icon(Icons.Outlined.Remove, "Less rows") }
                        Text("$rows", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(26.dp), textAlign = TextAlign.Center)
                        IconButton(onClick = { if (rows < 20) rows++ }) { Icon(Icons.Outlined.Add, "More rows") }
                    }
                }
                HorizontalDivider()
                Text("AutoFit behavior", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                listOf("Fixed column width: Auto", "AutoFit to contents", "AutoFit to window").forEachIndexed { idx, lbl ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { autoFitMode = idx }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = autoFitMode == idx, onClick = { autoFitMode = idx })
                        Text(lbl, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text("Table Style", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TableStylePreset.entries.forEach { p ->
                        TableStylePreviewSwatch(preset = p, selected = preset == p, onClick = { preset = p })
                    }
                }
                OutlinedButton(onClick = { onDismiss(); onImportCsv() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Import CSV Data")
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { onInsert(rows, cols, preset); onDismiss() }) { Text("OK") }
                }
            }
        }
    }
}

/**
 * MS Word-style SmartArt Graphic picker with category list, vector previews, and node input.
 */
@Composable
fun SmartArtGalleryDialog(
    onDismiss: () -> Unit,
    onInsert: (DiagramType, String, List<String>) -> Unit,
) {
    var selectedType by remember { mutableStateOf(DiagramType.PROCESS) }
    var title by remember { mutableStateOf("Process Flow") }
    var nodesText by remember { mutableStateOf("Plan, Design, Build, Launch") }

    val descriptions = mapOf(
        DiagramType.PROCESS to "Show sequential steps or stages in a linear progression.",
        DiagramType.CYCLE to "Show a continuous sequence of stages, tasks, or events.",
        DiagramType.HIERARCHY to "Show reporting relationships or a top-down structure.",
        DiagramType.TIMELINE to "Show milestones and key events over time.",
        DiagramType.SWOT to "Compare Strengths, Weaknesses, Opportunities, and Threats.",
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Choose a SmartArt Graphic", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close") }
                }

                // Category chips
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DiagramType.entries.forEach { dt ->
                        FilterChip(
                            selected = selectedType == dt,
                            onClick = {
                                selectedType = dt
                                title = when (dt) {
                                    DiagramType.PROCESS -> "Process Flow"
                                    DiagramType.CYCLE -> "Life Cycle"
                                    DiagramType.HIERARCHY -> "Organization"
                                    DiagramType.TIMELINE -> "Project Timeline"
                                    DiagramType.SWOT -> "SWOT Analysis"
                                }
                                if (dt == DiagramType.SWOT) nodesText = "Strengths, Weaknesses, Opportunities, Threats"
                            },
                            label = { Text(dt.label, fontSize = 11.5.sp) },
                        )
                    }
                }

                // Live miniature vector preview card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth().height(92.dp).border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
                ) {
                    val primary = MaterialTheme.colorScheme.primary
                    Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                        val w = size.width
                        val h = size.height
                        when (selectedType) {
                            DiagramType.PROCESS -> {
                                val bw = (w - 30f) / 4f
                                for (i in 0..3) {
                                    val x = i * (bw + 10f)
                                    drawRoundRect(primary.copy(alpha = 0.25f + i * 0.2f), Offset(x, h * 0.25f), Size(bw, h * 0.5f), CornerRadius(8f, 8f))
                                    if (i < 3) drawLine(primary, Offset(x + bw + 2f, h / 2f), Offset(x + bw + 8f, h / 2f), strokeWidth = 3f)
                                }
                            }
                            DiagramType.CYCLE -> {
                                val cx = w / 2f; val cy = h / 2f; val r = minOf(w, h) * 0.34f
                                drawCircle(primary.copy(alpha = 0.35f), r, Offset(cx, cy), style = Stroke(3f))
                                listOf(0f, 120f, 240f).forEach { deg ->
                                    val rad = Math.toRadians(deg.toDouble() - 90.0)
                                    drawCircle(primary, 10f, Offset((cx + r * kotlin.math.cos(rad)).toFloat(), (cy + r * kotlin.math.sin(rad)).toFloat()))
                                }
                            }
                            DiagramType.HIERARCHY -> {
                                drawRoundRect(primary, Offset(w * 0.38f, 4f), Size(w * 0.24f, h * 0.28f), CornerRadius(6f, 6f))
                                drawLine(primary, Offset(w / 2f, h * 0.32f), Offset(w / 2f, h * 0.5f), 2.5f)
                                drawLine(primary, Offset(w * 0.18f, h * 0.5f), Offset(w * 0.82f, h * 0.5f), 2.5f)
                                listOf(0.06f, 0.38f, 0.7f).forEach { fx ->
                                    drawLine(primary, Offset(w * (fx + 0.12f), h * 0.5f), Offset(w * (fx + 0.12f), h * 0.65f), 2.5f)
                                    drawRoundRect(primary.copy(alpha = 0.65f), Offset(w * fx, h * 0.65f), Size(w * 0.24f, h * 0.28f), CornerRadius(6f, 6f))
                                }
                            }
                            DiagramType.TIMELINE -> {
                                drawLine(primary, Offset(12f, h / 2f), Offset(w - 12f, h / 2f), 4f)
                                listOf(0.14f, 0.38f, 0.62f, 0.86f).forEach { fx ->
                                    drawCircle(primary, 7f, Offset(w * fx, h / 2f))
                                    drawRoundRect(primary.copy(alpha = 0.3f), Offset(w * fx - 18f, if (fx == 0.14f || fx == 0.62f) 6f else h - 22f), Size(36f, 16f), CornerRadius(4f, 4f))
                                }
                            }
                            DiagramType.SWOT -> {
                                val hw = (w - 10f) / 2f; val hh = (h - 10f) / 2f
                                val cols = listOf(Color(0xFF2E7D32), Color(0xFFC62828), Color(0xFF1565C0), Color(0xFFEF6C00))
                                for (i in 0..3) {
                                    drawRoundRect(cols[i].copy(alpha = 0.65f), Offset((i % 2) * (hw + 10f), (i / 2) * (hh + 10f)), Size(hw, hh), CornerRadius(6f, 6f))
                                }
                            }
                        }
                    }
                }
                Text(descriptions[selectedType].orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = nodesText, onValueChange = { nodesText = it }, label = { Text("Nodes (comma separated)") }, modifier = Modifier.fillMaxWidth())

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        val nodes = nodesText.split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(6).ifEmpty { listOf("Step 1", "Step 2", "Step 3") }
                        onInsert(selectedType, title.trim().ifBlank { selectedType.label }, nodes)
                        onDismiss()
                    }) { Text("OK") }
                }
            }
        }
    }
}

/**
 * MS Word-style Insert Chart dialog with chart-type sidebar chips, live mini chart preview, and inline data editor.
 */
@Composable
fun InsertChartGalleryDialog(
    onDismiss: () -> Unit,
    onInsert: (ChartType, String, List<String>, List<Float>, Boolean) -> Unit,
) {
    var type by remember { mutableStateOf(ChartType.BAR) }
    var title by remember { mutableStateOf("Chart Title") }
    var labelsText by remember { mutableStateOf("Category 1, Category 2, Category 3, Category 4") }
    var valuesText by remember { mutableStateOf("4.3, 2.5, 3.5, 4.5") }
    var showLegend by remember { mutableStateOf(true) }

    val parsedValues = remember(valuesText) {
        valuesText.split(',').mapNotNull { it.trim().toFloatOrNull() }.filter { it >= 0f }.ifEmpty { listOf(4f, 2.5f, 3.5f, 4.5f) }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Insert Chart", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close") }
                }
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChartType.entries.forEach { ct ->
                        FilterChip(selected = type == ct, onClick = { type = ct }, label = { Text(ct.label, fontSize = 11.5.sp) })
                    }
                }
                // Live preview chart
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth().height(98.dp).border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
                ) {
                    val palette = listOf(Color(0xFF2B579A), Color(0xFFED7D31), Color(0xFF70AD47), Color(0xFFFFC000), Color(0xFF5B9BD5))
                    Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                        val w = size.width; val h = size.height
                        val maxV = (parsedValues.maxOrNull() ?: 1f).coerceAtLeast(0.01f)
                        when (type) {
                            ChartType.BAR, ChartType.STACKED_BAR -> {
                                val bw = (w / parsedValues.size.coerceAtLeast(1)) * 0.58f
                                val gap = (w - bw * parsedValues.size) / (parsedValues.size + 1)
                                parsedValues.forEachIndexed { i, v ->
                                    val bh = (v / maxV) * (h - 6f)
                                    drawRoundRect(palette[i % palette.size], Offset(gap + i * (bw + gap), h - bh), Size(bw, bh), CornerRadius(4f, 4f))
                                }
                            }
                            ChartType.HORIZONTAL_BAR -> {
                                val bh = (h / parsedValues.size.coerceAtLeast(1)) * 0.58f
                                val gap = (h - bh * parsedValues.size) / (parsedValues.size + 1)
                                parsedValues.forEachIndexed { i, v ->
                                    val bw = (v / maxV) * (w - 8f)
                                    drawRoundRect(palette[i % palette.size], Offset(0f, gap + i * (bh + gap)), Size(bw, bh), CornerRadius(4f, 4f))
                                }
                            }
                            ChartType.LINE, ChartType.AREA -> {
                                val pts = parsedValues.mapIndexed { i, v ->
                                    Offset(
                                        if (parsedValues.size <= 1) w / 2f else i * w / (parsedValues.size - 1),
                                        h - (v / maxV) * (h - 10f) - 4f,
                                    )
                                }
                                if (type == ChartType.AREA && pts.size >= 2) {
                                    val fill = Path().apply {
                                        moveTo(pts.first().x, h)
                                        pts.forEach { lineTo(it.x, it.y) }
                                        lineTo(pts.last().x, h)
                                        close()
                                    }
                                    drawPath(fill, palette[0].copy(alpha = 0.25f))
                                }
                                for (i in 0 until pts.lastIndex) {
                                    drawLine(palette[0], pts[i], pts[i + 1], strokeWidth = 3.5f, cap = StrokeCap.Round)
                                }
                                pts.forEach { drawCircle(palette[1], 4.5f, it) }
                            }
                            ChartType.PIE, ChartType.DONUT -> {
                                val sum = parsedValues.sum().coerceAtLeast(0.01f)
                                val d = minOf(w, h)
                                val topLeft = Offset((w - d) / 2f, (h - d) / 2f)
                                var start = -90f
                                parsedValues.forEachIndexed { i, v ->
                                    val sweep = (v / sum) * 360f
                                    drawArc(palette[i % palette.size], start, sweep, useCenter = true, topLeft = topLeft, size = Size(d, d))
                                    start += sweep
                                }
                                if (type == ChartType.DONUT) {
                                    drawCircle(Color.White, d * 0.24f, Offset(w / 2f, h / 2f))
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Chart Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = labelsText, onValueChange = { labelsText = it }, label = { Text("Categories (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = valuesText, onValueChange = { valuesText = it }, label = { Text("Values (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Legend", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = showLegend, onCheckedChange = { showLegend = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        val labels = labelsText.split(',').map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("A", "B", "C") }
                        onInsert(type, title.trim().ifBlank { "Chart" }, labels, parsedValues, showLegend)
                        onDismiss()
                    }) { Text("OK") }
                }
            }
        }
    }
}

/**
 * MS Word-style WordArt picker (supports both Inline block & Floating overlay).
 */
@Composable
fun WordArtPickerDialog(
    onDismiss: () -> Unit,
    onInsertInline: (text: String, style: WordArtStyle) -> Unit,
    onInsertFloating: (text: String, style: WordArtStyle) -> Unit,
) {
    var text by remember { mutableStateOf("Your Text Here") }
    var style by remember { mutableStateOf(WordArtStyle.GRADIENT_BLUE) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("WordArt", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                WordArtStyle.entries.chunked(3).forEach { chunk ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        chunk.forEach { st ->
                            val sel = style == st
                            val brush = when (st) {
                                WordArtStyle.GRADIENT_BLUE -> Brush.linearGradient(listOf(Color(0xFF1E3A8A), Color(0xFF0EA5E9)))
                                WordArtStyle.SUNSET -> Brush.linearGradient(listOf(Color(0xFFDC2626), Color(0xFFF97316)))
                                WordArtStyle.EMERALD -> Brush.linearGradient(listOf(Color(0xFF065F46), Color(0xFF10B981)))
                                WordArtStyle.SHADOW_DARK -> Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF475569)))
                                WordArtStyle.RIBBON -> Brush.linearGradient(listOf(Color(0xFF6B21A8), Color(0xFFEC4899)))
                                WordArtStyle.OUTLINE -> Brush.linearGradient(listOf(Color(0xFF2B579A), Color(0xFF2B579A)))
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .border(if (sel) 1.5.dp else 0.7.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                    .clickable { style = st },
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    Text("A", style = TextStyle(brush = brush, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, shadow = Shadow(Color.Gray.copy(0.4f), Offset(1.5f, 1.5f), 2f)))
                                    Text(st.label, fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    OutlinedButton(onClick = { onInsertFloating(text.trim(), style); onDismiss() }) { Text("Floating") }
                    Button(onClick = { onInsertInline(text.trim(), style); onDismiss() }) { Text("Insert") }
                }
            }
        }
    }
}

/**
 * MS Word-style Cross-reference picker referencing headings, tables, figures, equations, and bookmarks.
 */
@Composable
fun CrossRefDialog(
    blocks: List<DocBlock>,
    onDismiss: () -> Unit,
    onInsert: (targetBlockId: String, label: String, prefix: String) -> Unit,
) {
    val targets = remember(blocks) {
        blocks.mapNotNull { b ->
            when (b) {
                is DocBlock.Paragraph -> if (b.kind in setOf(ParagraphKind.TITLE, ParagraphKind.HEADING_1, ParagraphKind.HEADING_2, ParagraphKind.HEADING_3) && b.text.isNotBlank()) b.id to "Heading: ${b.text.take(36)}" else null
                is DocBlock.Table -> b.id to "Table (${b.rows.size}×${b.rows.firstOrNull()?.size ?: 0})"
                is DocBlock.Chart -> b.id to "Chart: ${b.title.ifBlank { b.chartType.label }}"
                is DocBlock.Diagram -> b.id to "SmartArt: ${b.title.ifBlank { b.diagramType.label }}"
                is DocBlock.Equation -> b.id to "Eq.: ${b.label.ifBlank { b.formula.take(24) }}"
                is DocBlock.Image -> b.id to "Figure: ${b.caption.ifBlank { "Image" }}"
                else -> null
            }
        }
    }
    var prefix by remember { mutableStateOf("See") }
    var selectedTarget by remember { mutableStateOf(targets.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cross-reference") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Prefix:", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("See", "Ref:", "Figure", "Table", "Eq.").forEach { pf ->
                        FilterChip(selected = prefix == pf, onClick = { prefix = pf }, label = { Text(pf, fontSize = 11.5.sp) })
                    }
                }
                if (targets.isEmpty()) {
                    Text("Add a heading, table, figure, or equation first to link it here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        items(targets, key = { it.first }) { item ->
                            val sel = selectedTarget?.first == item.first
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                    .clickable { selectedTarget = item }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(item.second, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                if (sel) Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedTarget != null,
                onClick = {
                    val t = selectedTarget ?: return@Button
                    onInsert(t.first, t.second.substringAfter(": ").ifBlank { t.second }, prefix)
                    onDismiss()
                },
            ) { Text("Insert") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * MS Word-style Date & Time format picker.
 */
@Composable
fun DateTimePickerDialog(
    onDismiss: () -> Unit,
    onInsert: (String) -> Unit,
) {
    val now = remember { Date() }
    val formats = remember {
        listOf(
            "dd/MM/yyyy",
            "MMMM d, yyyy",
            "EEEE, MMMM d, yyyy",
            "yyyy-MM-dd",
            "MMM d, yyyy",
            "h:mm a",
            "HH:mm:ss",
            "MMMM d, yyyy h:mm a",
        ).map { pat -> SimpleDateFormat(pat, Locale.getDefault()).format(now) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Date and Time") },
        text = {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(formats) { formatted ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onInsert(formatted); onDismiss() }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Text(formatted, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
