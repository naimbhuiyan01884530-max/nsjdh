package com.example.ui.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.RestorePage
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.DocumentEntity
import com.example.data.model.DocBlock
import com.example.data.model.DocumentStats
import com.example.data.model.ParagraphKind
import com.example.data.model.ProofIssue
import com.example.data.model.WordDocument

data class AccessibilityFinding(
    val blockId: String?,
    val severity: String,
    val title: String,
    val detail: String,
)

fun runAccessibilityCheck(doc: WordDocument): List<AccessibilityFinding> {
    val findings = mutableListOf<AccessibilityFinding>()
    if (doc.title.isBlank() || doc.title.equals("Untitled", ignoreCase = true)) {
        findings += AccessibilityFinding(null, "Warning", "Missing descriptive title", "Give the document a clear title for PDF readers and exports.")
    }
    if (doc.metadata.author.isBlank()) {
        findings += AccessibilityFinding(null, "Info", "Author property is empty", "Add an author in Document Info for polished metadata.")
    }
    var lastLevel = 0
    doc.blocks.forEachIndexed { idx, block ->
        when (block) {
            is DocBlock.Image -> if (block.caption.isBlank()) {
                findings += AccessibilityFinding(block.id, "Warning", "Image #${idx + 1} missing caption / alt text", "Add a descriptive caption for screen readers and figures.")
            }
            is DocBlock.Table -> {
                if (!block.hasHeaderRow) {
                    findings += AccessibilityFinding(block.id, "Warning", "Table missing header row", "Enable a header row for clearer reading order.")
                }
                val emptyCount = block.rows.sumOf { r -> r.count { it.text.isBlank() } }
                val totalCells = block.rows.sumOf { it.size }
                if (totalCells > 0 && emptyCount == totalCells) {
                    findings += AccessibilityFinding(block.id, "Info", "Empty table detected", "Fill or remove blank tables to avoid reader confusion.")
                }
            }
            is DocBlock.Paragraph -> {
                val lvl = when (block.kind) {
                    ParagraphKind.HEADING_1 -> 1
                    ParagraphKind.HEADING_2 -> 2
                    ParagraphKind.HEADING_3 -> 3
                    else -> 0
                }
                if (lvl > 0) {
                    if (lastLevel > 0 && lvl > lastLevel + 1) {
                        findings += AccessibilityFinding(block.id, "Warning", "Skipped heading level (H$lastLevel → H$lvl)", "Avoid jumping over heading levels for structured navigation.")
                    }
                    lastLevel = lvl
                }
            }
            else -> Unit
        }
    }
    return findings
}

@Composable
fun MarkAsFinalBanner(onUnlock: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Lock, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "Marked as Final — Read-only",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onUnlock) {
                Icon(Icons.Outlined.LockOpen, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Edit Anyway")
            }
        }
    }
}

@Composable
fun AutoRecoverBanner(
    draftTitle: String,
    onRestore: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.RestorePage, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("AutoRecover draft found", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Text(draftTitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            TextButton(onClick = onDiscard) { Text("Discard") }
            Button(onClick = onRestore) { Text("Recover") }
        }
    }
}

@Composable
fun InspectDocumentDialog(
    doc: WordDocument,
    onClean: (
        clearMetadata: Boolean,
        clearComments: Boolean,
        clearBookmarks: Boolean,
        clearFootnotes: Boolean,
        clearInk: Boolean,
        clearNotes: Boolean,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    var clearMeta by remember { mutableStateOf(true) }
    var clearComments by remember { mutableStateOf(doc.comments.isNotEmpty()) }
    var clearBookmarks by remember { mutableStateOf(false) }
    var clearFootnotes by remember { mutableStateOf(false) }
    var clearInk by remember { mutableStateOf(false) }
    var clearNotes by remember { mutableStateOf(false) }
    val stickyCount = remember(doc.overlays) { doc.overlays.count { it.kind.name == "STICKY_NOTE" } }
    val hasMeta = doc.metadata.author.isNotBlank() || doc.metadata.subject.isNotBlank() ||
        doc.metadata.keywords.isNotBlank() || doc.metadata.company.isNotBlank()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.CleaningServices, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Inspect Document", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close") }
                }
                Text(
                    "Remove private metadata or hidden review items before sharing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                InspectCheckRow("Author & Document Properties", if (hasMeta) "Found" else "Clean", clearMeta) { clearMeta = it }
                InspectCheckRow("Comments", "${doc.comments.size} found", clearComments) { clearComments = it }
                InspectCheckRow("Bookmarks", "${doc.bookmarks.size} found", clearBookmarks) { clearBookmarks = it }
                InspectCheckRow("Footnotes & Endnotes", "${doc.footnotes.size} found", clearFootnotes) { clearFootnotes = it }
                InspectCheckRow("Handwritten Ink Strokes", "${doc.inkStrokes.size} found", clearInk) { clearInk = it }
                InspectCheckRow("Sticky Review Notes", "$stickyCount found", clearNotes) { clearNotes = it }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onClean(clearMeta, clearComments, clearBookmarks, clearFootnotes, clearInk, clearNotes)
                            onDismiss()
                        },
                    ) { Text("Remove Selected") }
                }
            }
        }
    }
}

@Composable
private fun InspectCheckRow(label: String, count: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Column(modifier = Modifier.weight(1f)) {
            Text(label, fontWeight = FontWeight.Medium)
            Text(count, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ReviewingAndAccessibilityDialog(
    doc: WordDocument,
    stats: DocumentStats,
    proofIssues: List<ProofIssue>,
    onJumpToBlock: (String) -> Unit,
    onDeleteComment: (String) -> Unit,
    onToggleResolveComment: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    val a11yFindings = remember(doc) { runAccessibilityCheck(doc) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.AccessibilityNew, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Reviewing Pane", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close") }
                }
                TabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("A11y (${a11yFindings.size})") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Comments (${doc.comments.size})") })
                    Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Proof (${proofIssues.size})") })
                }
                Spacer(Modifier.height(10.dp))
                when (tab) {
                    0 -> {
                        if (a11yFindings.isEmpty()) {
                            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text("No accessibility issues found!")
                            }
                        } else {
                            LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(a11yFindings) { f ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier.fillMaxWidth().clickable(enabled = f.blockId != null) {
                                            f.blockId?.let { onJumpToBlock(it); onDismiss() }
                                        },
                                    ) {
                                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                                            Icon(
                                                Icons.Outlined.WarningAmber,
                                                null,
                                                tint = if (f.severity == "Warning") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Column {
                                                Text(f.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                                Text(f.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        if (doc.comments.isEmpty()) {
                            Text("No comments yet.", modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(doc.comments, key = { it.id }) { c ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier.fillMaxWidth().clickable { onJumpToBlock(c.blockId); onDismiss() },
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                "${c.author}${if (c.resolved) " • Resolved" else ""}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Text(c.text, style = MaterialTheme.typography.bodyMedium)
                                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                                TextButton(onClick = { onToggleResolveComment(c.id) }) {
                                                    Text(if (c.resolved) "Reopen" else "Resolve")
                                                }
                                                TextButton(onClick = { onDeleteComment(c.id) }) { Text("Delete") }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        Text(
                            "Words: ${stats.words}  •  Readability: ${stats.readabilityScore}/100  •  Reading: ${stats.readingMinutes} min",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        if (proofIssues.isEmpty()) {
                            Text("No proofing issues detected.", modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            LazyColumn(modifier = Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(proofIssues) { issue ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.fillMaxWidth().clickable { onJumpToBlock(issue.blockId); onDismiss() },
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(issue.kind, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            Text(issue.snippet, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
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
}

@Composable
fun CombineDocumentsDialog(
    currentDocId: String,
    documents: List<DocumentEntity>,
    onCombine: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var addPageBreak by remember { mutableStateOf(true) }
    val candidates = remember(documents, currentDocId) {
        documents.filter { it.id != currentDocId && !it.isPdfMode }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 24.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.MergeType, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Combine Document", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close") }
                }
                Text(
                    "Append another saved document to the end of this one.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Insert Page Break between documents", modifier = Modifier.weight(1f))
                    Switch(checked = addPageBreak, onCheckedChange = { addPageBreak = it })
                }
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))
                if (candidates.isEmpty()) {
                    Text("No other local documents available to combine.", modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(candidates, key = { it.id }) { entity ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth().clickable { onCombine(entity.id, addPageBreak); onDismiss() },
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(entity.title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${entity.wordCount} words • ${entity.pageCount} pages", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onDismiss) { Text("Close") }
                }
            }
        }
    }
}
