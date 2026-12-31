package com.example.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

/**
 * Wraps any inline document block so users can move (offsetXDp, offsetYDp) and resize (scale)
 * it directly inline on the page — without needing to convert it to a floating overlay first.
 *
 * When inactive, it only applies the persisted offset and adds zero visual chrome.
 * When active, it shows a subtle Move pill (drag freely in X/Y), a corner Resize handle,
 * and a one-tap Reset button when offset or non-default scale is active.
 */
@Composable
fun InlineMovableResizableWrapper(
    isActive: Boolean,
    offsetXDp: Float,
    offsetYDp: Float,
    scaleValue: Float,
    scaleMin: Float,
    scaleMax: Float,
    onMoveChange: (dxTotalDp: Float, dyTotalDp: Float) -> Unit,
    onScaleChange: (newScale: Float) -> Unit,
    onResetTransform: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val primary = MaterialTheme.colorScheme.primary

    var liveOffsetX by remember(offsetXDp) { mutableFloatStateOf(offsetXDp) }
    var liveOffsetY by remember(offsetYDp) { mutableFloatStateOf(offsetYDp) }
    var liveScale by remember(scaleValue) { mutableFloatStateOf(scaleValue) }

    val latestOnMove by rememberUpdatedState(onMoveChange)
    val latestOnScale by rememberUpdatedState(onScaleChange)
    val latestScaleMin by rememberUpdatedState(scaleMin)
    val latestScaleMax by rememberUpdatedState(scaleMax)

    val offsetPxX = with(density) { liveOffsetX.dp.toPx() }.roundToInt()
    val offsetPxY = with(density) { liveOffsetY.dp.toPx() }.roundToInt()

    val hasMovedOrScaled = kotlin.math.abs(liveOffsetX) > 0.5f || kotlin.math.abs(liveOffsetY) > 0.5f

    Box(
        modifier = modifier
            .zIndex(if (isActive) 8f else 0f)
            .offset { IntOffset(offsetPxX, offsetPxY) },
    ) {
        content()

        if (isActive) {
            // Top-start floating Move handle chip (drag in any direction without fighting page scroll)
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(y = (-24).dp)
                    .shadow(3.dp, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(primary)
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val dxDp = with(density) { dragAmount.x.toDp().value }
                                val dyDp = with(density) { dragAmount.y.toDp().value }
                                liveOffsetX = (liveOffsetX + dxDp).coerceIn(-180f, 180f)
                                liveOffsetY = (liveOffsetY + dyDp).coerceIn(-240f, 240f)
                                latestOnMove(liveOffsetX, liveOffsetY)
                            },
                        )
                    }
                    .padding(horizontal = 7.dp, vertical = 3.dp)
                    .testTag("inline_move_handle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DragIndicator,
                    contentDescription = "Drag to move",
                    tint = Color.White,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = "Move",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
            }

            // Optional Reset button if offset has been moved
            if (hasMovedOrScaled && onResetTransform != null) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(y = (-24).dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .clickable {
                            liveOffsetX = 0f
                            liveOffsetY = 0f
                            onResetTransform()
                        }
                        .testTag("inline_reset_handle"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Reset position",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }

            // Bottom-end corner Resize handle
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 6.dp, y = 6.dp)
                    .size(24.dp)
                    .shadow(3.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, primary, CircleShape)
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val deltaDp = with(density) { (dragAmount.x + dragAmount.y * 0.65f).toDp().value }
                                val sensitivity = if (latestScaleMax <= 1.2f) 0.0038f else 0.0055f
                                liveScale = (liveScale + deltaDp * sensitivity).coerceIn(latestScaleMin, latestScaleMax)
                                latestOnScale(liveScale)
                            },
                        )
                    }
                    .testTag("inline_resize_handle"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.OpenInFull,
                    contentDescription = "Drag to resize",
                    tint = primary,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
}
