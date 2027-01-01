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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.outlined.BorderOuter
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.PhotoSizeSelectLarge
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.WrapText
import androidx.compose.material3.FilterChip
import com.example.data.model.ArrowHeadStyle
import com.example.data.model.DocAlign
import com.example.data.model.DocBlock
import com.example.data.model.EquationAlign
import com.example.data.model.EquationBoxStyle
import com.example.data.model.ImageFilterMode
import com.example.data.model.ImageFrameStyle
import com.example.data.model.OverlayKind
import com.example.data.model.OverlayMaskShape
import com.example.data.model.PageOverlayItem
import com.example.data.model.StrokeDashStyle
import com.example.ui.i18n.LocalUiStrings
import kotlin.math.abs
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
    onEditEquationOverlay: (() -> Unit)? = null,
    onPinEquationToFlow: (() -> Unit)? = null,
    onAutoFitEquation: (() -> Unit)? = null,
    onAlignToPage: ((String) -> Unit)? = null,
    hasCopiedOverlayStyle: Boolean = false,
    onCopyStyle: (() -> Unit)? = null,
    onPasteStyle: (() -> Unit)? = null,
    onOpenStrokePalette: (() -> Unit)? = null,
    onOpenFillPalette: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val s = LocalUiStrings.current
    var showTextEditor by remember(item.id) { mutableStateOf(false) }

    val hasEditableText = item.kind in setOf(
        OverlayKind.TEXT_BOX, OverlayKind.STICKY_NOTE, OverlayKind.CALLOUT, OverlayKind.STAMP, OverlayKind.WORDART, OverlayKind.STICKER, OverlayKind.EQUATION
    )
    val supportsColors = item.kind != OverlayKind.SIGNATURE && item.kind != OverlayKind.IMAGE && item.kind != OverlayKind.REDACTION

    Surface(
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 268.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Header row: Item badge, quick rotation controls, done/close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "${item.kind.label} • ${item.rotationDeg.roundToInt()}°",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    if (item.locked) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0x22E07A5F),
                        ) {
                            Text(
                                text = s.lock,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFC4523A),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onUpdate(item.copy(rotationDeg = 0f)) }) { Text("0°", fontSize = 12.sp) }
                    IconButton(onClick = { onUpdate(item.copy(rotationDeg = (item.rotationDeg + 90f) % 360f)) }) {
                        Icon(Icons.Outlined.Rotate90DegreesCw, "Rotate 90°", modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("overlay_panel_close")) {
                        Icon(Icons.Outlined.Close, s.close, modifier = Modifier.size(20.dp))
                    }
                }
            }

            // Primary actions row (never clipped — evenly weighted & labeled)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (item.kind == OverlayKind.IMAGE && item.fileName != null && onCrop != null) {
                    LabeledOverlayChip(Icons.Outlined.Crop, "Crop", modifier = Modifier.weight(1f), onClick = onCrop)
                }
                if (item.kind == OverlayKind.EQUATION && onAutoFitEquation != null) {
                    LabeledOverlayChip(Icons.Outlined.AutoFixHigh, "Auto-Fit", modifier = Modifier.weight(1f), onClick = onAutoFitEquation)
                }
                if (item.kind == OverlayKind.EQUATION && onPinEquationToFlow != null) {
                    LabeledOverlayChip(Icons.Outlined.PushPin, "Pin", modifier = Modifier.weight(1f), onClick = onPinEquationToFlow)
                }
                if (hasEditableText) {
                    LabeledOverlayChip(Icons.Outlined.Edit, s.edit, modifier = Modifier.weight(1f)) {
                        if (item.kind == OverlayKind.EQUATION && onEditEquationOverlay != null) onEditEquationOverlay()
                        else showTextEditor = true
                    }
                }
                LabeledOverlayChip(Icons.Outlined.ContentCopy, "Copy", modifier = Modifier.weight(1f), onClick = onDuplicate)
                LabeledOverlayChip(Icons.Outlined.FlipToFront, "Front", modifier = Modifier.weight(1f), onClick = onBringForward)
                LabeledOverlayChip(Icons.Outlined.FlipToBack, "Back", modifier = Modifier.weight(1f), onClick = onSendBack)
                LabeledOverlayChip(Icons.Outlined.CenterFocusWeak, "Center", modifier = Modifier.weight(1f), onClick = onCenter)
                LabeledOverlayChip(
                    icon = Icons.Outlined.DeleteOutline,
                    label = s.delete,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                    onClick = onDelete,
                )
            }

            // Secondary actions row: Lock, Flip H, Flip V, Aspect Lock, Format Painter + Fine Nudge D-Pad
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiniBarButton(
                    icon = if (item.locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                    desc = if (item.locked) s.unlock else s.lock,
                    active = item.locked,
                    onClick = { onUpdate(item.copy(locked = !item.locked)) },
                )
                MiniBarButton(Icons.Outlined.Flip, "Flip H", active = item.flipH) { onUpdate(item.copy(flipH = !item.flipH)) }
                TextButton(onClick = { onUpdate(item.copy(flipV = !item.flipV)) }) {
                    Text(
                        "Flip V",
                        fontSize = 11.5.sp,
                        fontWeight = if (item.flipV) FontWeight.Bold else FontWeight.Medium,
                        color = if (item.flipV) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
                MiniBarButton(Icons.Outlined.AspectRatio, "Aspect lock", active = item.aspectLocked) {
                    onUpdate(item.copy(aspectLocked = !item.aspectLocked))
                }
                if (onCopyStyle != null) {
                    MiniBarButton(Icons.Outlined.FormatPaint, "Copy style", active = false, onClick = onCopyStyle)
                }
                if (hasCopiedOverlayStyle && onPasteStyle != null) {
                    FilterChip(selected = true, onClick = onPasteStyle, label = { Text("Paste Style", fontSize = 10.sp) })
                }
                IconButton(onClick = { onNudge(-0.01f, 0f) }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Nudge left", modifier = Modifier.size(19.dp)) }
                IconButton(onClick = { onNudge(0f, -0.01f) }) { Icon(Icons.Outlined.KeyboardArrowUp, "Nudge up", modifier = Modifier.size(19.dp)) }
                IconButton(onClick = { onNudge(0f, 0.01f) }) { Icon(Icons.Outlined.KeyboardArrowDown, "Nudge down", modifier = Modifier.size(19.dp)) }
                IconButton(onClick = { onNudge(0.01f, 0f) }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Nudge right", modifier = Modifier.size(19.dp)) }
            }

            // 6-way Page Align bar
            if (onAlignToPage != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Align:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf("LEFT" to "Left", "HCENTER" to "H-Ctr", "RIGHT" to "Right", "TOP" to "Top", "VCENTER" to "V-Ctr", "BOTTOM" to "Bottom").forEach { (key, lbl) ->
                        FilterChip(selected = false, onClick = { onAlignToPage(key) }, label = { Text(lbl, fontSize = 10.5.sp) })
                    }
                }
            }

            HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // Overall Opacity Slider
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Opacity, "Opacity", modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${(item.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(36.dp))
                Slider(
                    value = item.opacity,
                    onValueChange = { onUpdate(item.copy(opacity = it)) },
                    valueRange = 0.05f..1f,
                    modifier = Modifier.weight(1f),
                )
            }

            // Universal Thickness (5 presets + continuous slider)
            if (item.kind != OverlayKind.IMAGE && item.kind != OverlayKind.SIGNATURE) {
                ThicknessControlRow(
                    label = "Stroke:",
                    value = item.strokeWidthDp,
                    valueRange = 0f..14f,
                    presets = listOf(0.5f, 1.5f, 3f, 6f, 10f),
                    unitSuffix = "dp",
                    onValueChange = { onUpdate(item.copy(strokeWidthDp = it)) },
                )
            }

            // Dash style + Shadow + Arrowheads + Masks
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = item.hasShadow,
                    onClick = { onUpdate(item.copy(hasShadow = !item.hasShadow)) },
                    label = { Text("Shadow", fontSize = 11.sp) },
                )
                if (item.kind == OverlayKind.EQUATION) {
                    FilterChip(
                        selected = item.tightFit,
                        onClick = { onUpdate(item.copy(tightFit = !item.tightFit)) },
                        label = { Text("Tight Fit", fontSize = 11.sp) },
                    )
                    com.example.data.model.EquationVariant.entries.forEach { v ->
                        FilterChip(
                            selected = item.equationVariant == v,
                            onClick = {
                                val nextFill = if (v.isDarkDefault && (item.fillArgb ushr 24) == 0) 0xFF101319.toInt() else item.fillArgb
                                val nextInk = if (v.isDarkDefault) 0xFFF3F6FB.toInt() else item.textColorArgb
                                onUpdate(item.copy(equationVariant = v, fillArgb = nextFill, textColorArgb = nextInk))
                            },
                            label = { Text(v.label, fontSize = 10.5.sp, maxLines = 1) },
                        )
                    }
                }
                if (item.kind != OverlayKind.IMAGE && item.kind != OverlayKind.SIGNATURE && item.kind != OverlayKind.WORDART) {
                    StrokeDashStyle.entries.forEach { ds ->
                        FilterChip(
                            selected = item.dashStyle == ds,
                            onClick = { onUpdate(item.copy(dashStyle = ds)) },
                            label = { Text(ds.label, fontSize = 11.sp) },
                        )
                    }
                }
                if (item.kind == OverlayKind.ARROW) {
                    ArrowHeadStyle.entries.forEach { aStyle ->
                        FilterChip(
                            selected = item.arrowStyle == aStyle,
                            onClick = { onUpdate(item.copy(arrowStyle = aStyle)) },
                            label = { Text(aStyle.label, fontSize = 11.sp) },
                        )
                    }
                }
            }

            // Clip Mask chips for photos, signatures, rectangles, and rounded rects
            if (item.kind in setOf(OverlayKind.IMAGE, OverlayKind.SIGNATURE, OverlayKind.RECT, OverlayKind.ROUNDED_RECT)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Mask:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OverlayMaskShape.entries.forEach { m ->
                        FilterChip(
                            selected = item.maskShape == m,
                            onClick = { onUpdate(item.copy(maskShape = m)) },
                            label = { Text(m.label, fontSize = 11.sp) },
                        )
                    }
                }
            }

            // Corner radius slider for box-like shapes
            if (item.kind in setOf(OverlayKind.RECT, OverlayKind.ROUNDED_RECT, OverlayKind.TEXT_BOX, OverlayKind.STICKY_NOTE, OverlayKind.CALLOUT, OverlayKind.EQUATION, OverlayKind.IMAGE)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Corner", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${item.cornerRadiusDp.roundToInt()}dp", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(34.dp))
                    Slider(
                        value = item.cornerRadiusDp,
                        onValueChange = { onUpdate(item.copy(cornerRadiusDp = it)) },
                        valueRange = 0f..32f,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Stroke / Fill Color Swatches + Full Palette Picker + Independent 0%-100% Fill Opacity
            if (supportsColors) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Palette, "Color", modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (onOpenStrokePalette != null) {
                        FilterChip(
                            selected = false,
                            onClick = onOpenStrokePalette,
                            label = { Text("Stroke", fontSize = 11.sp) },
                        )
                    }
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
                    Spacer(Modifier.width(4.dp))
                    if (onOpenFillPalette != null) {
                        FilterChip(
                            selected = false,
                            onClick = onOpenFillPalette,
                            label = { Text("Fill Color", fontSize = 11.sp) },
                        )
                    }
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
                    OverlaySwatches.forEach { argb ->
                        // Default to 100% SOLID fill (alpha = 255) — user controls exact transparency via Fill Opacity slider below!
                        val solidFill = android.graphics.Color.argb(255, android.graphics.Color.red(argb), android.graphics.Color.green(argb), android.graphics.Color.blue(argb))
                        val isSel = item.fillArgb == solidFill
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(solidFill))
                                .border(if (isSel) 2.5.dp else 1.dp, if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable { onUpdate(item.copy(fillArgb = solidFill)) },
                        )
                    }
                }
                FillOpacityControlRow(
                    fillArgb = item.fillArgb,
                    onFillArgbChange = { newFill -> onUpdate(item.copy(fillArgb = newFill)) },
                )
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
private fun LabeledOverlayChip(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    onClick: () -> Unit,
) {
    val c = tint ?: MaterialTheme.colorScheme.onSurface
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(icon, contentDescription = label, tint = c, modifier = Modifier.size(18.dp))
            Text(label, fontSize = 10.sp, color = c, maxLines = 1)
        }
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

/**
 * Docked, non-clipped bottom editing panel for a selected inline DocBlock.Image.
 * Keeps all photo controls outside the fixed-height page canvas so pagination never jumps
 * and chips/sliders never overlap or clip on any zoom level or page position.
 */
@Composable
fun InlineImageActionPanel(
    block: DocBlock.Image,
    onWidthChange: (Float) -> Unit,
    onCaptionChange: (String) -> Unit,
    onAlignChange: (DocAlign) -> Unit,
    onFilterChange: (ImageFilterMode) -> Unit,
    onRotate90: () -> Unit,
    onToggleBorder: () -> Unit,
    onFrameStyleChange: (ImageFrameStyle) -> Unit,
    onToggleAutoFigure: () -> Unit,
    onFloatAsOverlay: () -> Unit,
    onCrop: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
    onMaskChange: ((OverlayMaskShape) -> Unit)? = null,
    onResetOffset: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val s = LocalUiStrings.current
    Surface(
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(
                0.8.dp,
                MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 290.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "Photo • ${(block.widthFraction * 100).roundToInt()}% • ${block.rotationDeg}°",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onRotate90) {
                        Icon(Icons.Outlined.Rotate90DegreesCw, "Rotate 90°", modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = onToggleBorder) {
                        Icon(
                            Icons.Outlined.BorderOuter,
                            "Border",
                            tint = if (block.hasBorder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("inline_image_panel_close")) {
                        Icon(Icons.Outlined.Close, s.close, modifier = Modifier.size(20.dp))
                    }
                }
            }

            // Primary actions row (labeled, evenly weighted, never clipped)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LabeledOverlayChip(
                    icon = Icons.AutoMirrored.Outlined.FormatAlignLeft,
                    label = "Left",
                    tint = if (block.align == DocAlign.LEFT) MaterialTheme.colorScheme.primary else null,
                    modifier = Modifier.weight(1f),
                    onClick = { onAlignChange(DocAlign.LEFT) },
                )
                LabeledOverlayChip(
                    icon = Icons.Outlined.FormatAlignCenter,
                    label = "Center",
                    tint = if (block.align == DocAlign.CENTER) MaterialTheme.colorScheme.primary else null,
                    modifier = Modifier.weight(1f),
                    onClick = { onAlignChange(DocAlign.CENTER) },
                )
                LabeledOverlayChip(
                    icon = Icons.AutoMirrored.Outlined.FormatAlignRight,
                    label = "Right",
                    tint = if (block.align == DocAlign.RIGHT) MaterialTheme.colorScheme.primary else null,
                    modifier = Modifier.weight(1f),
                    onClick = { onAlignChange(DocAlign.RIGHT) },
                )
                LabeledOverlayChip(Icons.Outlined.Crop, "Crop", modifier = Modifier.weight(1f), onClick = onCrop)
                LabeledOverlayChip(Icons.Outlined.OpenInFull, "Float", modifier = Modifier.weight(1f), onClick = onFloatAsOverlay)
                LabeledOverlayChip(
                    icon = Icons.Outlined.DeleteOutline,
                    label = s.delete,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                    onClick = onDelete,
                )
            }

            // Width slider cleanly on its own row
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.PhotoSizeSelectLarge, "Size", modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${(block.widthFraction * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.width(36.dp),
                )
                Slider(
                    value = block.widthFraction,
                    onValueChange = onWidthChange,
                    valueRange = 0.25f..1.0f,
                    modifier = Modifier.weight(1f),
                )
            }

            // Filters row
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ImageFilterMode.entries.forEach { mode ->
                    FilterChip(
                        selected = block.filterMode == mode,
                        onClick = { onFilterChange(mode) },
                        label = { Text(mode.label, fontSize = 11.sp, maxLines = 1) },
                    )
                }
            }

            // Frames & Figure # row
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ImageFrameStyle.entries.forEach { fs ->
                    FilterChip(
                        selected = block.frameStyle == fs,
                        onClick = { onFrameStyleChange(fs) },
                        label = { Text(fs.label, fontSize = 11.sp, maxLines = 1) },
                    )
                }
                FilterChip(
                    selected = block.autoFigureNumber,
                    onClick = onToggleAutoFigure,
                    label = { Text("Fig #", fontSize = 11.sp, maxLines = 1) },
                )
                if ((abs(block.offsetXDp) > 0.5f || abs(block.offsetYDp) > 0.5f) && onResetOffset != null) {
                    FilterChip(
                        selected = false,
                        onClick = onResetOffset,
                        label = { Text("Reset Pos", fontSize = 11.sp, maxLines = 1) },
                    )
                }
            }

            // Clip Mask Shape row (None, Rounded, Circle, Pill, Diamond)
            if (onMaskChange != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Mask:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OverlayMaskShape.entries.forEach { m ->
                        FilterChip(
                            selected = block.maskShape == m,
                            onClick = { onMaskChange(m) },
                            label = { Text(m.label, fontSize = 11.sp, maxLines = 1) },
                        )
                    }
                }
            }

            // Caption field
            OutlinedTextField(
                value = block.caption,
                onValueChange = onCaptionChange,
                placeholder = { Text("Add caption…", fontSize = 12.sp) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
            )
        }
    }
}

private val EquationColorSwatches: List<Pair<String, Int?>> = listOf(
    "Auto" to null,
    "Ink" to 0xFF1F242D.toInt(),
    "Navy" to 0xFF1A3A6E.toInt(),
    "Blue" to 0xFF1565C0.toInt(),
    "Crimson" to 0xFF9E2A2B.toInt(),
    "Green" to 0xFF1B5E20.toInt(),
    "Purple" to 0xFF6A1B9A.toInt(),
    "Teal" to 0xFF00695C.toInt(),
)

/**
 * Full-width non-clipped docked control panel for a selected inline Equation block.
 * Keeps the equation itself pure and borderless on the page while putting every tool within thumb reach.
 */
@Composable
fun EquationActionPanel(
    block: DocBlock.Equation,
    onUpdate: (DocBlock.Equation) -> Unit,
    onEditLatex: () -> Unit,
    onFloatOnPage: () -> Unit,
    onDuplicate: () -> Unit,
    onCopyLatex: () -> Unit,
    onCopyUnicode: () -> Unit,
    onExportPng: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
    isPinnedFormula: Boolean = false,
    onTogglePinFormula: (() -> Unit)? = null,
    onOpenInkPalette: (() -> Unit)? = null,
    onApplyStyleToAll: ((com.example.data.model.EquationVariant, EquationBoxStyle) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val s = LocalUiStrings.current
    Surface(
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .border(0.6.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 264.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Header row: Badge, Scale +/-, Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "∑ ${block.boxStyle.label} • ${(block.scale * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    IconButton(onClick = { onUpdate(block.copy(scale = (block.scale - 0.1f).coerceIn(0.35f, 3.5f))) }) {
                        Icon(Icons.Outlined.Remove, "Smaller equation", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onUpdate(block.copy(scale = (block.scale + 0.1f).coerceIn(0.35f, 3.5f))) }) {
                        Icon(Icons.Outlined.Add, "Larger equation", modifier = Modifier.size(18.dp))
                    }
                    if (onTogglePinFormula != null) {
                        IconButton(onClick = onTogglePinFormula) {
                            Icon(
                                if (isPinnedFormula) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                "Favorite formula",
                                tint = if (isPinnedFormula) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("equation_panel_close")) {
                    Icon(Icons.Outlined.Close, s.close, modifier = Modifier.size(20.dp))
                }
            }

            // Primary actions row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LabeledOverlayChip(Icons.Outlined.Edit, "Edit", modifier = Modifier.weight(1f), onClick = onEditLatex)
                LabeledOverlayChip(Icons.Outlined.OpenInFull, "Float", modifier = Modifier.weight(1f), onClick = onFloatOnPage)
                LabeledOverlayChip(Icons.Outlined.ContentCopy, "Copy", modifier = Modifier.weight(1f), onClick = onDuplicate)
                LabeledOverlayChip(Icons.Outlined.Image, "PNG", modifier = Modifier.weight(1f), onClick = onExportPng)
                LabeledOverlayChip(
                    icon = Icons.Outlined.DeleteOutline,
                    label = s.delete,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                    onClick = onDelete,
                )
            }

            // Alignment + Density + Auto-Wrap + Copy LaTeX/Unicode
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiniBarButton(
                    icon = Icons.AutoMirrored.Outlined.FormatAlignLeft,
                    desc = "Align left",
                    active = block.align == EquationAlign.LEFT,
                ) { onUpdate(block.copy(align = EquationAlign.LEFT)) }
                MiniBarButton(
                    icon = Icons.Outlined.FormatAlignCenter,
                    desc = "Align center",
                    active = block.align == EquationAlign.CENTER,
                ) { onUpdate(block.copy(align = EquationAlign.CENTER)) }
                MiniBarButton(
                    icon = Icons.AutoMirrored.Outlined.FormatAlignRight,
                    desc = "Align right",
                    active = block.align == EquationAlign.RIGHT,
                ) { onUpdate(block.copy(align = EquationAlign.RIGHT)) }
                Spacer(Modifier.width(4.dp))
                FilterChip(
                    selected = block.isCompact,
                    onClick = { onUpdate(block.copy(isCompact = !block.isCompact)) },
                    label = { Text("Compact", fontSize = 11.sp, maxLines = 1) },
                )
                FilterChip(
                    selected = block.autoWrap,
                    onClick = { onUpdate(block.copy(autoWrap = !block.autoWrap)) },
                    leadingIcon = { Icon(Icons.Outlined.WrapText, null, modifier = Modifier.size(14.dp)) },
                    label = { Text("Wrap", fontSize = 11.sp, maxLines = 1) },
                )
                TextButton(onClick = onCopyLatex) { Text("LaTeX", fontSize = 11.5.sp) }
                TextButton(onClick = onCopyUnicode) { Text("Unicode", fontSize = 11.5.sp) }
            }

            // 6 Premium Textbook Typography Variants + Apply-All
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                com.example.data.model.EquationVariant.entries.forEach { v ->
                    FilterChip(
                        selected = block.variant == v,
                        onClick = {
                            val nextBox = if (v == com.example.data.model.EquationVariant.DARK_NOTE) EquationBoxStyle.DARK_NOTE else block.boxStyle
                            val nextInk = if (nextBox == EquationBoxStyle.DARK_NOTE || v.isDarkDefault) null else block.inkColorArgb
                            onUpdate(block.copy(variant = v, boxStyle = nextBox, inkColorArgb = nextInk))
                        },
                        label = { Text(v.label, fontSize = 10.5.sp, maxLines = 1) },
                    )
                }
                if (onApplyStyleToAll != null) {
                    FilterChip(
                        selected = false,
                        onClick = { onApplyStyleToAll(block.variant, block.boxStyle) },
                        label = { Text("Apply All", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) },
                    )
                }
            }

            // Box style chips (Clean = default borderless!, Dark, Sepia, etc.) + Tight Zero-Pad
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = block.tightPadding,
                    onClick = { onUpdate(block.copy(tightPadding = !block.tightPadding)) },
                    label = { Text("Tight Fit", fontSize = 11.sp, maxLines = 1) },
                )
                EquationBoxStyle.entries.forEach { st ->
                    FilterChip(
                        selected = block.boxStyle == st,
                        onClick = {
                            val nextInk = if (st == EquationBoxStyle.DARK_NOTE || st == EquationBoxStyle.SEPIA_BOOK) null else block.inkColorArgb
                            onUpdate(block.copy(boxStyle = st, inkColorArgb = nextInk))
                        },
                        label = { Text(st.label, fontSize = 11.sp, maxLines = 1) },
                    )
                }
            }

            // Quick size presets
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("Mini" to 0.55f, "Small" to 0.78f, "100%" to 1.0f, "Large" to 1.35f, "Display" to 1.8f, "Huge" to 2.5f).forEach { (lbl, sc) ->
                    FilterChip(
                        selected = abs(block.scale - sc) < 0.06f,
                        onClick = { onUpdate(block.copy(scale = sc)) },
                        label = { Text(lbl, fontSize = 10.5.sp, maxLines = 1) },
                    )
                }
                if (abs(block.offsetXDp) > 0.5f || abs(block.offsetYDp) > 0.5f) {
                    TextButton(onClick = { onUpdate(block.copy(offsetXDp = 0f, offsetYDp = 0f)) }) {
                        Text("Reset Pos", fontSize = 11.sp)
                    }
                }
            }

            // Border / Stroke Thickness slider + presets
            ThicknessControlRow(
                label = "Border:",
                value = block.borderWidthDp,
                valueRange = 0.3f..8f,
                presets = listOf(0.5f, 1.0f, 1.8f, 3.0f, 5.0f),
                unitSuffix = "dp",
                onValueChange = { onUpdate(block.copy(borderWidthDp = it)) },
            )

            // Ink color swatches + Full Palette trigger
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onOpenInkPalette != null) {
                    FilterChip(
                        selected = false,
                        onClick = onOpenInkPalette,
                        leadingIcon = { Icon(Icons.Outlined.Palette, null, modifier = Modifier.size(14.dp)) },
                        label = { Text("Palette", fontSize = 11.sp) },
                    )
                }
                EquationColorSwatches.forEach { (name, argb) ->
                    val selected = block.inkColorArgb == argb
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(argb?.let { Color(it) } ?: MaterialTheme.colorScheme.surfaceVariant)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape,
                            )
                            .clickable { onUpdate(block.copy(inkColorArgb = argb)) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (argb == null) {
                            Text("A", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

