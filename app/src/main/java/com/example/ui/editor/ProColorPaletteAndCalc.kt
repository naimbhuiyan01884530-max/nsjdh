package com.example.ui.editor

import android.graphics.Color as AndroidColor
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val PaletteGridRows: List<List<Int>> = listOf(
    listOf(0xFF000000, 0xFF1F242D, 0xFF4B5563, 0xFF6B7280, 0xFF9CA3AF, 0xFFD1D5DB, 0xFFE5E7EB, 0xFFFFFFFF).map { it.toInt() },
    listOf(0xFF7F1D1D, 0xFF991B1B, 0xFFDC2626, 0xFFEF4444, 0xFFF87171, 0xFFFCA5A5, 0xFFFEE2E2, 0xFF9E3B3B).map { it.toInt() },
    listOf(0xFF7C2D12, 0xFF9A3412, 0xFFEA580C, 0xFFF97316, 0xFFFB923C, 0xFFFDBA74, 0xFFFFEDD5, 0xFFE67E22).map { it.toInt() },
    listOf(0xFF713F12, 0xFF854D0E, 0xFFCA8A04, 0xFFEAB308, 0xFFFACC15, 0xFFFDE047, 0xFFFEF9C3, 0xFFF2C94C).map { it.toInt() },
    listOf(0xFF14532D, 0xFF166534, 0xFF16A34A, 0xFF22C55E, 0xFF4ADE80, 0xFF86EFAC, 0xFFDCFCE7, 0xFF2E6B47).map { it.toInt() },
    listOf(0xFF134E4A, 0xFF115E59, 0xFF0D9488, 0xFF14B8A6, 0xFF2DD4BF, 0xFF5EEAD4, 0xFFCCFBF1, 0xFF0F766E).map { it.toInt() },
    listOf(0xFF1E3A8A, 0xFF2B579A, 0xFF2563EB, 0xFF3B82F6, 0xFF60A5FA, 0xFF93C5FD, 0xFFDBEAFE, 0xFF0EA5E9).map { it.toInt() },
    listOf(0xFF312E81, 0xFF4338CA, 0xFF4F46E5, 0xFF6366F1, 0xFF818CF8, 0xFFA5B4FC, 0xFFE0E7FF, 0xFF7B4DA0).map { it.toInt() },
    listOf(0xFF701A75, 0xFF86198F, 0xFFC026D3, 0xFFD946EF, 0xFFE879F9, 0xFFF0ABFC, 0xFFFAE8FF, 0xFFEC4899).map { it.toInt() },
)

/**
 * Full Color Palette + HSV sliders + Hex code (#RRGGBB) picker + independent 0%-100% opacity slider.
 * Supports completely solid 100% fills as well as transparent (0%) or translucent tints.
 */
@Composable
fun FullColorPaletteDialog(
    title: String,
    initialArgb: Int,
    showOpacitySlider: Boolean = true,
    allowTransparent: Boolean = true,
    onDismiss: () -> Unit,
    onApply: (Int) -> Unit,
) {
    val initHsv = remember(initialArgb) {
        FloatArray(3).also {
            val rgb = if ((initialArgb ushr 24) == 0) 0xFF2B579A.toInt() else initialArgb
            AndroidColor.colorToHSV(rgb, it)
        }
    }
    var hue by remember { mutableFloatStateOf(initHsv[0]) }
    var sat by remember { mutableFloatStateOf(initHsv[1]) }
    var value by remember { mutableFloatStateOf(initHsv[2]) }
    var alpha by remember {
        mutableFloatStateOf(
            if (!showOpacitySlider) 1f
            else ((initialArgb ushr 24) / 255f).let { if (it == 0f && !allowTransparent) 1f else it },
        )
    }
    var hexInput by remember {
        mutableStateOf(
            String.format(
                "#%06X",
                (if ((initialArgb ushr 24) == 0) 0x2B579A else (initialArgb and 0xFFFFFF)),
            ),
        )
    }
    var hexError by remember { mutableStateOf(false) }

    val currentRgb = remember(hue, sat, value) {
        AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
    }
    val currentArgb = remember(currentRgb, alpha) {
        AndroidColor.argb(
            (alpha.coerceIn(0f, 1f) * 255f).roundToInt(),
            AndroidColor.red(currentRgb),
            AndroidColor.green(currentRgb),
            AndroidColor.blue(currentRgb),
        )
    }

    fun selectPreset(argb: Int) {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(argb, hsv)
        hue = hsv[0]; sat = hsv[1]; value = hsv[2]
        if (alpha < 0.05f) alpha = 1f // Picking a color from palette defaults to crisp 100% solid!
        hexInput = String.format("#%06X", argb and 0xFFFFFF)
        hexError = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Palette, null, tint = MaterialTheme.colorScheme.primary)
                Text(title, fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Live preview strip + Hex input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 62.dp, height = 46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Color(currentArgb)),
                        )
                    }
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { raw ->
                            val clean = raw.uppercase().take(7)
                            hexInput = clean
                            val stripped = clean.removePrefix("#")
                            if (stripped.length == 6 && stripped.all { it in '0'..'9' || it in 'A'..'F' }) {
                                val parsed = AndroidColor.parseColor("#$stripped")
                                val hsv = FloatArray(3)
                                AndroidColor.colorToHSV(parsed, hsv)
                                hue = hsv[0]; sat = hsv[1]; value = hsv[2]
                                if (alpha < 0.05f) alpha = 1f
                                hexError = false
                            } else {
                                hexError = stripped.length >= 6
                            }
                        },
                        label = { Text("Hex (#RRGGBB)") },
                        singleLine = true,
                        isError = hexError,
                        modifier = Modifier.weight(1f),
                    )
                }

                // Curated multi-shade palette grid
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PaletteGridRows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            row.forEach { c ->
                                val isSel = (currentRgb and 0xFFFFFF) == (c and 0xFFFFFF)
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(c))
                                        .border(
                                            width = if (isSel) 2.5.dp else 0.7.dp,
                                            color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(6.dp),
                                        )
                                        .clickable { selectPreset(c) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isSel) {
                                        val lum = (0.299 * AndroidColor.red(c) + 0.587 * AndroidColor.green(c) + 0.114 * AndroidColor.blue(c))
                                        Icon(
                                            Icons.Outlined.Check,
                                            contentDescription = "Selected",
                                            tint = if (lum > 140) Color.Black else Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant)

                // Hue Rainbow Bar + Slider
                Text("Hue (${hue.roundToInt()}°)", style = MaterialTheme.typography.labelSmall)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red),
                            ),
                        ),
                )
                Slider(
                    value = hue,
                    onValueChange = {
                        hue = it
                        val rgb = AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
                        hexInput = String.format("#%06X", rgb and 0xFFFFFF)
                        hexError = false
                    },
                    valueRange = 0f..360f,
                )

                // Saturation & Brightness sliders
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Sat ${(sat * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = sat,
                            onValueChange = {
                                sat = it
                                val rgb = AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
                                hexInput = String.format("#%06X", rgb and 0xFFFFFF)
                            },
                            valueRange = 0f..1f,
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Light ${(value * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = value,
                            onValueChange = {
                                value = it
                                val rgb = AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
                                hexInput = String.format("#%06X", rgb and 0xFFFFFF)
                            },
                            valueRange = 0f..1f,
                        )
                    }
                }

                // Independent 0%-100% Opacity slider (full solid fill!)
                if (showOpacitySlider) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Fill Opacity: ${(alpha * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(0f to "0%", 0.5f to "50%", 1f to "100%").forEach { (v, lbl) ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (abs(alpha - v) < 0.03f) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { alpha = v },
                                ) {
                                    Text(lbl, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
                                }
                            }
                        }
                    }
                    Slider(
                        value = alpha,
                        onValueChange = { alpha = it },
                        valueRange = 0f..1f,
                    )
                }

                if (allowTransparent) {
                    OutlinedButton(
                        onClick = { onApply(0x00000000); onDismiss() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("No Fill (Transparent)")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onApply(currentArgb); onDismiss() }) { Text("Apply Color") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/**
 * Offline popup calculator for quick arithmetic, powers, roots & percentages while writing.
 * One-tap "Insert" drops the formatted answer directly into the active paragraph!
 */
@Composable
fun OfflineCalculatorDialog(
    onInsertResult: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var expr by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf("0") }
    val history = remember { mutableStateListOf<Pair<String, String>>() }
    val fmt = remember { DecimalFormat("0.######") }

    fun recompute(next: String) {
        expr = next
        if (next.isBlank()) { preview = "0"; return }
        val res = evaluateOfflineMathExpression(next)
        preview = if (res != null && res.isFinite()) fmt.format(res) else "…"
    }

    val rows = listOf(
        listOf("C", "(", ")", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "-"),
        listOf("1", "2", "3", "+"),
        listOf("0", ".", "^", "√("),
        listOf("π", "%", "⌫", "="),
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Calculate, null, tint = MaterialTheme.colorScheme.primary)
                Text("Quick Calculator", fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(
                            text = expr.ifBlank { "0" },
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                        )
                        Text(
                            text = "= $preview",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                }
                if (history.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        history.takeLast(5).reversed().forEach { (hExpr, hRes) ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { recompute(hRes) },
                            ) {
                                Text("$hExpr = $hRes", fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                    }
                }
                rows.forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { key ->
                            val isAccent = key in listOf("=", "÷", "×", "-", "+", "^")
                            val isClear = key == "C"
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    key == "=" -> MaterialTheme.colorScheme.primary
                                    isClear -> MaterialTheme.colorScheme.errorContainer
                                    isAccent -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        when (key) {
                                            "C" -> recompute("")
                                            "⌫" -> if (expr.isNotEmpty()) recompute(expr.dropLast(1))
                                            "=" -> {
                                                val v = evaluateOfflineMathExpression(expr)
                                                if (v != null && v.isFinite()) {
                                                    val formatted = fmt.format(v)
                                                    history.add(expr to formatted)
                                                    recompute(formatted)
                                                }
                                            }
                                            else -> recompute(expr + key)
                                        }
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = key,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = when {
                                            key == "=" -> MaterialTheme.colorScheme.onPrimary
                                            isClear -> MaterialTheme.colorScheme.onErrorContainer
                                            isAccent -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val out = if (preview != "…") preview else expr
                    if (out.isNotBlank()) onInsertResult(out)
                    onDismiss()
                },
            ) { Text("Insert Result") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

/**
 * Per-document persistent Scratchpad Notes drawer saved locally inside the document.
 */
@Composable
fun QuickScratchpadDialog(
    notes: String,
    onSave: (String) -> Unit,
    onInsertIntoDoc: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(notes) { mutableStateOf(notes) }
    AlertDialog(
        onDismissRequest = { onSave(draft); onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.EditNote, null, tint = MaterialTheme.colorScheme.primary)
                Text("Scratchpad Notes", fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Saved privately with this document (${draft.length} chars). Won't print in PDF.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Jot ideas, formulas, TODOs, or citations…") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 280.dp),
                    maxLines = 12,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { draft = "" }) { Text("Clear") }
                    TextButton(
                        enabled = draft.isNotBlank(),
                        onClick = { onInsertIntoDoc(draft); onSave(draft); onDismiss() },
                    ) { Text("Insert into Doc") }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(draft); onDismiss() }) { Text("Save Notes") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

data class BackupSnapshotInfo(
    val id: String,
    val label: String,
    val timestamp: Long,
    val sizeBytes: Long,
)

/**
 * Offline Auto-Backup & one-tap Restore Point manager stored locally in app internal storage.
 */
@Composable
fun BackupRestoreDialog(
    backups: List<BackupSnapshotInfo>,
    onCreateBackup: (String) -> Unit,
    onRestoreBackup: (String) -> Unit,
    onDeleteBackup: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var noteLabel by remember { mutableStateOf("") }
    val sdf = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Backup, null, tint = MaterialTheme.colorScheme.primary)
                Text("Offline Backups", fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = noteLabel,
                        onValueChange = { noteLabel = it },
                        label = { Text("Snapshot label") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            onCreateBackup(noteLabel.ifBlank { "Manual backup" })
                            noteLabel = ""
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Outlined.Save, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save")
                    }
                }
                HorizontalDivider(thickness = 0.6.dp)
                if (backups.isEmpty()) {
                    Text(
                        "No restore points yet. Save one before major edits.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    backups.forEach { b ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(b.label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                                    Text(
                                        "${sdf.format(Date(b.timestamp))} • ${(b.sizeBytes / 1024f).coerceAtLeast(0.1f).let { String.format(Locale.getDefault(), "%.1f KB", it) }}",
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onRestoreBackup(b.id) }) {
                                    Icon(Icons.Outlined.Restore, "Restore", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onDeleteBackup(b.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}
