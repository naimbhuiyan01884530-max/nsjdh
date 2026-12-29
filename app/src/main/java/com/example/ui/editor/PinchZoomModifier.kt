package com.example.ui.editor

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs

/**
 * Two-finger pinch-to-zoom modifier that ONLY activates and consumes events
 * when 2 or more fingers are pressed. Single-finger vertical/horizontal scrolling,
 * tapping, text selection, and overlay dragging pass through completely untouched.
 */
fun Modifier.pinchZoomOnly(
    enabled: Boolean = true,
    onZoomFactor: (Float) -> Unit,
): Modifier = composed {
    val latestOnZoom by rememberUpdatedState(onZoomFactor)
    if (!enabled) {
        this
    } else {
        this.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                do {
                    val event = awaitPointerEvent()
                    val pressedCount = event.changes.count { it.pressed }
                    if (pressedCount >= 2) {
                        val zoomChange = event.calculateZoom()
                        if (abs(zoomChange - 1f) > 0.004f && zoomChange.isFinite()) {
                            latestOnZoom(zoomChange)
                            event.changes.forEach { if (it.pressed) it.consume() }
                        }
                    }
                } while (event.changes.any { it.pressed })
            }
        }
    }
}
