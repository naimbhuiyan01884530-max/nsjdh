package com.example.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.FlipToFront
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Opacity
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Rotate90DegreesCw
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.OverlayKind
import com.example.data.model.PageOverlayItem
import com.example.ui.i18n.LocalUiStrings
import kotlin.math.roundToInt

private val OverlaySwatches = listOf(
    0xFF2B579A.toInt(),
    0xFF1F242D.toInt(),
    0xFF9E3B3B.toInt(),
    0xFF2E6B47.toInt(),
    0xFFE67E22.toInt(),
    0xFF7B4DA0.toInt(),
    0xFFF2C94C.toInt(),
    0xFFFFFFFF.toInt(),
)

/**
 * Floating contextual mini-toolbar shown directly above the ribbon when an overlay is selected.
 * Includes Duplicate, Lock, Bring Forward / Send Back, Opacity, Color/Stroke, Flip H/V,
 * Aspect Lock, Reset Rotation, Center, Nudge D-Pad arrows, Edit Text, and Delete.
 */
@Composable
fun OverlayActionMiniBar(
    item: PageOverlayItem,
    onUpdate: (PageOverlayItem) -> Unit,
    onDuplicate: () -> Unit,
    onBringForward: () -> Unit,
    onSendBack: () -> Unit,
    onCenter: () -> Unit,
    onNudge: (dx: Float, dy: Float) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
    onCrop: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val s = LocalUiStrings.current
    var showOpacityColor by remember(item.id) { mutableStateOf(false) }
    var showNudge by remember(item.id) { mutableStateOf(false) }
    var showTextEditor by remember(item.id) { mutableStateOf(false) }

    val hasEditableText = item.kind in setOf(
        OverlayKind.TEXT_BOX, OverlayKind.STICKY_NOTE, OverlayKind.CALLOUT, OverlayKind.STAMP
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Primary compact scrollable actions row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.padding(horizontal = 4.dp),
                ) {
                    Text(
                        text = "${item.kind.label} • ${item.rotationDeg.roundToInt()}°",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                if (hasEditableText) {
                    MiniBarButton(Icons.Outlined.Edit, s.edit) { showTextEditor = true }
                }
                if (item.kind == OverlayKind.IMAGE && item.fileName != null && onCrop != null) {
                    MiniBarButton(Icons.Outlined.Crop, "Crop", onClick = onCrop)
                }
                MiniBarButton(Icons.Outlined.ContentCopy, s.duplicate, onClick = onDuplicate)
                MiniBarButton(
                    icon = if (item.locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                    desc = if (item.locked) s.unlock else s.lock,
                    active = item.locked,
                    onClick = { onUpdate(item.copy(locked = !item.locked)) },
                )
                MiniBarButton(Icons.Outlined.FlipToFront, "Front", onClick = onBringForward)
                MiniBarButton(Icons.Outlined.FlipToBack, "Back", onClick = onSendBack)
                MiniBarButton(Icons.Outlined.Opacity, "Opacity/Color", active = showOpacityColor) {
                    showOpacityColor = !showOpacityColor
                    if (showOpacityColor) showNudge = false
                }
                MiniBarButton(Icons.Outlined.Tune, "Nudge", active = showNudge) {
                    showNudge = !showNudge
                    if (showNudge) showOpacityColor = false
                }
                MiniBarButton(Icons.Outlined.CenterFocusWeak, "Center", onClick = onCenter)
                MiniBarButton(Icons.Outlined.Rotate90DegreesCw, "Reset 0°", onClick = { onUpdate(item.copy(rotationDeg = (item.rotationDeg + 90f) % 360f)) })
                MiniBarButton(Icons.Outlined.Flip, "Flip H", active = item.flipH) { onUpdate(item.copy(flipH = !item.flipH)) }
                MiniBarButton(Icons.Outlined.AspectRatio, "Aspect lock", active = item.aspectLocked) { onUpdate(item.copy(aspectLocked = !item.aspectLocked)) }
                MiniBarButton(Icons.Outlined.DeleteOutline, s.delete, tint = MaterialTheme.colorScheme.error, onClick = onDelete)
                MiniBarButton(Icons.Outlined.Close, s.close, onClick = onClose)
            }

            // Expandable Opacity + Stroke/Fill Color panel
            AnimatedVisibility(
                visible = showOpacityColor,
                enter = expandVertically(spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(thickness = 0.6.dp)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Opacity, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${(item.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(34.dp))
                        Slider(
                            value = item.opacity,
                            onValueChange = { onUpdate(item.copy(opacity = it)) },
                            valueRange = 0.1f..1f,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Palette, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        OverlaySwatches.forEach { argb ->
                            val selected = item.strokeArgb == argb
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(if (selected) 2.5.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                                    .clickable { onUpdate(item.copy(strokeArgb = argb, textColorArgb = argb)) },
                            )
                        }
                        if (item.kind != OverlayKind.SIGNATURE && item.kind != OverlayKind.IMAGE && item.kind != OverlayKind.REDACTION) {
                            Spacer(Modifier.width(4.dp))
                            Text("Fill:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                    .clickable { onUpdate(item.copy(fillArgb = 0x00000000)) },
                                contentAlignment = Alignment.Center,
                            ) { Text("×", fontSize = 12.sp) }
                            OverlaySwatches.take(5).forEach { argb ->
                                val tintFill = Color(argb).copy(alpha = 0.25f)
                                val argbFill = android.graphics.Color.argb(64, android.graphics.Color.red(argb), android.graphics.Color.green(argb), android.graphics.Color.blue(argb))
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(tintFill)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                        .clickable { onUpdate(item.copy(fillArgb = argbFill)) },
                                )
                            }
                        }
                    }
                }
            }

            // Expandable Fine Nudge D-Pad + Rotation Reset
            AnimatedVisibility(
                visible = showNudge,
                enter = expandVertically(spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onNudge(-0.008f, 0f) }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Nudge left") }
                        IconButton(onClick = { onNudge(0f, -0.008f) }) { Icon(Icons.Outlined.KeyboardArrowUp, "Nudge up") }
                        IconButton(onClick = { onNudge(0f, 0.008f) }) { Icon(Icons.Outlined.KeyboardArrowDown, "Nudge down") }
                        IconButton(onClick = { onNudge(0.008f, 0f) }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Nudge right") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { onUpdate(item.copy(rotationDeg = 0f)) }) { Text("0°") }
                        TextButton(onClick = { onUpdate(item.copy(flipV = !item.flipV)) }) { Text("Flip V") }
                    }
                }
            }
        }
    }

    if (showTextEditor) {
        var draft by remember(item.id) { mutableStateOf(item.text) }
        AlertDialog(
            onDismissRequest = { showTextEditor = false },
            title = { Text(item.kind.label) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 5,
                )
            },
            confirmButton = {
                Button(onClick = {
                    onUpdate(item.copy(text = draft))
                    showTextEditor = false
                }) { Text(s.save) }
            },
            dismissButton = {
                TextButton(onClick = { showTextEditor = false }) { Text(s.cancel) }
            },
        )
    }
}

@Composable
private fun MiniBarButton(
    icon: ImageVector,
    desc: String,
    active: Boolean = false,
    tint: Color? = null,
    onClick: () -> Unit,
) {
    val bg = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val iconTint = tint ?: if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    IconButton(
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 1.dp).clip(RoundedCornerShape(8.dp)).background(bg),
    ) {
        Icon(icon, contentDescription = desc, tint = iconTint, modifier = Modifier.size(19.dp))
    }
}

@Composable
fun OverlayLayersDialog(
    overlays: List<PageOverlayItem>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onToggleLock: (PageOverlayItem) -> Unit,
    onBringForward: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalUiStrings.current
    val sorted = remember(overlays) { overlays.sortedByDescending { it.zIndex } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Layers, null, tint = MaterialTheme.colorScheme.primary)
                Text("Layers (${sorted.size})")
            }
        },
        text = {
            if (sorted.isEmpty()) {
                Text("No floating items yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    sorted.forEach { o ->
                        val isSel = o.id == selectedId
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth().clickable { onSelect(o.id); onDismiss() },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        o.text.takeIf { it.isNotBlank() }?.take(18) ?: o.kind.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                    )
                                    Text(
                                        "p.${o.pageIndex + 1} • ${o.rotationDeg.roundToInt()}° • ${(o.opacity * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onBringForward(o.id) }) {
                                    Icon(Icons.Outlined.FlipToFront, "Front", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onToggleLock(o) }) {
                                    Icon(if (o.locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen, "Lock", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDelete(o.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } },
    )
}
