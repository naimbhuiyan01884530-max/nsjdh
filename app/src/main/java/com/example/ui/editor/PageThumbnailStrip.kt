package com.example.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DocBlock
import com.example.data.model.PageBorderStyle
import com.example.data.model.PageSetup
import com.example.data.model.StationeryStyle

/**
 * Collapsible horizontal Page Thumbnail Strip showing miniature scaled sheets
 * reflecting paper color, border style, custom design dot, and line fill preview.
 */
@Composable
fun PageThumbnailStrip(
    visible: Boolean,
    pageSlices: List<PageSlice>,
    blocks: List<DocBlock>,
    setup: PageSetup,
    activePageIndex: Int,
    defaultPaperColor: Color,
    onJumpToPage: (Int) -> Unit,
    onAddBlankPage: () -> Unit,
    onOpenPageManager: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(),
        exit = shrinkVertically(),
        modifier = modifier,
    ) {
        val ratio = (setup.effHeightPt().toFloat() / setup.effWidthPt().toFloat().coerceAtLeast(1f)).coerceIn(0.65f, 1.55f)
        val thumbW = 40.dp
        val thumbH = (thumbW.value * ratio).coerceIn(38f, 62f).dp

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    itemsIndexed(items = pageSlices, key = { _, p -> "thumb_${p.pageIndex}" }) { _, slice ->
                        val pIdx = slice.pageIndex
                        val isActive = pIdx == activePageIndex
                        val pSetup = remember(setup, pIdx) { setup.effectiveForPage(pIdx) }
                        val paper = pSetup.pageColorArgb?.let { Color(it) } ?: defaultPaperColor
                        val hasCustom = setup.pageDesignOverrides.containsKey(pIdx)
                        val isDarkPaper = pSetup.pageColorArgb?.let {
                            (0.299 * android.graphics.Color.red(it) + 0.587 * android.graphics.Color.green(it) + 0.114 * android.graphics.Color.blue(it)) < 128
                        } ?: false
                        val lineInk = if (isDarkPaper) Color(0x66FFFFFF) else Color(0x441F242D)
                        val fillLines = remember(slice, pageSlices.size) {
                            when {
                                slice.isCoverPage -> 3
                                slice.isBlank -> 0
                                pageSlices.size > 60 -> 3
                                else -> slice.fragments.sumOf { f ->
                                    when (f) {
                                        is PageFragment.WholeBlock -> 2
                                        is PageFragment.ParagraphSlice -> ((f.endChar - f.startChar) / 80).coerceIn(1, 5)
                                    }
                                }.coerceIn(0, 6)
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onJumpToPage(pIdx) }
                                .padding(horizontal = 3.dp, vertical = 2.dp)
                                .testTag("page_thumb_${pIdx + 1}"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = thumbW, height = thumbH)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(paper)
                                    .border(
                                        width = if (isActive) 2.dp else if (pSetup.pageBorderStyle != PageBorderStyle.NONE) 1.2.dp else 0.75.dp,
                                        color = when {
                                            isActive -> MaterialTheme.colorScheme.primary
                                            pSetup.pageBorderStyle != PageBorderStyle.NONE -> Color(pSetup.pageBorderColorArgb)
                                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                        },
                                        shape = RoundedCornerShape(4.dp),
                                    )
                                    .padding(horizontal = 5.dp, vertical = 6.dp),
                            ) {
                                if (fillLines > 0) {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        repeat(fillLines) { idx ->
                                            val frac = if (idx == fillLines - 1) 0.58f else if (slice.isCoverPage && idx == 0) 0.85f else 1f
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(frac)
                                                    .height(if (slice.isCoverPage && idx == 0) 4.dp else 2.dp)
                                                    .background(lineInk, RoundedCornerShape(1.dp))
                                            )
                                        }
                                    }
                                }
                                if (hasCustom) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .align(Alignment.TopEnd)
                                            .background(MaterialTheme.colorScheme.tertiary, CircleShape)
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${pIdx + 1}",
                                fontSize = 10.sp,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Quick + Blank Page button
                    item(key = "thumb_add") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onAddBlankPage)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("thumb_add_blank_page"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = thumbW, height = thumbH)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(4.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.Add, "Add blank page", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.height(2.dp))
                            Text("New", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    // Manage pages button
                    item(key = "thumb_manage") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenPageManager)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("thumb_manage_pages"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = thumbW, height = thumbH)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(4.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.Tune, "Manage pages", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.height(2.dp))
                            Text("Manage", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
        }
    }
}

/**
 * Full Page Manager dialog: Add blank page, duplicate, reorder (move up/down),
 * jump, open per-page design, or delete pages with automatic overlay/design shifting.
 */
@Composable
fun PageManagerDialog(
    pageSlices: List<PageSlice>,
    blocks: List<DocBlock>,
    setup: PageSetup,
    activePageIndex: Int,
    onJumpToPage: (Int) -> Unit,
    onAddBlankAfter: (Int) -> Unit,
    onDuplicatePage: (Int) -> Unit,
    onMovePage: (Int, Int) -> Unit,
    onDeletePage: (Int) -> Unit,
    onEditPageDesign: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Tune, null, tint = MaterialTheme.colorScheme.primary)
                Text("Manage Pages (${pageSlices.size})")
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(items = pageSlices, key = { _, p -> "mgr_${p.pageIndex}" }) { _, slice ->
                        val pIdx = slice.pageIndex
                        val pSetup = setup.effectiveForPage(pIdx)
                        val paper = pSetup.pageColorArgb?.let { Color(it) } ?: Color.White
                        val hasCustom = setup.pageDesignOverrides.containsKey(pIdx)
                        val isActive = pIdx == activePageIndex
                        val summary = remember(slice, pageSlices.size) {
                            when {
                                slice.isCoverPage -> "Cover Page"
                                slice.isBlank -> "Blank"
                                pageSlices.size > 50 -> "${slice.fragments.size} items"
                                else -> {
                                    val words = slice.fragments.sumOf { f ->
                                        when (f) {
                                            is PageFragment.WholeBlock -> {
                                                val b = blocks.getOrNull(f.blockIndex)
                                                if (b is DocBlock.Paragraph) b.text.split(Regex("\\s+")).count { it.isNotBlank() } else 0
                                            }
                                            is PageFragment.ParagraphSlice -> {
                                                val b = blocks.getOrNull(f.blockIndex) as? DocBlock.Paragraph
                                                if (b != null) {
                                                    val s = f.startChar.coerceIn(0, b.text.length)
                                                    val e = f.endChar.coerceIn(s, b.text.length)
                                                    b.text.substring(s, e).split(Regex("\\s+")).count { it.isNotBlank() }
                                                } else 0
                                            }
                                        }
                                    }
                                    val hasOther = slice.fragments.any {
                                        it is PageFragment.WholeBlock &&
                                            blocks.getOrNull(it.blockIndex) !is DocBlock.Paragraph &&
                                            blocks.getOrNull(it.blockIndex) !is DocBlock.PageBreak
                                    }
                                    when {
                                        words > 0 && hasOther -> "$words w • Objects"
                                        words > 0 -> "$words words"
                                        hasOther -> "Media / Table"
                                        else -> "Blank"
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onJumpToPage(pIdx); onDismiss() },
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 26.dp, height = 34.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(paper)
                                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(3.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text("${pIdx + 1}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2B579A))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("Page ${pIdx + 1}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            if (hasCustom) {
                                                Text("Custom", fontSize = 10.sp, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Medium)
                                            }
                                        }
                                        Text(
                                            text = "$summary • ${pSetup.stationery.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconButton(onClick = { onEditPageDesign(pIdx); onDismiss() }) {
                                        Icon(Icons.Outlined.Palette, "Design page ${pIdx + 1}", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onAddBlankAfter(pIdx) }) {
                                        Icon(Icons.Outlined.PostAdd, "Insert blank page after ${pIdx + 1}", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDuplicatePage(pIdx) }) {
                                        Icon(Icons.Outlined.ContentCopy, "Duplicate page ${pIdx + 1}", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onMovePage(pIdx, pIdx - 1) },
                                        enabled = pIdx > 0,
                                    ) {
                                        Icon(Icons.Outlined.ArrowUpward, "Move page up", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onMovePage(pIdx, pIdx + 1) },
                                        enabled = pIdx < pageSlices.lastIndex,
                                    ) {
                                        Icon(Icons.Outlined.ArrowDownward, "Move page down", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onDeletePage(pIdx) },
                                        enabled = pageSlices.size > 1,
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            "Delete page ${pIdx + 1}",
                                            tint = if (pageSlices.size > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onAddBlankAfter(pageSlices.lastIndex) },
                    modifier = Modifier.fillMaxWidth().testTag("page_manager_add_blank"),
                ) {
                    Icon(Icons.Outlined.PostAdd, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Blank Page at End")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}
