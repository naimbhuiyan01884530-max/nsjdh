package com.example.ui.editor

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BorderOuter
import androidx.compose.material.icons.outlined.CropPortrait
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.FlipToFront
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.FormatLineSpacing
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.ViewHeadline
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WrapText
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.DocAlign
import com.example.data.model.PageBorderStyle
import com.example.data.model.PageMarginsPreset
import com.example.data.model.PageNumberAlign
import com.example.data.model.PageNumberFormat
import com.example.data.model.PageOrientation
import com.example.data.model.PageSetup
import com.example.data.model.PageSizePreset
import com.example.data.model.StationeryStyle
import com.example.ui.theme.PagePaperColors
import kotlin.math.roundToInt

private fun ptToInchesLabel(pt: Float): String {
    val inches = pt / 72f
    return when {
        kotlin.math.abs(inches - inches.roundToInt()) < 0.03f -> "${inches.roundToInt()}\""
        else -> String.format(java.util.Locale.US, "%.2f\"", inches).trimEnd('0').trimEnd('.') + "\""
    }
}

private data class MsMarginCardSpec(
    val title: String,
    val topPt: Float,
    val bottomPt: Float,
    val leftPt: Float,
    val rightPt: Float,
    val mirror: Boolean = false,
    val preset: PageMarginsPreset? = null,
    val isLastCustom: Boolean = false,
)

/**
 * Miniature MS Word Margin guide preview canvas showing a sheet of paper with crisp blue margin rules.
 */
@Composable
fun MarginGuideMiniIcon(
    topPt: Float,
    bottomPt: Float,
    leftPt: Float,
    rightPt: Float,
    mirrored: Boolean = false,
    landscape: Boolean = false,
    modifier: Modifier = Modifier.size(width = 34.dp, height = 42.dp),
) {
    val guideColor = Color(0xFF2B579A)
    val sheetBorder = Color(0xFF5A6472)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (mirrored) {
            // Dual facing pages side by side like MS Word Mirrored icon
            val gap = 2f
            val pw = (w - gap) / 2f
            for (i in 0..1) {
                val ox = i * (pw + gap)
                drawRect(Color.White, topLeft = Offset(ox, 0f), size = Size(pw, h))
                drawRect(sheetBorder, topLeft = Offset(ox, 0f), size = Size(pw, h), style = Stroke(1.3f))
                val t = (topPt / 180f).coerceIn(0.08f, 0.30f) * h
                val b = (bottomPt / 180f).coerceIn(0.08f, 0.30f) * h
                val inside = (leftPt / 180f).coerceIn(0.12f, 0.35f) * pw
                val outside = (rightPt / 180f).coerceIn(0.08f, 0.25f) * pw
                val gx1 = if (i == 0) ox + outside else ox + inside
                val gx2 = if (i == 0) ox + pw - inside else ox + pw - outside
                drawLine(guideColor, Offset(ox, t), Offset(ox + pw, t), 1f)
                drawLine(guideColor, Offset(ox, h - b), Offset(ox + pw, h - b), 1f)
                drawLine(guideColor, Offset(gx1, 0f), Offset(gx1, h), 1f)
                drawLine(guideColor, Offset(gx2, 0f), Offset(gx2, h), 1f)
            }
        } else {
            val drawW = if (landscape) h else w
            val drawH = if (landscape) w else h
            val ox = (w - drawW) / 2f
            val oy = (h - drawH) / 2f
            drawRect(Color.White, topLeft = Offset(ox, oy), size = Size(drawW, drawH))
            drawRect(sheetBorder, topLeft = Offset(ox, oy), size = Size(drawW, drawH), style = Stroke(1.4f))
            val t = (topPt / 180f).coerceIn(0.08f, 0.30f) * drawH
            val b = (bottomPt / 180f).coerceIn(0.08f, 0.30f) * drawH
            val l = (leftPt / 180f).coerceIn(0.08f, 0.34f) * drawW
            val r = (rightPt / 180f).coerceIn(0.08f, 0.34f) * drawW
            drawLine(guideColor, Offset(ox, oy + t), Offset(ox + drawW, oy + t), 1.1f)
            drawLine(guideColor, Offset(ox, oy + drawH - b), Offset(ox + drawW, oy + drawH - b), 1.1f)
            drawLine(guideColor, Offset(ox + l, oy), Offset(ox + l, oy + drawH), 1.1f)
            drawLine(guideColor, Offset(ox + drawW - r, oy), Offset(ox + drawW - r, oy + drawH), 1.1f)
        }
    }
}

/**
 * Live Page Setup preview showing real margin proportions, gutter strip, orientation, and sample text lines.
 */
@Composable
private fun PageSetupLivePreview(
    topPt: Float,
    bottomPt: Float,
    leftPt: Float,
    rightPt: Float,
    gutterPt: Float,
    gutterPos: String,
    orientation: PageOrientation,
    columns: Int,
    pageW: Float,
    pageH: Float,
    modifier: Modifier = Modifier.size(width = 96.dp, height = 104.dp),
) {
    val lineColor = Color(0xFF4B5563)
    val gutterColor = Color(0xFF94A3B8)
    Canvas(modifier = modifier) {
        val effW = if (orientation == PageOrientation.LANDSCAPE) maxOf(pageW, pageH) else minOf(pageW, pageH)
        val effH = if (orientation == PageOrientation.LANDSCAPE) minOf(pageW, pageH) else maxOf(pageW, pageH)
        val scale = minOf((size.width - 8f) / effW, (size.height - 8f) / effH)
        val dw = effW * scale
        val dh = effH * scale
        val ox = (size.width - dw) / 2f
        val oy = (size.height - dh) / 2f

        // Subtle drop shadow + sheet
        drawRect(Color(0x24000000), topLeft = Offset(ox + 3f, oy + 3f), size = Size(dw, dh))
        drawRect(Color.White, topLeft = Offset(ox, oy), size = Size(dw, dh))
        drawRect(Color(0xFF334155), topLeft = Offset(ox, oy), size = Size(dw, dh), style = Stroke(1.3f))

        val gt = gutterPt * scale
        val mt = topPt * scale + if (gutterPos == "TOP") gt else 0f
        val mb = bottomPt * scale
        val ml = leftPt * scale + if (gutterPos == "LEFT") gt else 0f
        val mr = rightPt * scale

        if (gt > 1f) {
            if (gutterPos == "TOP") {
                drawRect(gutterColor.copy(alpha = 0.35f), topLeft = Offset(ox + 1f, oy + 1f), size = Size(dw - 2f, gt.coerceAtMost(dh * 0.25f)))
            } else {
                drawRect(gutterColor.copy(alpha = 0.35f), topLeft = Offset(ox + 1f, oy + 1f), size = Size(gt.coerceAtMost(dw * 0.25f), dh - 2f))
            }
        }

        val cx = (ox + ml).coerceAtMost(ox + dw - 10f)
        val cy = (oy + mt).coerceAtMost(oy + dh - 10f)
        val cw = (dw - ml - mr).coerceAtLeast(8f)
        val ch = (dh - mt - mb).coerceAtLeast(8f)
        val colCount = columns.coerceIn(1, 3)
        val colGap = 4f
        val colW = (cw - colGap * (colCount - 1)) / colCount

        for (col in 0 until colCount) {
            val sx = cx + col * (colW + colGap)
            var y = cy + 2f
            var row = 0
            while (y < cy + ch - 2f && row < 18) {
                val frac = if (row % 5 == 4) 0.65f else 1f
                drawLine(lineColor.copy(alpha = 0.65f), Offset(sx, y), Offset(sx + colW * frac, y), strokeWidth = 1.4f)
                y += 4.5f
                row++
            }
        }
    }
}

/**
 * MS Word-style visual Margins dropdown dialog with miniature blue guide cards and "Custom Margins..." link.
 */
@Composable
fun MsWordMarginsDialog(
    pageSetup: PageSetup,
    onApply: (PageSetup) -> Unit,
    onOpenCustomPageSetup: () -> Unit,
    onDismiss: () -> Unit,
) {
    val specs = remember(pageSetup.useCustomMargins, pageSetup.marginTopPt, pageSetup.marginBottomPt, pageSetup.marginLeftPt, pageSetup.marginRightPt) {
        buildList {
            if (pageSetup.useCustomMargins) {
                add(
                    MsMarginCardSpec(
                        title = "Last Custom Setting",
                        topPt = pageSetup.effTopPt(),
                        bottomPt = pageSetup.effBottomPt(),
                        leftPt = pageSetup.effLeftPt(),
                        rightPt = pageSetup.effRightPt(),
                        isLastCustom = true,
                    )
                )
            }
            add(MsMarginCardSpec("Normal", 72f, 72f, 72f, 72f, preset = PageMarginsPreset.NORMAL))
            add(MsMarginCardSpec("Narrow", 36f, 36f, 36f, 36f, preset = PageMarginsPreset.NARROW))
            add(MsMarginCardSpec("Moderate", 72f, 72f, 54f, 54f, preset = PageMarginsPreset.MODERATE))
            add(MsMarginCardSpec("Wide", 72f, 72f, 144f, 144f, preset = PageMarginsPreset.WIDE))
            add(MsMarginCardSpec("Mirrored", 72f, 72f, 90f, 72f, mirror = true))
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Margins", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 4.dp))
                Column(
                    modifier = Modifier.heightIn(max = 390.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    specs.forEach { spec ->
                        val isSelected = when {
                            spec.isLastCustom -> true
                            spec.mirror -> pageSetup.mirrorMargins && !pageSetup.useCustomMargins
                            spec.preset == PageMarginsPreset.NORMAL -> !pageSetup.useCustomMargins && !pageSetup.mirrorMargins && pageSetup.margins == PageMarginsPreset.NORMAL
                            spec.preset == PageMarginsPreset.NARROW -> !pageSetup.useCustomMargins && !pageSetup.mirrorMargins && pageSetup.margins == PageMarginsPreset.NARROW
                            spec.preset == PageMarginsPreset.MODERATE -> pageSetup.useCustomMargins && !pageSetup.mirrorMargins && kotlin.math.abs(pageSetup.marginLeftPt - 54f) < 2f && kotlin.math.abs(pageSetup.marginTopPt - 72f) < 2f
                            spec.preset == PageMarginsPreset.WIDE -> pageSetup.useCustomMargins && !pageSetup.mirrorMargins && kotlin.math.abs(pageSetup.marginLeftPt - 144f) < 2f && kotlin.math.abs(pageSetup.marginTopPt - 72f) < 2f
                            else -> false
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    when {
                                        spec.isLastCustom -> Unit
                                        spec.mirror -> onApply(
                                            pageSetup.copy(
                                                useCustomMargins = true,
                                                marginTopPt = spec.topPt,
                                                marginBottomPt = spec.bottomPt,
                                                marginLeftPt = spec.leftPt,
                                                marginRightPt = spec.rightPt,
                                                mirrorMargins = true,
                                            )
                                        )
                                        spec.preset == PageMarginsPreset.MODERATE || spec.preset == PageMarginsPreset.WIDE -> onApply(
                                            pageSetup.copy(
                                                margins = spec.preset,
                                                useCustomMargins = true,
                                                marginTopPt = spec.topPt,
                                                marginBottomPt = spec.bottomPt,
                                                marginLeftPt = spec.leftPt,
                                                marginRightPt = spec.rightPt,
                                                mirrorMargins = false,
                                            )
                                        )
                                        spec.preset != null -> onApply(
                                            pageSetup.copy(
                                                margins = spec.preset,
                                                useCustomMargins = false,
                                                marginTopPt = spec.topPt,
                                                marginBottomPt = spec.bottomPt,
                                                marginLeftPt = spec.leftPt,
                                                marginRightPt = spec.rightPt,
                                                mirrorMargins = false,
                                            )
                                        )
                                    }
                                    onDismiss()
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                MarginGuideMiniIcon(
                                    topPt = spec.topPt,
                                    bottomPt = spec.bottomPt,
                                    leftPt = spec.leftPt,
                                    rightPt = spec.rightPt,
                                    mirrored = spec.mirror,
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(spec.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        Text("Top: ${ptToInchesLabel(spec.topPt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("Bottom: ${ptToInchesLabel(spec.bottomPt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        val leftLbl = if (spec.mirror) "Inside" else "Left"
                                        val rightLbl = if (spec.mirror) "Outside" else "Right"
                                        Text("$leftLbl: ${ptToInchesLabel(spec.leftPt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("$rightLbl: ${ptToInchesLabel(spec.rightPt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onDismiss(); onOpenCustomPageSetup() }) {
                        Text("Custom Margins...", fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
            }
        }
    }
}

@Composable
private fun InchStepperField(
    label: String,
    valuePt: Float,
    minPt: Float = 0f,
    maxPt: Float = 180f,
    stepPt: Float = 9f, // 0.125"
    onChangePt: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(46.dp), maxLines = 1)
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp)),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.minimumInteractiveComponentSize().size(24.dp).clickable { onChangePt((valuePt - stepPt).coerceIn(minPt, maxPt)) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Remove, "Decrease $label", Modifier.size(13.dp)) }
                Text(
                    ptToInchesLabel(valuePt),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(36.dp),
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier.minimumInteractiveComponentSize().size(24.dp).clickable { onChangePt((valuePt + stepPt).coerceIn(minPt, maxPt)) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Add, "Increase $label", Modifier.size(13.dp)) }
            }
        }
    }
}

/**
 * Tabbed MS Word Page Setup Dialog (Margins | Paper | Layout) with live miniature preview,
 * gutter position, portrait/landscape cards, mirror margins, line numbers, hyphenation, and borders.
 */
@Composable
fun MsWordPageSetupDialog(
    pageSetup: PageSetup,
    onApply: (PageSetup) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var top by remember { mutableFloatStateOf(pageSetup.effTopPt() - if (pageSetup.gutterPosition == "TOP") pageSetup.gutterPt else 0f) }
    var bottom by remember { mutableFloatStateOf(pageSetup.effBottomPt()) }
    var left by remember { mutableFloatStateOf(pageSetup.effLeftPt() - if (pageSetup.gutterPosition == "LEFT") pageSetup.gutterPt else 0f) }
    var right by remember { mutableFloatStateOf(pageSetup.effRightPt()) }
    var gutter by remember { mutableFloatStateOf(pageSetup.gutterPt) }
    var gutterPos by remember { mutableStateOf(pageSetup.gutterPosition) }
    var orientation by remember { mutableStateOf(pageSetup.orientation) }
    var mirrorMargins by remember { mutableStateOf(pageSetup.mirrorMargins) }
    var pageSize by remember { mutableStateOf(pageSetup.pageSize) }
    var useCustomSize by remember { mutableStateOf(pageSetup.useCustomSize) }
    var customW by remember { mutableIntStateOf(pageSetup.customWidthPt) }
    var customH by remember { mutableIntStateOf(pageSetup.customHeightPt) }
    var columns by remember { mutableIntStateOf(pageSetup.columns) }
    var diffFirst by remember { mutableStateOf(pageSetup.differentFirstPage) }
    var diffOddEven by remember { mutableStateOf(pageSetup.differentOddEvenHeaders) }
    var lineNums by remember { mutableStateOf(pageSetup.showLineNumbers) }
    var hyphenation by remember { mutableStateOf(pageSetup.hyphenationEnabled) }
    var grid by remember { mutableStateOf(pageSetup.showGridlines) }
    var showPageNum by remember { mutableStateOf(pageSetup.showPageNumbers) }
    var numFmt by remember { mutableStateOf(pageSetup.pageNumberFormat) }
    var borderStyle by remember { mutableStateOf(pageSetup.pageBorderStyle) }
    var borderColor by remember { mutableIntStateOf(pageSetup.pageBorderColorArgb) }
    var borderWidth by remember { mutableFloatStateOf(pageSetup.pageBorderWidthPt) }
    var stationery by remember { mutableStateOf(pageSetup.stationery) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Page Setup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                }
                TabRow(selectedTabIndex = selectedTab) {
                    listOf("Margins", "Paper", "Layout").forEachIndexed { idx, title ->
                        Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(title, fontSize = 12.sp) })
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 390.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (selectedTab) {
                        0 -> {
                            Text("Margins", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            InchStepperField("Top:", top, minPt = 18f, maxPt = 162f, onChangePt = { top = it })
                            InchStepperField("Bottom:", bottom, minPt = 18f, maxPt = 162f, onChangePt = { bottom = it })
                            InchStepperField(if (mirrorMargins) "Inside:" else "Left:", left, minPt = 18f, maxPt = 180f, onChangePt = { left = it })
                            InchStepperField(if (mirrorMargins) "Outside:" else "Right:", right, minPt = 18f, maxPt = 180f, onChangePt = { right = it })
                            InchStepperField("Gutter:", gutter, minPt = 0f, maxPt = 72f, onChangePt = { gutter = it })
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Gutter pos:", style = MaterialTheme.typography.labelSmall)
                                FilterChip(selected = gutterPos == "LEFT", onClick = { gutterPos = "LEFT" }, label = { Text("Left", fontSize = 11.sp) })
                                FilterChip(selected = gutterPos == "TOP", onClick = { gutterPos = "TOP" }, label = { Text("Top", fontSize = 11.sp) })
                            }
                            HorizontalDivider()
                            Text("Orientation", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                PageOrientation.entries.forEach { o ->
                                    val sel = orientation == o
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier
                                            .border(if (sel) 1.5.dp else 0.7.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { orientation = o }
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Icon(
                                                if (o == PageOrientation.PORTRAIT) Icons.Outlined.CropPortrait else Icons.Outlined.ScreenRotation,
                                                o.label,
                                                tint = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp),
                                            )
                                            Text(o.label, fontSize = 11.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                                        }
                                    }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Mirror Margins", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = mirrorMargins, onCheckedChange = { mirrorMargins = it })
                            }
                            HorizontalDivider()
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                PageSetupLivePreview(
                                    topPt = top, bottomPt = bottom, leftPt = left, rightPt = right,
                                    gutterPt = gutter, gutterPos = gutterPos, orientation = orientation,
                                    columns = columns,
                                    pageW = (if (useCustomSize) customW else pageSize.widthPt).toFloat(),
                                    pageH = (if (useCustomSize) customH else pageSize.heightPt).toFloat(),
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("Preview", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    Text(if (mirrorMargins) "Multiple pages: Mirror" else "Multiple pages: Normal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Apply to: Whole document", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        1 -> {
                            Text("Paper Size", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PageSizePreset.entries.forEach { sz ->
                                    FilterChip(
                                        selected = !useCustomSize && pageSize == sz,
                                        onClick = { useCustomSize = false; pageSize = sz; customW = sz.widthPt; customH = sz.heightPt },
                                        label = { Text(sz.label, fontSize = 11.sp) },
                                    )
                                }
                            }
                            Text(
                                "Width: ${ptToInchesLabel((if (useCustomSize) customW else pageSize.widthPt).toFloat())} (${if (useCustomSize) customW else pageSize.widthPt} pt)",
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Slider(value = customW.toFloat(), onValueChange = { useCustomSize = true; customW = it.toInt() }, valueRange = 320f..1000f)
                            Text(
                                "Height: ${ptToInchesLabel((if (useCustomSize) customH else pageSize.heightPt).toFloat())} (${if (useCustomSize) customH else pageSize.heightPt} pt)",
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Slider(value = customH.toFloat(), onValueChange = { useCustomSize = true; customH = it.toInt() }, valueRange = 400f..1350f)
                            PageSetupLivePreview(
                                topPt = top, bottomPt = bottom, leftPt = left, rightPt = right,
                                gutterPt = gutter, gutterPos = gutterPos, orientation = orientation,
                                columns = columns,
                                pageW = (if (useCustomSize) customW else pageSize.widthPt).toFloat(),
                                pageH = (if (useCustomSize) customH else pageSize.heightPt).toFloat(),
                            )
                        }
                        2 -> {
                            Text("Columns", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(1, 2, 3).forEach { c ->
                                    FilterChip(selected = columns == c, onClick = { columns = c }, label = { Text("$c Col") })
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Different odd and even H/F", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = diffOddEven, onCheckedChange = { diffOddEven = it })
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Different first page", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = diffFirst, onCheckedChange = { diffFirst = it })
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Line Numbers", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = lineNums, onCheckedChange = { lineNums = it })
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Hyphenation (Auto)", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = hyphenation, onCheckedChange = { hyphenation = it })
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Gridlines", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = grid, onCheckedChange = { grid = it })
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Show Page Numbers", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = showPageNum, onCheckedChange = { showPageNum = it })
                            }
                            if (showPageNum) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PageNumberFormat.entries.forEach { fmt ->
                                        FilterChip(selected = numFmt == fmt, onClick = { numFmt = fmt }, label = { Text(fmt.label, fontSize = 11.sp) })
                                    }
                                }
                            }
                            HorizontalDivider()
                            Text("Page Border", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PageBorderStyle.entries.forEach { bs ->
                                    FilterChip(selected = borderStyle == bs, onClick = { borderStyle = bs }, label = { Text(bs.label, fontSize = 11.sp) })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0xFF2B579A.toInt(), 0xFF1F242D.toInt(), 0xFF9E3B3B.toInt(), 0xFF2E6B47.toInt(), 0xFF7B6347.toInt()).forEach { c ->
                                    Box(
                                        modifier = Modifier.size(26.dp).clip(CircleShape).background(Color(c))
                                            .border(if (borderColor == c) 2.5.dp else 1.dp, if (borderColor == c) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                                            .clickable { borderColor = c },
                                    )
                                }
                            }
                            Slider(value = borderWidth, onValueChange = { borderWidth = it }, valueRange = 0.8f..4f)
                            Text("Stationery", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StationeryStyle.entries.forEach { st ->
                                    FilterChip(selected = stationery == st, onClick = { stationery = st }, label = { Text(st.label, fontSize = 11.sp) })
                                }
                            }
                        }
                    }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        onApply(
                            pageSetup.copy(
                                pageSize = pageSize,
                                useCustomSize = useCustomSize,
                                customWidthPt = customW,
                                customHeightPt = customH,
                                orientation = orientation,
                                useCustomMargins = true,
                                marginTopPt = top.coerceIn(14f, 180f),
                                marginBottomPt = bottom.coerceIn(14f, 180f),
                                marginLeftPt = left.coerceIn(14f, 180f),
                                marginRightPt = right.coerceIn(14f, 180f),
                                gutterPt = gutter.coerceIn(0f, 72f),
                                gutterPosition = gutterPos,
                                mirrorMargins = mirrorMargins,
                                columns = columns,
                                differentFirstPage = diffFirst,
                                differentOddEvenHeaders = diffOddEven,
                                showLineNumbers = lineNums,
                                hyphenationEnabled = hyphenation,
                                showGridlines = grid,
                                showPageNumbers = showPageNum,
                                pageNumberFormat = numFmt,
                                pageBorderStyle = borderStyle,
                                pageBorderColorArgb = borderColor,
                                pageBorderWidthPt = borderWidth,
                                stationery = stationery,
                            )
                        )
                        onDismiss()
                    }) { Text("OK") }
                }
            }
        }
    }
}

@Composable
private fun RibbonBigButton(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
    menuContent: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val alpha = if (enabled) 1f else 0.38f
    Box {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .width(56.dp)
                .height(66.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else Color.Transparent)
                .clickable(enabled = enabled) {
                    if (menuContent != null) expanded = true else onClick()
                }
                .padding(horizontal = 2.dp, vertical = 4.dp),
        ) {
            Icon(
                icon,
                label,
                tint = (if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface).copy(alpha = alpha),
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.height(3.dp))
            Text(
                label + if (menuContent != null) " ▾" else "",
                fontSize = 10.sp,
                lineHeight = 11.sp,
                maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
            )
        }
        if (menuContent != null) {
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                menuContent { expanded = false }
            }
        }
    }
}

@Composable
private fun RibbonSmallRowButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    menuContent: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val alpha = if (enabled) 1f else 0.38f
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(enabled = enabled) {
                    if (menuContent != null) expanded = true else onClick()
                }
                .padding(horizontal = 6.dp, vertical = 3.dp),
        ) {
            Icon(icon, label, tint = MaterialTheme.colorScheme.primary.copy(alpha = alpha), modifier = Modifier.size(14.dp))
            Text(
                label + if (menuContent != null) " ▾" else "",
                fontSize = 10.5.sp,
                maxLines = 1,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
            )
        }
        if (menuContent != null) {
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                menuContent { expanded = false }
            }
        }
    }
}

@Composable
private fun MsWordGroupFrame(
    title: String,
    onLaunchDialog: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = 6.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(modifier = Modifier.height(74.dp), contentAlignment = Alignment.Center) {
            content()
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(title, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            if (onLaunchDialog != null) {
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .clickable(onClick = onLaunchDialog),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.OpenInNew, "Open $title dialog", modifier = Modifier.size(11.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * Faithful MS Word Layout Ribbon matching the desktop screenshots:
 *  - Page Setup (Margins visual menu, Orientation, Size, Columns, Breaks, Line Numbers, Hyphenation + dialog launcher)
 *  - Paragraph (Left/Right Indent & Before/After Spacing steppers)
 *  - Arrange (Position, Bring Forward, Send Backward, Selection Pane, Align, Rotate)
 *  - Design (Page Design, Themes, Watermark, Header/Footer, Paper Color)
 */
@Composable
fun MsWordLayoutRibbonContent(
    state: EditorUiState,
    viewModel: EditorViewModel,
    onOpenHeaderFooter: () -> Unit,
    onOpenCustomLayout: () -> Unit,
    onOpenThemes: () -> Unit,
    onOpenWatermark: () -> Unit,
    onOpenPageDesign: () -> Unit,
    onOpenLayers: () -> Unit,
    onOpenParaTools: () -> Unit,
    onAddBlankPage: () -> Unit,
) {
    val setup = state.document.pageSetup
    val activeP = state.activeParagraph
    val selectedOv = state.document.overlays.firstOrNull { it.id == state.selectedOverlayId }
    var showMarginsDialog by remember { mutableStateOf(false) }
    var showPageColorMenu by remember { mutableStateOf(false) }
    var showPageColorPicker by remember { mutableStateOf(false) }

    if (showPageColorPicker) {
        FullColorPaletteDialog(
            title = "Page Color",
            initialArgb = setup.pageColorArgb ?: 0xFFFFFFFF.toInt(),
            showOpacitySlider = false,
            allowTransparent = true,
            onDismiss = { showPageColorPicker = false },
            onApply = { c ->
                viewModel.updatePageSetup { it.copy(pageColorArgb = if (c == 0) null else c) }
                showPageColorPicker = false
            },
        )
    }

    if (showMarginsDialog) {
        MsWordMarginsDialog(
            pageSetup = setup,
            onApply = { next -> viewModel.updatePageSetup { next } },
            onOpenCustomPageSetup = onOpenCustomLayout,
            onDismiss = { showMarginsDialog = false },
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.Top,
    ) {
        // 1. Page Setup Group
        MsWordGroupFrame(title = "Page Setup", onLaunchDialog = onOpenCustomLayout) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                // Margins visual button
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .width(54.dp)
                        .height(66.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showMarginsDialog = true }
                        .padding(vertical = 4.dp),
                ) {
                    MarginGuideMiniIcon(
                        topPt = setup.effTopPt(),
                        bottomPt = setup.effBottomPt(),
                        leftPt = setup.effLeftPt(),
                        rightPt = setup.effRightPt(),
                        mirrored = setup.mirrorMargins,
                        landscape = setup.orientation == PageOrientation.LANDSCAPE,
                        modifier = Modifier.size(width = 22.dp, height = 27.dp),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text("Margins ▾", fontSize = 10.sp, maxLines = 1)
                }

                // Orientation
                RibbonBigButton(
                    icon = Icons.Outlined.ScreenRotation,
                    label = "Orient.",
                    onClick = {},
                    menuContent = { dismiss ->
                        PageOrientation.entries.forEach { o ->
                            DropdownMenuItem(
                                text = { Text((if (setup.orientation == o) "✓ " else "") + o.label) },
                                onClick = { viewModel.updatePageSetup { it.copy(orientation = o) }; dismiss() },
                            )
                        }
                    },
                )

                // Size
                RibbonBigButton(
                    icon = Icons.Outlined.CropPortrait,
                    label = "Size",
                    onClick = {},
                    menuContent = { dismiss ->
                        PageSizePreset.entries.forEach { sz ->
                            DropdownMenuItem(
                                text = { Text((if (setup.pageSize == sz && !setup.useCustomSize) "✓ " else "") + "${sz.label} (${sz.widthPt}×${sz.heightPt})") },
                                onClick = { viewModel.updatePageSetup { it.copy(pageSize = sz, useCustomSize = false) }; dismiss() },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("More Paper Sizes...") },
                            onClick = { dismiss(); onOpenCustomLayout() },
                        )
                    },
                )

                // Columns
                RibbonBigButton(
                    icon = Icons.Outlined.ViewColumn,
                    label = "Columns",
                    onClick = {},
                    menuContent = { dismiss ->
                        listOf(1 to "One", 2 to "Two", 3 to "Three").forEach { (c, lbl) ->
                            DropdownMenuItem(
                                text = { Text((if (setup.columns == c) "✓ " else "") + lbl) },
                                onClick = { viewModel.updatePageSetup { it.copy(columns = c) }; dismiss() },
                            )
                        }
                    },
                )

                // Stacked compact list: Breaks, Line Numbers, Hyphenation
                Column(verticalArrangement = Arrangement.spacedBy(1.dp), modifier = Modifier.padding(start = 2.dp)) {
                    RibbonSmallRowButton(
                        icon = Icons.Outlined.InsertPageBreak,
                        label = "Breaks",
                        onClick = {},
                        menuContent = { dismiss ->
                            DropdownMenuItem(text = { Text("Page Break") }, onClick = { viewModel.insertPageBreak(); dismiss() })
                            DropdownMenuItem(text = { Text("Blank Page") }, onClick = { onAddBlankPage(); dismiss() })
                            DropdownMenuItem(text = { Text("2-Column Section") }, onClick = { viewModel.insertSectionBreak("2-Column Section", null, 2); dismiss() })
                            DropdownMenuItem(text = { Text("Landscape Section") }, onClick = { viewModel.insertSectionBreak("Landscape Section", PageOrientation.LANDSCAPE, null); dismiss() })
                        },
                    )
                    RibbonSmallRowButton(
                        icon = Icons.Outlined.ViewHeadline,
                        label = "Line Nums",
                        onClick = {},
                        menuContent = { dismiss ->
                            DropdownMenuItem(text = { Text((if (!setup.showLineNumbers) "✓ " else "") + "None") }, onClick = { viewModel.updatePageSetup { it.copy(showLineNumbers = false) }; dismiss() })
                            DropdownMenuItem(text = { Text((if (setup.showLineNumbers) "✓ " else "") + "Continuous") }, onClick = { viewModel.updatePageSetup { it.copy(showLineNumbers = true) }; dismiss() })
                        },
                    )
                    RibbonSmallRowButton(
                        icon = Icons.Outlined.WrapText,
                        label = "Hyphen.",
                        onClick = {},
                        menuContent = { dismiss ->
                            DropdownMenuItem(text = { Text((if (!setup.hyphenationEnabled) "✓ " else "") + "None") }, onClick = { viewModel.updatePageSetup { it.copy(hyphenationEnabled = false) }; dismiss() })
                            DropdownMenuItem(text = { Text((if (setup.hyphenationEnabled) "✓ " else "") + "Automatic") }, onClick = { viewModel.updatePageSetup { it.copy(hyphenationEnabled = true) }; dismiss() })
                        },
                    )
                }
            }
        }

        VerticalDivider(modifier = Modifier.height(78.dp).padding(vertical = 8.dp))

        // 2. Paragraph Group (Indent Left/Right & Spacing Before/After)
        MsWordGroupFrame(title = "Paragraph", onLaunchDialog = onOpenParaTools) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Indent", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    InchStepperField(
                        label = "Left:",
                        valuePt = (activeP?.indentLevel ?: 0) * 18f,
                        minPt = 0f,
                        maxPt = 144f,
                        stepPt = 18f,
                        onChangePt = { next ->
                            val lvl = (next / 18f).roundToInt().coerceIn(0, 8)
                            viewModel.updateActiveParagraphProps { copy(indentLevel = lvl) }
                        },
                    )
                    InchStepperField(
                        label = "First:",
                        valuePt = activeP?.firstLineIndentDp ?: 0f,
                        minPt = 0f,
                        maxPt = 72f,
                        stepPt = 9f,
                        onChangePt = { next ->
                            viewModel.updateActiveParagraphProps { copy(firstLineIndentDp = next) }
                        },
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Spacing", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    PtStepperField(
                        label = "Before:",
                        valuePt = activeP?.spaceBeforeDp ?: 0f,
                        stepPt = 2f,
                        maxPt = 48f,
                        onChangePt = { next ->
                            viewModel.updateActiveParagraphProps { copy(spaceBeforeDp = next) }
                        },
                    )
                    PtStepperField(
                        label = "After:",
                        valuePt = activeP?.spaceAfterDp ?: 6f,
                        stepPt = 2f,
                        maxPt = 48f,
                        onChangePt = { next ->
                            viewModel.updateActiveParagraphProps { copy(spaceAfterDp = next) }
                        },
                    )
                }
            }
        }

        VerticalDivider(modifier = Modifier.height(78.dp).padding(vertical = 8.dp))

        // 3. Arrange Group (Position, Bring Forward, Send Backward, Selection Pane, Align, Rotate)
        MsWordGroupFrame(title = "Arrange") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                RibbonBigButton(
                    icon = Icons.Outlined.FormatLineSpacing,
                    label = "Position",
                    enabled = selectedOv != null,
                    onClick = {},
                    menuContent = { dismiss ->
                        listOf("left" to "Left", "center_h" to "Center", "right" to "Right", "top" to "Top", "middle" to "Middle", "bottom" to "Bottom").forEach { (mode, lbl) ->
                            DropdownMenuItem(text = { Text(lbl) }, onClick = { selectedOv?.let { viewModel.alignOverlayToPage(it.id, mode) }; dismiss() })
                        }
                    },
                )
                RibbonBigButton(
                    icon = Icons.Outlined.FlipToFront,
                    label = "Forward",
                    enabled = selectedOv != null,
                    onClick = { selectedOv?.let { viewModel.bringOverlayForward(it.id) } },
                )
                RibbonBigButton(
                    icon = Icons.Outlined.FlipToBack,
                    label = "Backward",
                    enabled = selectedOv != null,
                    onClick = { selectedOv?.let { viewModel.sendOverlayBack(it.id) } },
                )
                RibbonBigButton(
                    icon = Icons.Outlined.Layers,
                    label = "Selection\nPane",
                    highlighted = true,
                    onClick = onOpenLayers,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(start = 2.dp)) {
                    RibbonSmallRowButton(
                        icon = Icons.AutoMirrored.Outlined.FormatAlignLeft,
                        label = "Align",
                        onClick = {},
                        menuContent = { dismiss ->
                            DropdownMenuItem(text = { Text("Align Left") }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.FormatAlignLeft, null, Modifier.size(16.dp)) }, onClick = { viewModel.setAlignment(DocAlign.LEFT); dismiss() })
                            DropdownMenuItem(text = { Text("Center") }, leadingIcon = { Icon(Icons.Outlined.FormatAlignCenter, null, Modifier.size(16.dp)) }, onClick = { viewModel.setAlignment(DocAlign.CENTER); dismiss() })
                            DropdownMenuItem(text = { Text("Align Right") }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.FormatAlignRight, null, Modifier.size(16.dp)) }, onClick = { viewModel.setAlignment(DocAlign.RIGHT); dismiss() })
                            DropdownMenuItem(text = { Text("Justify") }, leadingIcon = { Icon(Icons.Outlined.FormatAlignJustify, null, Modifier.size(16.dp)) }, onClick = { viewModel.setAlignment(DocAlign.JUSTIFY); dismiss() })
                        },
                    )
                    RibbonSmallRowButton(
                        icon = Icons.Outlined.RotateRight,
                        label = "Rotate",
                        enabled = selectedOv != null,
                        onClick = {
                            selectedOv?.let { viewModel.updateOverlay(it.copy(rotationDeg = (it.rotationDeg + 90f) % 360f)) }
                        },
                    )
                }
            }
        }

        VerticalDivider(modifier = Modifier.height(78.dp).padding(vertical = 8.dp))

        // 4. Design Group (kept inside Layout per user request!)
        MsWordGroupFrame(title = "Design") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                RibbonBigButton(icon = Icons.Outlined.Palette, label = "Page\nDesign", onClick = onOpenPageDesign)
                RibbonBigButton(icon = Icons.Outlined.FormatPaint, label = "Themes", onClick = onOpenThemes)
                RibbonBigButton(icon = Icons.Outlined.WbSunny, label = "Watermark", onClick = onOpenWatermark)
                Box {
                    RibbonBigButton(icon = Icons.Outlined.Palette, label = "Page\nColor", onClick = { showPageColorMenu = true })
                    DropdownMenu(expanded = showPageColorMenu, onDismissRequest = { showPageColorMenu = false }) {
                        MsWordPageColorMenuContent(
                            currentArgb = setup.pageColorArgb,
                            onSelect = { c ->
                                viewModel.updatePageSetup { it.copy(pageColorArgb = c) }
                                showPageColorMenu = false
                            },
                            onMoreColors = {
                                showPageColorMenu = false
                                showPageColorPicker = true
                            },
                        )
                    }
                }
                RibbonBigButton(icon = Icons.Outlined.TextFields, label = "Header &\nFooter", onClick = onOpenHeaderFooter)
                RibbonBigButton(icon = Icons.Outlined.BorderOuter, label = "Borders", onClick = onOpenCustomLayout)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(start = 6.dp)) {
                    Text("Paper", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        PagePaperColors.take(5).forEach { argb ->
                            val selected = setup.pageColorArgb == argb
                            Box(
                                modifier = Modifier.minimumInteractiveComponentSize().size(22.dp).clip(CircleShape).background(Color(argb))
                                    .border(if (selected) 2.dp else 0.8.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                                    .clickable { viewModel.updatePageSetup { it.copy(pageColorArgb = argb) } },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Page #", fontSize = 10.sp)
                        Switch(checked = setup.showPageNumbers, onCheckedChange = { c -> viewModel.updatePageSetup { it.copy(showPageNumbers = c) } })
                        Text("Snap", fontSize = 10.sp)
                        Switch(checked = setup.snapEnabled, onCheckedChange = { c -> viewModel.updatePageSetup { it.copy(snapEnabled = c) } })
                    }
                }
            }
        }
    }
}

@Composable
private fun PtStepperField(
    label: String,
    valuePt: Float,
    stepPt: Float = 2f,
    maxPt: Float = 48f,
    onChangePt: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(46.dp), maxLines = 1)
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp)),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.minimumInteractiveComponentSize().size(24.dp).clickable { onChangePt((valuePt - stepPt).coerceIn(0f, maxPt)) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Remove, "Decrease $label", Modifier.size(13.dp)) }
                Text(
                    "${valuePt.roundToInt()} pt",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(38.dp),
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier.minimumInteractiveComponentSize().size(24.dp).clickable { onChangePt((valuePt + stepPt).coerceIn(0f, maxPt)) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Add, "Increase $label", Modifier.size(13.dp)) }
            }
        }
    }
}

/**
 * MS Word-style Page Color palette dropdown (Theme Colors matrix + Standard Colors + No Color + More Colors...).
 */
@Composable
private fun MsWordPageColorMenuContent(
    currentArgb: Int?,
    onSelect: (Int?) -> Unit,
    onMoreColors: () -> Unit,
) {
    val themeTop = listOf(
        0xFFFFFFFF, 0xFF000000, 0xFFE7E6E6, 0xFF44546A, 0xFF4472C4,
        0xFFED7D31, 0xFFA5A5A5, 0xFFFFC000, 0xFF5B9BD5, 0xFF70AD47,
    )
    val themeGrid = listOf(
        listOf(0xFFF2F2F2, 0xFF7F7F7F, 0xFFD0CECE, 0xFFD6DCE4, 0xFFD9E2F3, 0xFFFCE4D6, 0xFFEDEDED, 0xFFFFF2CC, 0xFFDDEBF7, 0xFFE2EFDA),
        listOf(0xFFD8D8D8, 0xFF595959, 0xFFAEABAB, 0xFFACB9CA, 0xFFB4C6E7, 0xFFF8CBAD, 0xFFDBDBDB, 0xFFFFE699, 0xFFBDD7EE, 0xFFC6E0B4),
        listOf(0xFFBFBFBF, 0xFF3F3F3F, 0xFF757070, 0xFF8496B0, 0xFF8EAADB, 0xFFF4B183, 0xFFC9C9C9, 0xFFFFD966, 0xFF9CC3E5, 0xFFA8D08D),
        listOf(0xFFA5A5A5, 0xFF262626, 0xFF3A3838, 0xFF323F4F, 0xFF2F5496, 0xFFC55A11, 0xFF7B7B7B, 0xFFBF8F00, 0xFF2E75B5, 0xFF538135),
        listOf(0xFF7F7F7F, 0xFF0C0C0C, 0xFF171616, 0xFF222A35, 0xFF1F3864, 0xFF833C0B, 0xFF525252, 0xFF7F6000, 0xFF1E4E79, 0xFF375623),
    )
    val standard = listOf(
        0xFFC00000, 0xFFFF0000, 0xFFFFC000, 0xFFFFFF00, 0xFF92D050,
        0xFF00B050, 0xFF00B0F0, 0xFF0070C0, 0xFF002060, 0xFF7030A0,
    )
    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("Theme Colors", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            themeTop.forEach { hex ->
                val c = hex.toInt()
                Box(
                    modifier = Modifier.size(19.dp).background(Color(c)).border(if (currentArgb == c) 1.8.dp else 0.6.dp, if (currentArgb == c) MaterialTheme.colorScheme.primary else Color.Gray.copy(0.45f)).clickable { onSelect(c) },
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            themeGrid.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    row.forEach { hex ->
                        val c = hex.toInt()
                        Box(
                            modifier = Modifier.size(19.dp).background(Color(c)).border(if (currentArgb == c) 1.8.dp else 0.35.dp, if (currentArgb == c) MaterialTheme.colorScheme.primary else Color.Gray.copy(0.25f)).clickable { onSelect(c) },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text("Standard Colors", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            standard.forEach { hex ->
                val c = hex.toInt()
                Box(
                    modifier = Modifier.size(19.dp).background(Color(c)).border(if (currentArgb == c) 1.8.dp else 0.5.dp, if (currentArgb == c) MaterialTheme.colorScheme.primary else Color.Gray.copy(0.4f)).clickable { onSelect(c) },
                )
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
        DropdownMenuItem(text = { Text("No Color", fontSize = 12.sp) }, onClick = { onSelect(null) })
        DropdownMenuItem(text = { Text("More Colors...", fontSize = 12.sp) }, onClick = onMoreColors)
    }
}
