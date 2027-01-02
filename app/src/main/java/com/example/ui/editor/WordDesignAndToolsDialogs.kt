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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import com.example.data.util.ImageHelper
import com.example.data.model.DocumentMetadata
import com.example.data.model.PageBorderStyle
import com.example.data.model.PageSetup
import com.example.data.model.TableStylePreset
import com.example.ui.theme.DocFontSpecs
import com.example.ui.theme.resolveFontFamily
import kotlinx.coroutines.launch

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
    onApply: (
        text: String,
        opacity: Float,
        angle: Float,
        colorArgb: Int,
        scale: Float,
        fontFamily: String,
        imageFileName: String?,
        washout: Boolean,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // 0 = No watermark, 1 = Picture watermark, 2 = Text watermark
    var mode by remember {
        mutableIntStateOf(
            when {
                pageSetup.watermarkImageFileName != null -> 1
                pageSetup.watermarkText.isNotBlank() -> 2
                else -> 0
            },
        )
    }
    var imageFileName by remember { mutableStateOf(pageSetup.watermarkImageFileName) }
    var washout by remember { mutableStateOf(pageSetup.watermarkWashout) }
    var scale by remember { mutableFloatStateOf(pageSetup.watermarkScale) }

    var text by remember { mutableStateOf(pageSetup.watermarkText.ifBlank { "CONFIDENTIAL" }) }
    var fontFamily by remember { mutableStateOf(pageSetup.watermarkFontFamily.ifBlank { "Inter" }) }
    var opacity by remember { mutableFloatStateOf(pageSetup.watermarkOpacity) }
    var semitransparent by remember { mutableStateOf(pageSetup.watermarkOpacity < 0.3f) }
    var isDiagonal by remember { mutableStateOf(kotlin.math.abs(pageSetup.watermarkAngleDeg) > 1f) }
    var colorArgb by remember { mutableIntStateOf(pageSetup.watermarkColorArgb) }

    var showScaleMenu by remember { mutableStateOf(false) }
    var showTextPresetMenu by remember { mutableStateOf(false) }
    var showFontMenu by remember { mutableStateOf(false) }
    var showSizeMenu by remember { mutableStateOf(false) }
    var showFullColorPicker by remember { mutableStateOf(false) }

    val picturePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = ImageHelper.importImageFromUri(context, uri)
                if (saved != null) {
                    imageFileName = saved
                    mode = 1
                }
            }
        }
    }

    val textPresets = listOf("ASAP", "CONFIDENTIAL", "COPY", "DO NOT COPY", "DRAFT", "ORIGINAL", "SAMPLE", "URGENT", "খসড়া", "গোপনীয়", "নমুনা")
    val quickColors = listOf(0xFF808080.toInt(), 0xFF2B579A.toInt(), 0xFF991B1B.toInt(), 0xFF166534.toInt(), 0xFF6B21A8.toInt(), 0xFF0F172A.toInt())
    val scaleOptions = listOf(1.0f to "Auto", 0.5f to "50%", 1.0f to "100%", 1.35f to "150%", 1.8f to "200%")
    val sizeOptions = listOf(1.0f to "Auto", 0.65f to "36", 0.85f to "48", 1.05f to "60", 1.3f to "72", 1.6f to "96")

    if (showFullColorPicker) {
        FullColorPaletteDialog(
            title = "Watermark Color",
            initialArgb = colorArgb,
            showOpacitySlider = false,
            allowTransparent = false,
            onDismiss = { showFullColorPicker = false },
            onApply = { c -> colorArgb = c; showFullColorPicker = false },
        )
    }

    fun applyNow() {
        when (mode) {
            0 -> onApply("", opacity, if (isDiagonal) -35f else 0f, colorArgb, scale, fontFamily, null, washout)
            1 -> onApply("", opacity, 0f, colorArgb, scale, fontFamily, imageFileName, washout)
            else -> onApply(
                text.trim(),
                if (semitransparent) opacity.coerceIn(0.05f, 0.22f) else 0.45f,
                if (isDiagonal) -35f else 0f,
                colorArgb,
                scale,
                fontFamily,
                null,
                washout,
            )
        }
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
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Printed Watermark", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

                // No watermark
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { mode = 0 }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = mode == 0, onClick = { mode = 0 })
                    Text("No watermark", style = MaterialTheme.typography.bodyMedium)
                }

                // Picture watermark
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { mode = 1 }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = mode == 1, onClick = { mode = 1 })
                    Text("Picture watermark", style = MaterialTheme.typography.bodyMedium)
                }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 34.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = {
                                mode = 1
                                picturePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            enabled = true,
                        ) { Text(if (imageFileName == null) "Select Picture..." else "Change Picture...", fontSize = 12.sp) }
                        if (imageFileName != null) {
                            Text("✓ Selected", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Scale:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Box {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp)).clickable(enabled = mode == 1) { showScaleMenu = true },
                            ) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${(scale * 100).toInt()}%", fontSize = 12.sp)
                                    Icon(Icons.Outlined.ArrowDropDown, null, Modifier.size(16.dp))
                                }
                            }
                            DropdownMenu(expanded = showScaleMenu, onDismissRequest = { showScaleMenu = false }) {
                                scaleOptions.forEach { (v, lbl) ->
                                    DropdownMenuItem(text = { Text(lbl) }, onClick = { scale = v; showScaleMenu = false })
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable(enabled = mode == 1) { washout = !washout }) {
                            Checkbox(checked = washout, onCheckedChange = { washout = it }, enabled = mode == 1)
                            Text("Washout", fontSize = 12.sp)
                        }
                    }
                }

                HorizontalDivider()

                // Text watermark
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { mode = 2 }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = mode == 2, onClick = { mode = 2 })
                    Text("Text watermark", style = MaterialTheme.typography.bodyMedium)
                }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 34.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it; mode = 2 },
                            label = { Text("Text") },
                            singleLine = true,
                            enabled = mode == 2,
                            modifier = Modifier.weight(1f),
                        )
                        Box {
                            OutlinedButton(onClick = { mode = 2; showTextPresetMenu = true }) {
                                Icon(Icons.Outlined.ArrowDropDown, "Presets")
                            }
                            DropdownMenu(expanded = showTextPresetMenu, onDismissRequest = { showTextPresetMenu = false }) {
                                textPresets.forEach { p ->
                                    DropdownMenuItem(text = { Text(p) }, onClick = { text = p; showTextPresetMenu = false })
                                }
                            }
                        }
                    }
                    // Font + Size dropdowns
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.weight(1.3f)) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth().border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp)).clickable(enabled = mode == 2) { showFontMenu = true },
                            ) {
                                Row(Modifier.padding(horizontal = 8.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(fontFamily, fontFamily = resolveFontFamily(fontFamily), fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1)
                                    Icon(Icons.Outlined.ArrowDropDown, null, Modifier.size(16.dp))
                                }
                            }
                            DropdownMenu(expanded = showFontMenu, onDismissRequest = { showFontMenu = false }) {
                                DocFontSpecs.take(18).forEach { spec ->
                                    DropdownMenuItem(
                                        text = { Text(spec.key, fontFamily = resolveFontFamily(spec.key)) },
                                        onClick = { fontFamily = spec.key; showFontMenu = false },
                                    )
                                }
                            }
                        }
                        Box(modifier = Modifier.weight(0.7f)) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth().border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp)).clickable(enabled = mode == 2) { showSizeMenu = true },
                            ) {
                                Row(Modifier.padding(horizontal = 8.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(sizeOptions.minByOrNull { kotlin.math.abs(it.first - scale) }?.second ?: "Auto", fontSize = 12.sp, modifier = Modifier.weight(1f))
                                    Icon(Icons.Outlined.ArrowDropDown, null, Modifier.size(16.dp))
                                }
                            }
                            DropdownMenu(expanded = showSizeMenu, onDismissRequest = { showSizeMenu = false }) {
                                sizeOptions.forEach { (v, lbl) ->
                                    DropdownMenuItem(text = { Text(lbl) }, onClick = { scale = v; showSizeMenu = false })
                                }
                            }
                        }
                    }
                    // Color row + More Colors + Semitransparent
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        quickColors.forEach { c ->
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(c))
                                    .border(if (colorArgb == c) 2.2.dp else 0.8.dp, if (colorArgb == c) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                    .clickable(enabled = mode == 2) { colorArgb = c },
                            )
                        }
                        TextButton(onClick = { showFullColorPicker = true }, enabled = mode == 2) { Text("More...", fontSize = 11.sp) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable(enabled = mode == 2) { semitransparent = !semitransparent }) {
                        Checkbox(checked = semitransparent, onCheckedChange = { semitransparent = it }, enabled = mode == 2)
                        Text("Semitransparent", fontSize = 12.sp)
                    }
                    if (semitransparent && mode == 2) {
                        Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.04f..0.28f)
                    }
                    // Layout: Diagonal vs Horizontal
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Layout:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable(enabled = mode == 2) { isDiagonal = true }) {
                            RadioButton(selected = isDiagonal, onClick = { isDiagonal = true }, enabled = mode == 2)
                            Text("Diagonal", fontSize = 12.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable(enabled = mode == 2) { isDiagonal = false }) {
                            RadioButton(selected = !isDiagonal, onClick = { isDiagonal = false }, enabled = mode == 2)
                            Text("Horizontal", fontSize = 12.sp)
                        }
                    }
                }

                HorizontalDivider()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    OutlinedButton(onClick = { applyNow() }) { Text("Apply") }
                    Button(onClick = { applyNow(); onDismiss() }) { Text("OK") }
                }
            }
        }
    }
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
