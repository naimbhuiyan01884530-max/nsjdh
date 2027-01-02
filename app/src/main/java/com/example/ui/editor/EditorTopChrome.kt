package com.example.ui.editor

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.CropPortrait
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Preview
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EditorToolMode
import com.example.data.model.EditorViewMode
import com.example.ui.i18n.LocalUiStrings

/**
 * Extracted top chrome bar and overflow menu for EditorScreen.
 * Keeping this in its own compilation unit keeps EditorScreenKt.EditorScreen well below the JVM 64KB limit.
 */
@Composable
fun EditorTopChromeRow(
    title: String,
    subtitle: String,
    pomodoroRunning: Boolean,
    pomodoroSecondsLeft: Int,
    toolMode: EditorToolMode,
    viewMode: EditorViewMode,
    isPdfMode: Boolean,
    singlePageMode: Boolean,
    showThumbnailStrip: Boolean,
    unifiedTotalPages: Int,
    canUndo: Boolean,
    canRedo: Boolean,
    isSpeaking: Boolean,
    showOverflowMenu: Boolean,
    onOverflowMenuChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onRenameTitle: (String) -> Unit,
    onToggleInkMode: () -> Unit,
    onOpenPreview: () -> Unit,
    onOpenCommands: () -> Unit,
    onOpenExport: () -> Unit,
    onToggleSinglePage: () -> Unit,
    onToggleThumbnailStrip: () -> Unit,
    onOpenPageManager: () -> Unit,
    onSave: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenFind: () -> Unit,
    onStartDictation: () -> Unit,
    onToggleReadAloud: () -> Unit,
    onOpenOrganizer: () -> Unit,
    onOpenPinLock: () -> Unit,
    onPrint: () -> Unit,
) {
    val s = LocalUiStrings.current
    Row(
        modifier = Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back")
        }
        Column(modifier = Modifier.weight(1f)) {
            BasicTextField(
                value = title,
                onValueChange = onRenameTitle,
                singleLine = true,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth().testTag("editor_title_input"),
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (pomodoroRunning) {
                    Text(
                        text = "%02d:%02d".format(pomodoroSecondsLeft / 60, pomodoroSecondsLeft % 60),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        IconButton(onClick = onToggleInkMode, modifier = Modifier.testTag("editor_ink_toggle")) {
            Icon(
                Icons.Outlined.Draw,
                contentDescription = s.inkMode,
                tint = if (toolMode == EditorToolMode.INK) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }
        IconButton(onClick = onOpenPreview, modifier = Modifier.testTag("editor_preview_button")) {
            Icon(Icons.Outlined.Preview, contentDescription = s.preview)
        }
        IconButton(onClick = onOpenCommands, modifier = Modifier.testTag("editor_commands_button")) {
            Icon(Icons.Outlined.Search, contentDescription = s.commands)
        }
        IconButton(onClick = onOpenExport, modifier = Modifier.testTag("editor_export_button")) {
            Icon(Icons.Outlined.Share, contentDescription = s.export)
        }
        Box {
            IconButton(onClick = { onOverflowMenuChange(true) }) { Icon(Icons.Outlined.MoreVert, "More") }
            DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { onOverflowMenuChange(false) }) {
                if (!isPdfMode && viewMode == EditorViewMode.PRINT) {
                    DropdownMenuItem(
                        text = { Text(if (singlePageMode) "Continuous Scroll View" else "Single Page View") },
                        leadingIcon = { Icon(if (singlePageMode) Icons.Outlined.FilterNone else Icons.Outlined.CropPortrait, null) },
                        onClick = { onOverflowMenuChange(false); onToggleSinglePage() },
                    )
                    DropdownMenuItem(
                        text = { Text(if (showThumbnailStrip) "Hide Pages Strip" else "Pages Strip") },
                        leadingIcon = { Icon(Icons.Outlined.ViewCarousel, null) },
                        onClick = { onOverflowMenuChange(false); onToggleThumbnailStrip() },
                    )
                    DropdownMenuItem(
                        text = { Text("Manage Pages ($unifiedTotalPages)") },
                        leadingIcon = { Icon(Icons.Outlined.Layers, null) },
                        onClick = { onOverflowMenuChange(false); onOpenPageManager() },
                    )
                } else if (isPdfMode) {
                    DropdownMenuItem(
                        text = { Text(if (singlePageMode) "Continuous Scroll View" else "Single Page View") },
                        leadingIcon = { Icon(if (singlePageMode) Icons.Outlined.FilterNone else Icons.Outlined.CropPortrait, null) },
                        onClick = { onOverflowMenuChange(false); onToggleSinglePage() },
                    )
                }
                DropdownMenuItem(text = { Text(s.save) }, leadingIcon = { Icon(Icons.Outlined.Save, null) }, onClick = { onOverflowMenuChange(false); onSave() })
                DropdownMenuItem(text = { Text(s.undo) }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Undo, null) }, enabled = canUndo, onClick = { onOverflowMenuChange(false); onUndo() })
                DropdownMenuItem(text = { Text(s.redo) }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Redo, null) }, enabled = canRedo, onClick = { onOverflowMenuChange(false); onRedo() })
                DropdownMenuItem(text = { Text(s.findReplace) }, leadingIcon = { Icon(Icons.Outlined.Search, null) }, onClick = { onOverflowMenuChange(false); onOpenFind() })
                DropdownMenuItem(text = { Text(s.dictate) }, leadingIcon = { Icon(Icons.Outlined.Mic, null) }, onClick = { onOverflowMenuChange(false); onStartDictation() })
                DropdownMenuItem(text = { Text(if (isSpeaking) s.stopAudio else s.readAloud) }, leadingIcon = { Icon(if (isSpeaking) Icons.Outlined.Stop else Icons.Outlined.VolumeUp, null) }, onClick = { onOverflowMenuChange(false); onToggleReadAloud() })
                if (isPdfMode) DropdownMenuItem(text = { Text(s.pageOrganizer) }, leadingIcon = { Icon(Icons.Outlined.ViewColumn, null) }, onClick = { onOverflowMenuChange(false); onOpenOrganizer() })
                DropdownMenuItem(text = { Text(s.lock) }, leadingIcon = { Icon(Icons.Outlined.Lock, null) }, onClick = { onOverflowMenuChange(false); onOpenPinLock() })
                DropdownMenuItem(text = { Text(s.print) }, onClick = { onOverflowMenuChange(false); onPrint() })
            }
        }
    }
}
