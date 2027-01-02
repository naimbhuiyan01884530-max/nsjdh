package com.example.ui.editor

import android.content.Context
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed as pointerIsCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed as pointerIsMetaPressed
import androidx.compose.ui.input.pointer.pointerInput
import com.example.data.model.DocAlign

/**
 * Extracted hardware keyboard & shortcut handler for desktop / Chromebook / tablet keyboards.
 * Keeping this outside EditorScreen keeps EditorScreen bytecode well below the JVM 64KB limit.
 */
fun Modifier.hardwareEditorShortcuts(
    viewModel: EditorViewModel,
    context: Context,
    selectedOverlayId: String?,
    zoomPercent: Float,
    onOpenGoTo: () -> Unit,
    onInsertPageBreak: () -> Unit,
    onAddBlankPageEnd: () -> Unit,
    onEscape: () -> Unit,
): Modifier = onPreviewKeyEvent { ev ->
    if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

    val mod = ev.isCtrlPressed || ev.isMetaPressed
    val shift = ev.isShiftPressed
    val alt = ev.isAltPressed

    // Non-modifier global actions
    if (!mod && !alt) {
        when (ev.key) {
            Key.Escape -> {
                onEscape()
                return@onPreviewKeyEvent true
            }
            Key.Delete, Key.Backspace -> {
                if (selectedOverlayId != null) {
                    viewModel.deleteOverlay(selectedOverlayId)
                    return@onPreviewKeyEvent true
                }
                return@onPreviewKeyEvent false
            }
            else -> return@onPreviewKeyEvent false
        }
    }

    if (!mod) return@onPreviewKeyEvent false

    when (ev.key) {
        Key.B -> { viewModel.toggleBold(); true }
        Key.I -> { viewModel.toggleItalic(); true }
        Key.U -> { viewModel.toggleUnderline(); true }
        Key.Z -> {
            if (shift) viewModel.redo() else viewModel.undo()
            true
        }
        Key.Y -> { viewModel.redo(); true }
        Key.S -> { viewModel.saveNow(); true }
        Key.F -> { viewModel.setFindBarVisible(true); true }
        Key.A -> { viewModel.selectAllInActiveParagraph(); true }
        Key.P -> { viewModel.printCurrentDocument(context); true }
        Key.G -> { onOpenGoTo(); true }
        Key.L -> { viewModel.setAlignment(DocAlign.LEFT); true }
        Key.E -> { viewModel.setAlignment(DocAlign.CENTER); true }
        Key.R -> { viewModel.setAlignment(DocAlign.RIGHT); true }
        Key.J -> { viewModel.setAlignment(DocAlign.JUSTIFY); true }
        Key.N -> {
            if (shift) { onAddBlankPageEnd(); true } else false
        }
        Key.Enter -> { onInsertPageBreak(); true }
        Key.Equals, Key.NumPadAdd -> {
            viewModel.setZoom((zoomPercent + 0.1f).coerceIn(0.5f, 2.0f))
            true
        }
        Key.Minus, Key.NumPadSubtract -> {
            viewModel.setZoom((zoomPercent - 0.1f).coerceIn(0.5f, 2.0f))
            true
        }
        Key.Zero, Key.NumPad0 -> {
            viewModel.setZoom(1f)
            true
        }
        else -> false
    }
}

/**
 * Smooth hardware mouse-wheel zoom when Ctrl/Cmd is held (does not interfere with normal scrolling).
 */
fun Modifier.ctrlScrollZoom(
    currentZoom: () -> Float,
    onZoomChange: (Float) -> Unit,
): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            if (event.type == PointerEventType.Scroll) {
                val mods = event.keyboardModifiers
                if (mods.pointerIsCtrlPressed || mods.pointerIsMetaPressed) {
                    val dy = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                    if (dy != 0f) {
                        val step = if (dy < 0f) 0.1f else -0.1f
                        onZoomChange((currentZoom() + step).coerceIn(0.4f, 2.5f))
                        event.changes.forEach { it.consume() }
                    }
                }
            }
        }
    }
}
