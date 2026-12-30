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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DynamicForm
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.CalloutCardStyle
import com.example.data.model.DocBlock
import com.example.data.model.PageOrientation
import com.example.data.model.ParagraphKind
import com.example.data.model.WordArtStyle

private enum class StudioCategory(val label: String) {
    PAGES("Pages"),
    WORDART("WordArt"),
    STICKERS("Stickers"),
    BLOCKS("Ready Blocks"),
    FORMS("Forms & MCQ"),
    REFS("Refs & Fields"),
}

private data class StickerPreset(val glyph: String, val label: String, val colorArgb: Int, val bgArgb: Int)

private val StickerGroups = linkedMapOf(
    "Status" to listOf(
        StickerPreset("✓", "Done", 0xFF1B5E20.toInt(), 0x332E7D32),
        StickerPreset("★", "Star", 0xFFB45309.toInt(), 0x33F59E0B),
        StickerPreset("!", "Alert", 0xFFB91C1C.toInt(), 0x33DC2626),
        StickerPreset("?", "Help", 0xFF1D4ED8.toInt(), 0x332563EB),
        StickerPreset("♥", "Fav", 0xFFBE185D.toInt(), 0x33EC4899),
        StickerPreset("●", "Pin", 0xFF4338CA.toInt(), 0x336366F1),
    ),
    "Education" to listOf(
        StickerPreset("A+", "Grade", 0xFF065F46.toInt(), 0x3310B981),
        StickerPreset("100", "Score", 0xFF991B1B.toInt(), 0x33EF4444),
        StickerPreset("Q:", "Ques", 0xFF1E40AF.toInt(), 0x333B82F6),
        StickerPreset("Ans", "Ans", 0xFF166534.toInt(), 0x3322C55E),
        StickerPreset("NB", "Note", 0xFF6B21A8.toInt(), 0x33A855F7),
        StickerPreset("∑", "Math", 0xFF0F766E.toInt(), 0x3314B8A6),
    ),
    "Business" to listOf(
        StickerPreset("PAID", "Paid", 0xFF166534.toInt(), 0x2816A34A),
        StickerPreset("DUE", "Due", 0xFF9A3412.toInt(), 0x28EA580C),
        StickerPreset("NEW", "New", 0xFF1D4ED8.toInt(), 0x282563EB),
        StickerPreset("VIP", "VIP", 0xFF78350F.toInt(), 0x33F59E0B),
        StickerPreset("PRO", "Pro", 0xFF312E81.toInt(), 0x286366F1),
        StickerPreset("৳", "BDT", 0xFF065F46.toInt(), 0x28059669),
    ),
    "Bangla" to listOf(
        StickerPreset("গুরুত্বপূর্ণ", "Imp", 0xFF991B1B.toInt(), 0x22DC2626),
        StickerPreset("নোট", "Note", 0xFF1E40AF.toInt(), 0x222563EB),
        StickerPreset("সঠিক", "OK", 0xFF166534.toInt(), 0x2216A34A),
        StickerPreset("খসড়া", "Draft", 0xFF6B21A8.toInt(), 0x229333EA),
        StickerPreset("বিঃদ্রঃ", "NB", 0xFF92400E.toInt(), 0x22D97706),
        StickerPreset("নমুনা", "Sample", 0xFF334155.toInt(), 0x22475569),
    ),
    "Arrows" to listOf(
        StickerPreset("→", "Right", 0xFF1E3A8A.toInt(), 0x223B82F6),
        StickerPreset("←", "Left", 0xFF1E3A8A.toInt(), 0x223B82F6),
        StickerPreset("↑", "Up", 0xFF065F46.toInt(), 0x2210B981),
        StickerPreset("↓", "Down", 0xFF991B1B.toInt(), 0x22EF4444),
        StickerPreset("➔", "Next", 0xFF4338CA.toInt(), 0x226366F1),
        StickerPreset("⇒", "Result", 0xFF0F766E.toInt(), 0x2214B8A6),
    ),
)

@Composable
fun WordInsertStudioDialog(
    docBlocks: List<DocBlock>,
    onAddBlankPage: () -> Unit,
    onInsertPageBreak: () -> Unit,
    onInsertSectionBreak: (String, PageOrientation?, Int?) -> Unit,
    onInsertWordArtInline: (String, WordArtStyle) -> Unit,
    onInsertWordArtOverlay: (String, WordArtStyle) -> Unit,
    onInsertCalloutCard: (CalloutCardStyle, String) -> Unit,
    onInsertStickerOverlay: (text: String, strokeArgb: Int, fillArgb: Int, textColorArgb: Int) -> Unit,
    onInsertReadyBlock: (String) -> Unit,
    onInsertFormField: (label: String, fieldType: String, options: List<String>) -> Unit,
    onInsertMcq: (question: String, options: List<String>, bengaliLabels: Boolean, twoColumns: Boolean, answerIdx: Int?) -> Unit,
    onInsertCrossRef: (targetBlockId: String, label: String, prefix: String) -> Unit,
    onInsertIndexBlock: () -> Unit,
    onInsertAutoField: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var category by remember { mutableStateOf(StudioCategory.PAGES) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth().heightIn(max = 620.dp).testTag("word_insert_studio_dialog"),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Insert Studio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close") }
                }

                // Category Chips
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StudioCategory.entries.forEach { c ->
                        FilterChip(
                            selected = category == c,
                            onClick = { category = c },
                            label = { Text(c.label, fontSize = 11.5.sp) },
                        )
                    }
                }

                HorizontalDivider()

                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (category) {
                        StudioCategory.PAGES -> {
                            StudioTile(Icons.Outlined.InsertPageBreak, "Blank Page", "Insert a fresh empty page after current page") {
                                onAddBlankPage(); onDismiss()
                            }
                            StudioTile(Icons.Outlined.InsertPageBreak, "Page Break", "Start the next content on a new page") {
                                onInsertPageBreak(); onDismiss()
                            }
                            StudioTile(Icons.Outlined.Description, "Section Break (Next Page)", "Separate document chapters or formatting") {
                                onInsertSectionBreak("Section Break (Next Page)", null, null); onDismiss()
                            }
                            StudioTile(Icons.Outlined.Description, "Landscape Section", "Mark a wide table or chart section") {
                                onInsertSectionBreak("Landscape Section", PageOrientation.LANDSCAPE, null); onDismiss()
                            }
                            StudioTile(Icons.Outlined.Description, "2-Column Section", "Start a newsletter or exam 2-column block") {
                                onInsertSectionBreak("2-Column Section", null, 2); onDismiss()
                            }
                        }

                        StudioCategory.WORDART -> {
                            var waText by remember { mutableStateOf("Headline Title") }
                            var waStyle by remember { mutableStateOf(WordArtStyle.GRADIENT_BLUE) }
                            OutlinedTextField(
                                value = waText,
                                onValueChange = { waText = it },
                                label = { Text("WordArt Text") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                WordArtStyle.entries.forEach { st ->
                                    FilterChip(selected = waStyle == st, onClick = { waStyle = st }, label = { Text(st.label, fontSize = 11.sp) })
                                }
                            }
                            WordArtPreviewBanner(waText.ifBlank { "WordArt" }, waStyle)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(onClick = { onInsertWordArtOverlay(waText.ifBlank { "WordArt" }, waStyle); onDismiss() }, modifier = Modifier.weight(1f)) {
                                    Text("Floating")
                                }
                                Button(onClick = { onInsertWordArtInline(waText.ifBlank { "WordArt" }, waStyle); onDismiss() }, modifier = Modifier.weight(1f)) {
                                    Text("Inline")
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text("Styled Callout Cards", style = MaterialTheme.typography.labelLarge)
                            CalloutCardStyle.entries.chunked(2).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    row.forEach { card ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color(card.bgArgb),
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .border(1.dp, Color(card.accentArgb).copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                                .clickable { onInsertCalloutCard(card, "${card.label}: Write your note here."); onDismiss() },
                                        ) {
                                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(card.iconGlyph, fontSize = 15.sp)
                                                Text(card.label, style = MaterialTheme.typography.labelMedium, color = Color(card.accentArgb), fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        StudioCategory.STICKERS -> {
                            StickerGroups.forEach { (grpName, items) ->
                                Text(grpName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                items.chunked(3).forEach { row ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        row.forEach { sp ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = Color(sp.bgArgb),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .border(1.dp, Color(sp.colorArgb).copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        onInsertStickerOverlay(sp.glyph, sp.colorArgb, sp.bgArgb, sp.colorArgb)
                                                        onDismiss()
                                                    },
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                ) {
                                                    Text(sp.glyph, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(sp.colorArgb), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(sp.label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        StudioCategory.BLOCKS -> {
                            val blocks = listOf(
                                Triple("invoice", "Invoice / Bill Table", "Itemized invoice with Qty, Unit Price, Total & AutoSum"),
                                Triple("letterhead", "Official Letterhead", "Organization banner, date, address & subject line"),
                                Triple("resume", "Resume Header Block", "Name, role, email, phone & summary section"),
                                Triple("notice", "Notice / Circular", "Centered official notice header, body & authority sign"),
                                Triple("agenda", "Meeting Agenda", "Date, attendees, discussion points & action table"),
                                Triple("calendar", "Weekly Schedule Grid", "7-day planner / routine table"),
                                Triple("kanban", "Task Tracker Board", "To Do / Doing / Done status table"),
                                Triple("exam_header", "Exam Question Header", "School/College name, subject, time, full marks"),
                            )
                            blocks.forEach { (key, title, desc) ->
                                StudioTile(Icons.Outlined.Description, title, desc) {
                                    onInsertReadyBlock(key); onDismiss()
                                }
                            }
                        }

                        StudioCategory.FORMS -> {
                            var formTab by remember { mutableIntStateOf(0) }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(selected = formTab == 0, onClick = { formTab = 0 }, label = { Text("Form Fields") })
                                FilterChip(selected = formTab == 1, onClick = { formTab = 1 }, label = { Text("MCQ Builder") })
                            }
                            if (formTab == 0) {
                                var label by remember { mutableStateOf("Full Name") }
                                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Field Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                StudioTile(Icons.Outlined.DynamicForm, "Fill-in-the-Blank Line", "Label with clean writing underline") {
                                    onInsertFormField(label.ifBlank { "Field" }, "LINE", emptyList()); onDismiss()
                                }
                                StudioTile(Icons.Outlined.DynamicForm, "Checkbox Group", "Yes / No / N/A selectable options") {
                                    onInsertFormField(label.ifBlank { "Select" }, "CHECKBOX", listOf("Yes", "No", "N/A")); onDismiss()
                                }
                                StudioTile(Icons.Outlined.DynamicForm, "Dropdown Choice Box", "Printable option box with choices") {
                                    onInsertFormField(label.ifBlank { "Choice" }, "CHOICE", listOf("Option A", "Option B", "Option C")); onDismiss()
                                }
                                StudioTile(Icons.Outlined.Badge, "Signature & Date Line", "Official sign-off block") {
                                    onInsertFormField(label.ifBlank { "Authorized Signature" }, "SIGNATURE_DATE", emptyList()); onDismiss()
                                }
                            } else {
                                var qText by remember { mutableStateOf("Which option is correct?") }
                                var opt1 by remember { mutableStateOf("Option 1") }
                                var opt2 by remember { mutableStateOf("Option 2") }
                                var opt3 by remember { mutableStateOf("Option 3") }
                                var opt4 by remember { mutableStateOf("Option 4") }
                                var bnLabels by remember { mutableStateOf(true) }
                                var twoCols by remember { mutableStateOf(true) }
                                OutlinedTextField(value = qText, onValueChange = { qText = it }, label = { Text("Question") }, modifier = Modifier.fillMaxWidth())
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(value = opt1, onValueChange = { opt1 = it }, label = { Text(if (bnLabels) "ক" else "A") }, singleLine = true, modifier = Modifier.weight(1f))
                                    OutlinedTextField(value = opt2, onValueChange = { opt2 = it }, label = { Text(if (bnLabels) "খ" else "B") }, singleLine = true, modifier = Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(value = opt3, onValueChange = { opt3 = it }, label = { Text(if (bnLabels) "গ" else "C") }, singleLine = true, modifier = Modifier.weight(1f))
                                    OutlinedTextField(value = opt4, onValueChange = { opt4 = it }, label = { Text(if (bnLabels) "ঘ" else "D") }, singleLine = true, modifier = Modifier.weight(1f))
                                }
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Bangla ক/খ/গ/ঘ", style = MaterialTheme.typography.bodySmall)
                                    Switch(checked = bnLabels, onCheckedChange = { bnLabels = it })
                                    Text("2-Col", style = MaterialTheme.typography.bodySmall)
                                    Switch(checked = twoCols, onCheckedChange = { twoCols = it })
                                }
                                Button(
                                    onClick = {
                                        onInsertMcq(qText.trim(), listOf(opt1, opt2, opt3, opt4), bnLabels, twoCols, null)
                                        onDismiss()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Outlined.Quiz, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Insert MCQ Question")
                                }
                            }
                        }

                        StudioCategory.REFS -> {
                            Text("Dynamic Auto Fields", style = MaterialTheme.typography.labelLarge)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("{Date}", "{Time}", "{Title}", "{Author}", "{Page}", "{TotalPages}").forEach { field ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { onInsertAutoField(field); onDismiss() },
                                        label = { Text(field, fontSize = 11.5.sp) },
                                    )
                                }
                            }

                            HorizontalDivider()
                            StudioTile(Icons.Outlined.TextFields, "A–Z Term Index Block", "Auto-generated alphabetical keyword index") {
                                onInsertIndexBlock(); onDismiss()
                            }

                            HorizontalDivider()
                            Text("Cross-Reference Jump Link", style = MaterialTheme.typography.labelLarge)
                            val targets = remember(docBlocks) {
                                docBlocks.mapNotNull { b ->
                                    when (b) {
                                        is DocBlock.Paragraph -> if (b.text.isNotBlank() && b.kind in setOf(ParagraphKind.TITLE, ParagraphKind.HEADING_1, ParagraphKind.HEADING_2, ParagraphKind.HEADING_3)) {
                                            b.id to b.text.take(40)
                                        } else null
                                        is DocBlock.Image -> b.id to (b.caption.ifBlank { "Figure" })
                                        is DocBlock.Table -> b.id to "Table (${b.rows.size}×${b.rows.firstOrNull()?.size ?: 0})"
                                        is DocBlock.Chart -> b.id to "Chart: ${b.title}"
                                        is DocBlock.Equation -> b.id to "Eq ${b.label.ifBlank { b.formula.take(16) }}"
                                        else -> null
                                    }
                                }
                            }
                            if (targets.isEmpty()) {
                                Text("Add a Heading, Table, Figure or Chart first.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                targets.take(16).forEach { (id, label) ->
                                    StudioTile(Icons.Outlined.Link, label, "Tap to insert 'See $label'") {
                                        onInsertCrossRef(id, label, "See"); onDismiss()
                                    }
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
private fun StudioTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun WordArtPreviewBanner(text: String, style: WordArtStyle, modifier: Modifier = Modifier) {
    val brush = when (style) {
        WordArtStyle.GRADIENT_BLUE -> Brush.horizontalGradient(listOf(Color(0xFF1E3A8A), Color(0xFF2563EB), Color(0xFF0EA5E9)))
        WordArtStyle.SUNSET -> Brush.horizontalGradient(listOf(Color(0xFFDC2626), Color(0xFFF97316), Color(0xFFFACC15)))
        WordArtStyle.EMERALD -> Brush.horizontalGradient(listOf(Color(0xFF065F46), Color(0xFF10B981)))
        WordArtStyle.SHADOW_DARK -> Brush.horizontalGradient(listOf(Color(0xFF0F172A), Color(0xFF334155)))
        WordArtStyle.RIBBON -> Brush.horizontalGradient(listOf(Color(0xFF6B21A8), Color(0xFFEC4899)))
        WordArtStyle.OUTLINE -> Brush.horizontalGradient(listOf(Color(0x00FFFFFF), Color(0x00FFFFFF)))
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(brush)
            .let {
                if (style == WordArtStyle.OUTLINE) it.border(2.dp, Color(0xFF2B579A), RoundedCornerShape(10.dp))
                else it
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (style == WordArtStyle.OUTLINE) Color(0xFF2B579A) else Color.White,
            textAlign = TextAlign.Center,
        )
    }
}
