package com.example.ui.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.CropPortrait
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EditorViewMode
import com.example.ui.i18n.LocalUiStrings

/**
 * Extracted floating bottom pill bar (Undo/Redo, Page Counter, Add Page at End, Delete Current Page,
 * Type Anywhere, Single/Continuous Page Mode, Equation Mode, Zoom).
 * Keeping this outside EditorScreen prevents JVM MethodTooLargeException.
 */
@Composable
fun EditorFloatingPill(
    curPage: Int,
    totalPages: Int,
    canUndo: Boolean,
    canRedo: Boolean,
    freeTextMode: Boolean,
    singlePageMode: Boolean,
    showSingleToggle: Boolean,
    equationModeEnabled: Boolean,
    zoomPercent: Float,
    pageHighlighted: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onOpenJumpDialog: () -> Unit,
    onAddPageAtEnd: () -> Unit,
    onDeleteCurrentPage: () -> Unit,
    onToggleFreeText: () -> Unit,
    onToggleSinglePage: () -> Unit,
    onToggleEquationMode: () -> Unit,
    onCycleZoom: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalUiStrings.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 3.dp,
        shadowElevation = 2.dp,
        modifier = modifier.padding(bottom = 4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
        ) {
            IconButton(onClick = onUndo, enabled = canUndo) {
                Icon(Icons.AutoMirrored.Outlined.Undo, s.undo, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onRedo, enabled = canRedo) {
                Icon(Icons.AutoMirrored.Outlined.Redo, s.redo, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onPrevPage, enabled = curPage > 1) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Prev page", modifier = Modifier.size(18.dp))
            }
            Text(
                text = "$curPage/$totalPages",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                color = if (pageHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenJumpDialog)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("floating_page_counter"),
            )
            IconButton(onClick = onNextPage, enabled = curPage < totalPages) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Next page", modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = onAddPageAtEnd,
                modifier = Modifier.testTag("floating_add_page_btn"),
            ) {
                Icon(Icons.Outlined.NoteAdd, "Add Blank Page at End", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = onDeleteCurrentPage,
                enabled = totalPages > 1,
                modifier = Modifier.testTag("floating_delete_page_btn"),
            ) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    "Delete Current Page",
                    tint = if (totalPages > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(
                onClick = onToggleFreeText,
                modifier = Modifier.testTag("floating_free_text_btn"),
            ) {
                Icon(
                    Icons.Outlined.Title,
                    "Type anywhere",
                    tint = if (freeTextMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (showSingleToggle) {
                IconButton(
                    onClick = onToggleSinglePage,
                    modifier = Modifier.testTag("toggle_single_page_mode"),
                ) {
                    Icon(
                        imageVector = if (singlePageMode) Icons.Outlined.CropPortrait else Icons.Outlined.FilterNone,
                        contentDescription = if (singlePageMode) "Single page mode" else "Continuous mode",
                        tint = if (singlePageMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
            TextButton(onClick = onToggleEquationMode) {
                Text(
                    text = "∑",
                    fontSize = 14.sp,
                    maxLines = 1,
                    softWrap = false,
                    fontWeight = if (equationModeEnabled) FontWeight.Bold else FontWeight.Medium,
                    color = if (equationModeEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onCycleZoom) {
                Text(
                    text = "${(zoomPercent * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
