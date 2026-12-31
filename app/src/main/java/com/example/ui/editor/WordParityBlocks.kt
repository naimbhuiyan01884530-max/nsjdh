package com.example.ui.editor

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DocBlock
import com.example.data.model.WordArtStyle
import com.example.ui.theme.resolveFontFamily

@Composable
fun SectionBreakBlockItem(
    block: DocBlock.SectionBreak,
    isActive: Boolean,
    mutedInkColor: Color,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onSelect).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(modifier = Modifier.weight(1f).height(2.dp)) {
            drawLine(mutedInkColor.copy(alpha = 0.7f), Offset(0f, 0f), Offset(size.width, 0f), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f))
            drawLine(mutedInkColor.copy(alpha = 0.4f), Offset(0f, 4f), Offset(size.width, 4f), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f))
        }
        Text(
            text = block.label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        Canvas(modifier = Modifier.weight(1f).height(2.dp)) {
            drawLine(mutedInkColor.copy(alpha = 0.7f), Offset(0f, 0f), Offset(size.width, 0f), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f))
            drawLine(mutedInkColor.copy(alpha = 0.4f), Offset(0f, 4f), Offset(size.width, 4f), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f))
        }
        if (isActive) {
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.DeleteOutline, "Delete section break", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun WordArtBlockItem(
    block: DocBlock.WordArt,
    isActive: Boolean,
    zoomScale: Float,
    onSelect: () -> Unit,
    onTextChange: (String) -> Unit,
    onDelete: () -> Unit,
    onTransform: (offsetXDp: Float, offsetYDp: Float, scale: Float) -> Unit = { _, _, _ -> },
) {
    val brush = when (block.style) {
        WordArtStyle.GRADIENT_BLUE -> Brush.horizontalGradient(listOf(Color(0xFF1E3A8A), Color(0xFF2563EB), Color(0xFF0EA5E9)))
        WordArtStyle.SUNSET -> Brush.horizontalGradient(listOf(Color(0xFFDC2626), Color(0xFFF97316), Color(0xFFFACC15)))
        WordArtStyle.EMERALD -> Brush.horizontalGradient(listOf(Color(0xFF065F46), Color(0xFF10B981)))
        WordArtStyle.SHADOW_DARK -> Brush.horizontalGradient(listOf(Color(0xFF0F172A), Color(0xFF334155)))
        WordArtStyle.RIBBON -> Brush.horizontalGradient(listOf(Color(0xFF6B21A8), Color(0xFFEC4899)))
        WordArtStyle.OUTLINE -> Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
    }
    val textColor = if (block.style == WordArtStyle.OUTLINE) Color(0xFF2B579A) else Color.White
    val safeScale = block.blockScale.coerceIn(0.45f, 2.2f)

    InlineMovableResizableWrapper(
        isActive = isActive,
        offsetXDp = block.offsetXDp,
        offsetYDp = block.offsetYDp,
        scaleValue = safeScale,
        scaleMin = 0.45f,
        scaleMax = 2.2f,
        onMoveChange = { ox, oy -> onTransform(ox, oy, safeScale) },
        onScaleChange = { sc -> onTransform(block.offsetXDp, block.offsetYDp, sc) },
        onResetTransform = { onTransform(0f, 0f, 1f) },
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(safeScale.coerceAtMost(1f))
                .align(Alignment.Center)
                .clip(RoundedCornerShape(10.dp))
                .background(brush)
                .let {
                    when {
                        block.style == WordArtStyle.OUTLINE -> it.border(2.dp, Color(0xFF2B579A), RoundedCornerShape(10.dp))
                        isActive -> it.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                        else -> it
                    }
                }
                .clickable(onClick = onSelect)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            BasicTextField(
                value = block.text,
                onValueChange = onTextChange,
                textStyle = TextStyle(
                    fontFamily = resolveFontFamily(block.fontFamily),
                    fontSize = (block.fontSizeSp * safeScale * zoomScale).coerceIn(11f, 58f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor,
                    textAlign = TextAlign.Center,
                ),
                cursorBrush = SolidColor(textColor),
                modifier = Modifier.fillMaxWidth().padding(end = if (isActive) 34.dp else 0.dp),
            )
            if (isActive) {
                IconButton(onClick = onDelete, modifier = Modifier.align(Alignment.CenterEnd)) {
                    Icon(Icons.Outlined.DeleteOutline, "Delete WordArt", tint = if (block.style == WordArtStyle.OUTLINE) MaterialTheme.colorScheme.error else Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun FormFieldBlockItem(
    block: DocBlock.FormField,
    isActive: Boolean,
    inkColor: Color,
    mutedInkColor: Color,
    onSelect: () -> Unit,
    onValueChange: (String) -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = inkColor.copy(alpha = 0.03f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .border(if (isActive) 1.4.dp else 0.7.dp, if (isActive) MaterialTheme.colorScheme.primary else mutedInkColor.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
            .clickable(onClick = onSelect),
    ) {
        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                when (block.fieldType) {
                    "CHECKBOX" -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(block.label, style = MaterialTheme.typography.labelLarge, color = inkColor)
                            block.options.forEach { opt ->
                                Text("☐ $opt", style = MaterialTheme.typography.bodySmall, color = inkColor)
                            }
                        }
                    }
                    "CHOICE" -> {
                        Text("${block.label}:   [  ${block.options.joinToString("  /  ")}  ]", style = MaterialTheme.typography.bodyMedium, color = inkColor)
                    }
                    "SIGNATURE_DATE" -> {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Spacer(Modifier.height(14.dp))
                                HorizontalDivider(thickness = 1.dp, color = inkColor.copy(alpha = 0.7f))
                                Text(block.label, fontSize = 10.sp, color = mutedInkColor)
                            }
                            Spacer(Modifier.width(20.dp))
                            Column(modifier = Modifier.width(100.dp)) {
                                Spacer(Modifier.height(14.dp))
                                HorizontalDivider(thickness = 1.dp, color = inkColor.copy(alpha = 0.7f))
                                Text("Date", fontSize = 10.sp, color = mutedInkColor)
                            }
                        }
                    }
                    else -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${block.label}:", style = MaterialTheme.typography.labelLarge, color = inkColor)
                            Column(modifier = Modifier.weight(1f)) {
                                BasicTextField(
                                    value = block.value,
                                    onValueChange = onValueChange,
                                    textStyle = TextStyle(fontSize = 13.sp, color = inkColor),
                                    cursorBrush = SolidColor(inkColor),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                HorizontalDivider(thickness = 0.9.dp, color = mutedInkColor.copy(alpha = 0.65f))
                            }
                        }
                    }
                }
            }
            if (isActive) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, "Delete field", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun McqGroupBlockItem(
    block: DocBlock.McqGroup,
    isActive: Boolean,
    inkColor: Color,
    mutedInkColor: Color,
    zoomScale: Float,
    onSelect: () -> Unit,
    onQuestionChange: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val labels = if (block.bengaliLabels) listOf("ক", "খ", "গ", "ঘ", "ঙ", "চ") else listOf("A", "B", "C", "D", "E", "F")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .let { if (isActive) it.border(1.2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)).padding(8.dp) else it }
            .clickable(onClick = onSelect),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            BasicTextField(
                value = block.question,
                onValueChange = onQuestionChange,
                textStyle = TextStyle(fontSize = (13.5f * zoomScale).sp, fontWeight = FontWeight.SemiBold, color = inkColor),
                cursorBrush = SolidColor(inkColor),
                modifier = Modifier.weight(1f),
            )
            if (isActive) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, "Delete MCQ", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
            }
        }
        val chunks = if (block.twoColumns) block.options.chunked(2) else block.options.map { listOf(it) }
        var optIdx = 0
        chunks.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { opt ->
                    val lbl = labels.getOrElse(optIdx) { "${optIdx + 1}" }
                    optIdx++
                    Text(
                        text = "($lbl) $opt",
                        fontSize = (12.5f * zoomScale).sp,
                        color = inkColor.copy(alpha = 0.9f),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
fun IndexBlockItem(
    block: DocBlock.IndexBlock,
    allBlocks: List<DocBlock>,
    isActive: Boolean,
    inkColor: Color,
    mutedInkColor: Color,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    val entries = buildAzIndexEntries(allBlocks)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = inkColor.copy(alpha = 0.03f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .border(if (isActive) 1.4.dp else 0.7.dp, if (isActive) MaterialTheme.colorScheme.primary else mutedInkColor.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .clickable(onClick = onSelect),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(block.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                if (isActive) IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, "Delete index", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)) }
            }
            if (entries.isEmpty()) {
                Text("No indexed keywords yet.", style = MaterialTheme.typography.bodySmall, color = mutedInkColor)
            } else {
                entries.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { (letter, words) ->
                            Text("$letter: ${words.joinToString(", ")}", fontSize = 11.sp, color = inkColor, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CrossRefBlockItem(
    block: DocBlock.CrossRef,
    isActive: Boolean,
    onJump: (String) -> Unit,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
            .clickable { onSelect(); onJump(block.targetBlockId) }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Outlined.Link, "Cross reference", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
        Text("${block.prefix} ${block.label}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        if (isActive) {
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/**
 * Shared A-Z term index builder used by both Compose editor and PdfExportEngine.
 */
fun buildAzIndexEntries(blocks: List<DocBlock>): List<Pair<String, List<String>>> {
    val freq = mutableMapOf<String, Int>()
    val regex = Regex("[\\p{L}]{4,}")
    val stop = setOf("that", "this", "with", "from", "have", "were", "will", "your", "about", "there", "which", "their", "what", "when", "where", "then", "than", "into", "some", "more", "also")
    for (b in blocks) {
        if (b is DocBlock.Paragraph && b.text.isNotBlank()) {
            regex.findAll(b.text).forEach { m ->
                val w = m.value
                val lower = w.lowercase()
                if (lower !in stop) freq[w.replaceFirstChar { it.uppercase() }] = (freq[w.replaceFirstChar { it.uppercase() }] ?: 0) + 1
            }
        }
    }
    return freq.entries
        .sortedByDescending { it.value }
        .take(24)
        .map { it.key }
        .groupBy { it.first().uppercase() }
        .toSortedMap()
        .map { (k, v) -> k to v.sorted() }
}
