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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DocumentMetadata
import com.example.data.model.PageBorderStyle
import com.example.data.model.PageSetup
import com.example.data.model.TableStylePreset

data class DocThemePreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val headingFont: String,
    val bodyFont: String,
    val accentArgb: Int,
    val paperColorArgb: Int?,
    val tableStyle: TableStylePreset,
    val borderStyle: PageBorderStyle,
)

val DocThemePresets = listOf(
    DocThemePreset("classic", "Classic Word", "Clean Inter + Royal Blue", "Inter", "Inter", 0xFF2B579A.toInt(), null, TableStylePreset.BLUE_HEADER, PageBorderStyle.NONE),
    DocThemePreset("academic", "Academic", "Serif typography + Thin frame", "Lora", "Lora", 0xFF1E3A5F.toInt(), null, TableStylePreset.CLASSIC, PageBorderStyle.THIN),
    DocThemePreset("corporate", "Corporate", "Sharp slate headers & borders", "Montserrat", "Roboto", 0xFF253042.toInt(), null, TableStylePreset.DARK_SLATE, PageBorderStyle.ACCENT),
    DocThemePreset("modern", "Modern", "Airy sans with teal accent", "Poppins", "Inter", 0xFF0F766E.toInt(), null, TableStylePreset.STRIPED, PageBorderStyle.NONE),
    DocThemePreset("editorial", "Editorial", "Warm cream paper & Georgia vibe", "Playfair Display", "Merriweather", 0xFF7C2D12.toInt(), 0xFFFAF5EA.toInt(), TableStylePreset.MINIMAL, PageBorderStyle.DOUBLE),
    DocThemePreset("bangla_classic", "Bangla Classic", "Noto Serif Bengali + crisp margins", "Noto Serif Bengali", "Noto Serif Bengali", 0xFF14532D.toInt(), null, TableStylePreset.CLASSIC, PageBorderStyle.THIN),
)

@Composable
fun DocumentThemesDialog(
    activeThemeId: String,
    onApplyTheme: (DocThemePreset) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Document Themes & Style Sets") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("1-tap updates heading font, body font, border & table style globally.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DocThemePresets.forEach { preset ->
                    val selected = activeThemeId == preset.id
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(if (selected) 1.5.dp else 0.7.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .clickable { onApplyTheme(preset); onDismiss() },
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.accentArgb))
                                    .border(2.dp, preset.paperColorArgb?.let { Color(it) } ?: Color.White, CircleShape),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(preset.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text(preset.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
fun WatermarkGalleryDialog(
    pageSetup: PageSetup,
    onApply: (text: String, opacity: Float, angle: Float, colorArgb: Int, scale: Float) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(pageSetup.watermarkText) }
    var opacity by remember { mutableFloatStateOf(pageSetup.watermarkOpacity) }
    var angle by remember { mutableFloatStateOf(pageSetup.watermarkAngleDeg) }
    var colorArgb by remember { mutableIntStateOf(pageSetup.watermarkColorArgb) }
    var scale by remember { mutableFloatStateOf(pageSetup.watermarkScale) }

    val presets = listOf("", "CONFIDENTIAL", "DRAFT", "COPY", "SAMPLE", "URGENT", "DO NOT COPY", "খসড়া", "গোপনীয়", "নমুনা")
    val colors = listOf(0xFF2B579A.toInt(), 0xFF6B7280.toInt(), 0xFF991B1B.toInt(), 0xFF166534.toInt(), 0xFF6B21A8.toInt(), 0xFF0F172A.toInt())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Watermark Gallery") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { p ->
                        FilterChip(
                            selected = text == p,
                            onClick = { text = p },
                            label = { Text(p.ifEmpty { "None" }, fontSize = 11.sp) },
                        )
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Custom Text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Color", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    colors.forEach { c ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(if (colorArgb == c) 2.5.dp else 1.dp, if (colorArgb == c) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
                                .clickable { colorArgb = c },
                        )
                    }
                }
                Text("Opacity: ${(opacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.03f..0.45f)
                Text("Angle: ${angle.toInt()}°", style = MaterialTheme.typography.labelSmall)
                Slider(value = angle, onValueChange = { angle = it }, valueRange = -75f..75f)
                Text("Size: ${(scale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                Slider(value = scale, onValueChange = { scale = it }, valueRange = 0.5f..1.8f)
            }
        },
        confirmButton = {
            Button(onClick = { onApply(text.trim(), opacity, angle, colorArgb, scale); onDismiss() }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun EnhancedHeaderFooterDialog(
    pageSetup: PageSetup,
    docTitle: String,
    authorName: String,
    onDismiss: () -> Unit,
    onSave: (header: String, footer: String, watermark: String, showPageNum: Boolean, diffOddEven: Boolean, evenHeader: String, evenFooter: String, mirrorMargins: Boolean) -> Unit,
) {
    var header by remember { mutableStateOf(pageSetup.headerText) }
    var footer by remember { mutableStateOf(pageSetup.footerText) }
    var watermark by remember { mutableStateOf(pageSetup.watermarkText) }
    var showNum by remember { mutableStateOf(pageSetup.showPageNumbers) }
    var diffOddEven by remember { mutableStateOf(pageSetup.differentOddEvenHeaders) }
    var evenHeader by remember { mutableStateOf(pageSetup.evenHeaderText) }
    var evenFooter by remember { mutableStateOf(pageSetup.evenFooterText) }
    var mirrorMargins by remember { mutableStateOf(pageSetup.mirrorMargins) }

    val presets = listOf(
        "Classic" to (docTitle to authorName.ifBlank { "Document" }),
        "Formal" to ("CONFIDENTIAL  •  $docTitle" to "Prepared by ${authorName.ifBlank { "Author" }}"),
        "Academic" to (docTitle to "Research Draft"),
        "Clean" to ("" to ""),
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Headers, Footers & Margins") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Preset Gallery", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { (name, pair) ->
                        FilterChip(
                            selected = false,
                            onClick = { header = pair.first; footer = pair.second },
                            label = { Text(name, fontSize = 11.sp) },
                        )
                    }
                }
                OutlinedTextField(value = header, onValueChange = { header = it }, label = { Text(if (diffOddEven) "Odd Page Header" else "Header") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = footer, onValueChange = { footer = it }, label = { Text(if (diffOddEven) "Odd Page Footer" else "Footer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Odd / Even Different", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = diffOddEven, onCheckedChange = { diffOddEven = it })
                }
                if (diffOddEven) {
                    OutlinedTextField(value = evenHeader, onValueChange = { evenHeader = it }, label = { Text("Even Page Header") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = evenFooter, onValueChange = { evenFooter = it }, label = { Text("Even Page Footer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(value = watermark, onValueChange = { watermark = it }, label = { Text("Watermark") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Page Numbers", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = showNum, onCheckedChange = { showNum = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Mirror Margins (Book)", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = mirrorMargins, onCheckedChange = { mirrorMargins = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(header.trim(), footer.trim(), watermark.trim(), showNum, diffOddEven, evenHeader.trim(), evenFooter.trim(), mirrorMargins)
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun DocumentPropertiesDialog(
    title: String,
    metadata: DocumentMetadata,
    wordCount: Int,
    pageCount: Int,
    onSave: (newTitle: String, DocumentMetadata) -> Unit,
    onDismiss: () -> Unit,
) {
    var t by remember { mutableStateOf(title) }
    var author by remember { mutableStateOf(metadata.author) }
    var subject by remember { mutableStateOf(metadata.subject) }
    var keywords by remember { mutableStateOf(metadata.keywords) }
    var category by remember { mutableStateOf(metadata.category) }
    var company by remember { mutableStateOf(metadata.company) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Document Properties & Metadata") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("$pageCount pages  •  $wordCount words  •  Embedded in DOCX export", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider()
                OutlinedTextField(value = t, onValueChange = { t = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = author, onValueChange = { author = it }, label = { Text("Author") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = keywords, onValueChange = { keywords = it }, label = { Text("Keywords (comma)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Organization / Company") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    t.trim().ifBlank { "Untitled" },
                    DocumentMetadata(author.trim(), subject.trim(), keywords.trim(), category.trim(), company.trim()),
                )
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
