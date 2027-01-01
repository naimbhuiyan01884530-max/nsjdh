package com.example.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CitationEntity
import com.example.data.model.ChartType
import com.example.data.model.CitationStyle
import com.example.data.model.CoverStyle
import com.example.data.model.DiagramType
import com.example.data.model.DocBlock
import com.example.data.model.EquationAlign
import com.example.data.model.EquationBoxStyle
import com.example.data.model.ParagraphKind
import com.example.data.util.BarcodeQrEngine
import com.example.ui.theme.ChartPaletteColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ChartBlockItem(
    block: DocBlock.Chart,
    isActive: Boolean,
    inkColor: Color,
    mutedInkColor: Color,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onTransform: (offsetXDp: Float, offsetYDp: Float, scale: Float) -> Unit = { _, _, _ -> },
) {
    val primary = MaterialTheme.colorScheme.primary
    val safeScale = block.blockScale.coerceIn(0.45f, 1.5f)
    InlineMovableResizableWrapper(
        isActive = isActive,
        offsetXDp = block.offsetXDp,
        offsetYDp = block.offsetYDp,
        scaleValue = safeScale,
        scaleMin = 0.45f,
        scaleMax = 1.5f,
        onMoveChange = { ox, oy -> onTransform(ox, oy, safeScale) },
        onScaleChange = { sc -> onTransform(block.offsetXDp, block.offsetYDp, sc) },
        onResetTransform = { onTransform(0f, 0f, 1f) },
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = inkColor.copy(alpha = 0.03f),
            modifier = Modifier
                .fillMaxWidth(safeScale.coerceAtMost(1f))
                .align(Alignment.Center)
                .border(if (isActive) 1.5.dp else 0.7.dp, if (isActive) primary else mutedInkColor.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                .clickable(onClick = onSelect),
        ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(block.title, style = MaterialTheme.typography.titleSmall, color = inkColor, modifier = Modifier.weight(1f))
                if (isActive) {
                    IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, "Edit chart", modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)) }
                }
            }
            val firstVals = block.series.firstOrNull()?.values ?: emptyList()
            val maxVal = firstVals.maxOrNull()?.coerceAtLeast(1f) ?: 1f

            Canvas(modifier = Modifier.fillMaxWidth().height(165.dp)) {
                val padX = 18.dp.toPx()
                val padBottom = 16.dp.toPx()
                val plotW = size.width - padX * 2f
                val plotH = size.height - padBottom - 8.dp.toPx()
                val gridColor = mutedInkColor.copy(alpha = 0.2f)

                if (block.chartType != ChartType.PIE && block.chartType != ChartType.DONUT) {
                    repeat(4) { i ->
                        val yy = 8.dp.toPx() + plotH * (i / 3f)
                        drawLine(gridColor, Offset(padX, yy), Offset(size.width - padX, yy), strokeWidth = 1f)
                    }
                }

                when (block.chartType) {
                    ChartType.PIE, ChartType.DONUT -> {
                        val total = firstVals.sum().coerceAtLeast(1f)
                        val dia = minOf(plotW, plotH)
                        val tl = Offset((size.width - dia) / 2f, 8.dp.toPx())
                        var start = -90f
                        firstVals.forEachIndexed { idx, v ->
                            val sweep = (v / total) * 360f
                            drawArc(Color(ChartPaletteColors[idx % ChartPaletteColors.size]), start, sweep, true, topLeft = tl, size = Size(dia, dia))
                            start += sweep
                        }
                        if (block.chartType == ChartType.DONUT) {
                            drawCircle(Color.White.copy(alpha = 0.96f), radius = dia * 0.26f, center = Offset(tl.x + dia / 2f, tl.y + dia / 2f))
                        }
                    }
                    ChartType.HORIZONTAL_BAR -> {
                        val slot = plotH / firstVals.size.coerceAtLeast(1)
                        val bh = slot * 0.56f
                        firstVals.forEachIndexed { idx, v ->
                            val bw = (v / maxVal) * plotW
                            val yy = 8.dp.toPx() + idx * slot + (slot - bh) / 2f
                            drawRoundRect(Color(ChartPaletteColors[idx % ChartPaletteColors.size]), Offset(padX, yy), Size(bw, bh), CornerRadius(4.dp.toPx()))
                        }
                    }
                    ChartType.LINE, ChartType.AREA -> {
                        val step = if (firstVals.size > 1) plotW / (firstVals.size - 1) else 0f
                        val c = Color(block.series.firstOrNull()?.colorArgb ?: ChartPaletteColors[0])
                        val linePath = Path()
                        val areaPath = Path()
                        firstVals.forEachIndexed { idx, v ->
                            val x = padX + idx * step
                            val yy = 8.dp.toPx() + plotH - (v / maxVal) * plotH
                            if (idx == 0) {
                                linePath.moveTo(x, yy)
                                areaPath.moveTo(x, 8.dp.toPx() + plotH)
                                areaPath.lineTo(x, yy)
                            } else {
                                linePath.lineTo(x, yy)
                                areaPath.lineTo(x, yy)
                            }
                            drawCircle(c, radius = 4.dp.toPx(), center = Offset(x, yy))
                        }
                        if (block.chartType == ChartType.AREA && firstVals.isNotEmpty()) {
                            areaPath.lineTo(padX + (firstVals.size - 1) * step, 8.dp.toPx() + plotH)
                            areaPath.close()
                            drawPath(areaPath, c.copy(alpha = 0.2f))
                        }
                        drawPath(linePath, c, style = Stroke(width = 2.5.dp.toPx()))
                    }
                    else -> {
                        val slot = plotW / firstVals.size.coerceAtLeast(1)
                        val bw = slot * 0.55f
                        val baseColor = Color(block.series.firstOrNull()?.colorArgb ?: ChartPaletteColors[0])
                        firstVals.forEachIndexed { idx, v ->
                            val bh = (v / maxVal) * plotH
                            val bx = padX + idx * slot + (slot - bw) / 2f
                            val by = 8.dp.toPx() + plotH - bh
                            val color = if (block.chartType == ChartType.STACKED_BAR) Color(ChartPaletteColors[idx % ChartPaletteColors.size]) else baseColor
                            drawRoundRect(color, Offset(bx, by), Size(bw, bh), CornerRadius(4.dp.toPx()))
                        }
                    }
                }
            }

            if (block.showLegend && block.labels.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    block.labels.take(6).forEachIndexed { idx, lbl ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            val showSwatch = block.chartType in setOf(ChartType.PIE, ChartType.DONUT, ChartType.HORIZONTAL_BAR, ChartType.STACKED_BAR)
                            if (showSwatch) {
                                Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(Color(ChartPaletteColors[idx % ChartPaletteColors.size])))
                            }
                            Text(lbl, fontSize = 10.sp, color = mutedInkColor, maxLines = 1)
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
fun DiagramBlockItem(
    block: DocBlock.Diagram,
    isActive: Boolean,
    inkColor: Color,
    mutedInkColor: Color,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onTransform: (offsetXDp: Float, offsetYDp: Float, scale: Float) -> Unit = { _, _, _ -> },
) {
    val accent = Color(block.accentArgb)
    val safeScale = block.blockScale.coerceIn(0.45f, 1.5f)
    InlineMovableResizableWrapper(
        isActive = isActive,
        offsetXDp = block.offsetXDp,
        offsetYDp = block.offsetYDp,
        scaleValue = safeScale,
        scaleMin = 0.45f,
        scaleMax = 1.5f,
        onMoveChange = { ox, oy -> onTransform(ox, oy, safeScale) },
        onScaleChange = { sc -> onTransform(block.offsetXDp, block.offsetYDp, sc) },
        onResetTransform = { onTransform(0f, 0f, 1f) },
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = inkColor.copy(alpha = 0.03f),
            modifier = Modifier
                .fillMaxWidth(safeScale.coerceAtMost(1f))
                .align(Alignment.Center)
                .border(if (isActive) 1.5.dp else 0.7.dp, if (isActive) MaterialTheme.colorScheme.primary else mutedInkColor.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                .clickable(onClick = onSelect),
        ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${block.title}  •  ${block.diagramType.label}", style = MaterialTheme.typography.titleSmall, color = inkColor, modifier = Modifier.weight(1f))
                if (isActive) {
                    IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, "Edit diagram", modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)) }
                }
            }
            when (block.diagramType) {
                DiagramType.SWOT -> {
                    val items = block.nodes.take(4)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items.chunked(2).forEachIndexed { rIdx, pair ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                pair.forEachIndexed { cIdx, label ->
                                    val c = Color(ChartPaletteColors[(rIdx * 2 + cIdx) % ChartPaletteColors.size])
                                    Box(
                                        modifier = Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(8.dp)).background(c.copy(alpha = 0.16f)).border(1.dp, c, RoundedCornerShape(8.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) { Text(label, style = MaterialTheme.typography.labelMedium, color = inkColor, maxLines = 2, textAlign = TextAlign.Center) }
                                }
                            }
                        }
                    }
                }
                DiagramType.HIERARCHY -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        block.nodes.firstOrNull()?.let { root ->
                            Box(Modifier.clip(RoundedCornerShape(8.dp)).background(accent).padding(horizontal = 18.dp, vertical = 8.dp)) {
                                Text(root, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (block.nodes.size > 1) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                block.nodes.drop(1).forEach { child ->
                                    Box(
                                        Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(accent.copy(alpha = 0.15f)).border(1.dp, accent, RoundedCornerShape(8.dp)).padding(vertical = 8.dp, horizontal = 4.dp),
                                        contentAlignment = Alignment.Center,
                                    ) { Text(child, color = inkColor, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                }
                            }
                        }
                    }
                }
                else -> {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        block.nodes.forEachIndexed { idx, node ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(if (block.diagramType == DiagramType.CYCLE) 20.dp else 8.dp))
                                    .background(accent.copy(alpha = 0.9f - (idx * 0.12f).coerceAtMost(0.45f)))
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(node, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                            }
                            if (idx < block.nodes.lastIndex) {
                                Icon(Icons.Outlined.ArrowForward, null, tint = accent, modifier = Modifier.size(14.dp))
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
fun EquationBlockItem(
    block: DocBlock.Equation,
    isActive: Boolean,
    inkColor: Color,
    mutedInkColor: Color,
    onSelect: () -> Unit,
    onDoubleTapEdit: () -> Unit = {},
    onTransform: (offsetXDp: Float, offsetYDp: Float, scale: Float) -> Unit = { _, _, _ -> },
) {
    val primary = MaterialTheme.colorScheme.primary
    val effectiveInk = Color(resolveEquationInkColor(block.boxStyle, block.variant, block.inkColorArgb))
    val effectiveMuted = if (block.boxStyle == EquationBoxStyle.DARK_NOTE || block.variant.isDarkDefault) Color(0xFFB4C0D2) else mutedInkColor
    val safeScale = block.scale.coerceIn(0.35f, 3.5f)
    val baseSp = (if (block.isCompact) 14.5f else 17.5f) * safeScale
    val borderW = block.borderWidthDp.coerceIn(0.3f, 8f).dp
    val horizAlign = when (block.align) {
        EquationAlign.LEFT -> Alignment.Start
        EquationAlign.CENTER -> Alignment.CenterHorizontally
        EquationAlign.RIGHT -> Alignment.End
    }
    val rowArrangement = when (block.align) {
        EquationAlign.LEFT -> Arrangement.Start
        EquationAlign.CENTER -> Arrangement.Center
        EquationAlign.RIGHT -> Arrangement.End
    }
    val hasBox = block.boxStyle != EquationBoxStyle.NONE
    val outerPadV = if (block.tightPadding) 0.dp else if (block.isCompact) 2.dp else 5.dp

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = outerPadV),
    ) {
        val innerMaxW = (maxWidth.value - if (hasBox && !block.tightPadding) 24f else 4f).coerceAtLeast(80f)
        val boxMod = when (block.boxStyle) {
            EquationBoxStyle.NONE -> if (block.variant.isDarkDefault) {
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF101319))
                    .border(0.9.dp, Color(0xFF2B3240), RoundedCornerShape(10.dp))
            } else Modifier
            EquationBoxStyle.DARK_NOTE -> Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF101319))
                .border(1.dp, Color(0xFF2B3240), RoundedCornerShape(10.dp))
            EquationBoxStyle.SEPIA_BOOK -> Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFF8F1E1))
                .border(1.dp, Color(0xFFD9C7A8), RoundedCornerShape(8.dp))
            EquationBoxStyle.SOFT_CARD -> Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(primary.copy(alpha = 0.06f))
            EquationBoxStyle.THIN_BORDER -> Modifier
                .clip(RoundedCornerShape(8.dp))
                .border(borderW, primary.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            EquationBoxStyle.HIGHLIGHT_TINT -> Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(primary.copy(alpha = 0.11f))
                .border(borderW, primary.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            EquationBoxStyle.LEFT_ACCENT -> Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(primary.copy(alpha = 0.05f))
        }
        val activeRing = if (isActive) {
            Modifier.border(1.2.dp, primary.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
        } else Modifier

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = rowArrangement,
        ) {
            InlineMovableResizableWrapper(
                isActive = isActive,
                offsetXDp = block.offsetXDp,
                offsetYDp = block.offsetYDp,
                scaleValue = safeScale,
                scaleMin = 0.35f,
                scaleMax = 3.5f,
                onMoveChange = { ox, oy -> onTransform(ox, oy, safeScale) },
                onScaleChange = { sc -> onTransform(block.offsetXDp, block.offsetYDp, sc) },
                onResetTransform = { onTransform(0f, 0f, 1f) },
            ) {
                Box(
                    modifier = Modifier
                        .then(boxMod)
                        .then(activeRing)
                        .clickable(onClick = onSelect)
                        .padding(
                            horizontal = when {
                                block.tightPadding -> 2.dp
                                hasBox -> 12.dp
                                isActive -> 4.dp
                                else -> 1.dp
                            },
                            vertical = when {
                                block.tightPadding -> 1.dp
                                hasBox -> if (block.isCompact) 6.dp else 10.dp
                                isActive -> 2.dp
                                else -> 1.dp
                            },
                        ),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (block.boxStyle == EquationBoxStyle.LEFT_ACCENT) {
                            Box(
                                modifier = Modifier
                                    .width((borderW.value.coerceAtLeast(2f)).dp)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(primary),
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Column(horizontalAlignment = horizAlign) {
                            if (block.label.isNotBlank()) {
                                Text(
                                    text = block.label,
                                    fontSize = (12.5f * safeScale.coerceIn(0.6f, 1.5f)).sp,
                                    color = effectiveMuted,
                                    modifier = Modifier.padding(bottom = 2.dp),
                                )
                            }
                            MathEquationView(
                                formula = block.formula,
                                color = effectiveInk,
                                fontSizeSp = baseSp,
                                align = block.align,
                                autoWrap = block.autoWrap,
                                maxWidthDp = innerMaxW,
                                wrapContentWidth = true,
                                variant = block.variant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QrBarcodeBlockItem(
    block: DocBlock.CodeBlockQr,
    isActive: Boolean,
    mutedInkColor: Color,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
    onTransform: (offsetXDp: Float, offsetYDp: Float, scale: Float) -> Unit = { _, _, _ -> },
) {
    var bmp by remember(block.payload, block.isQr) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(block.payload, block.isQr) {
        bmp = withContext(Dispatchers.Default) {
            if (block.isQr) BarcodeQrEngine.generateQrBitmap(block.payload, 8)
            else BarcodeQrEngine.generateCode128Bitmap(block.payload, 130, 3)
        }
    }
    val safeScale = block.blockScale.coerceIn(0.45f, 1.8f)

    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        InlineMovableResizableWrapper(
            isActive = isActive,
            offsetXDp = block.offsetXDp,
            offsetYDp = block.offsetYDp,
            scaleValue = safeScale,
            scaleMin = 0.45f,
            scaleMax = 1.8f,
            onMoveChange = { ox, oy -> onTransform(ox, oy, safeScale) },
            onScaleChange = { sc -> onTransform(block.offsetXDp, block.offsetYDp, sc) },
            onResetTransform = { onTransform(0f, 0f, 1f) },
        ) {
            Column(
                modifier = Modifier.clickable(onClick = onSelect),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                bmp?.let { b ->
                    Image(
                        bitmap = b.asImageBitmap(),
                        contentDescription = if (block.isQr) "QR Code" else "Barcode",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .let {
                                if (block.isQr) it.size((138f * safeScale).coerceIn(58f, 260f).dp)
                                else it.width((240f * safeScale).coerceIn(110f, 340f).dp).height((82f * safeScale).coerceIn(42f, 140f).dp)
                            }
                            .clip(RoundedCornerShape(6.dp))
                            .border(if (isActive) 1.5.dp else 0.7.dp, if (isActive) MaterialTheme.colorScheme.primary else mutedInkColor.copy(alpha = 0.25f), RoundedCornerShape(6.dp)),
                    )
                }
                if (block.caption.isNotBlank()) {
                    Text(block.caption, fontSize = 11.5.sp, color = mutedInkColor, modifier = Modifier.padding(top = 4.dp))
                }
                if (isActive) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.DeleteOutline, "Delete code", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun CoverPageBlockItem(
    block: DocBlock.CoverPage,
    isActive: Boolean,
    inkColor: Color,
    mutedInkColor: Color,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val accent = Color(block.accentArgb)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = inkColor.copy(alpha = 0.03f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .border(if (isActive) 1.5.dp else 1.dp, if (isActive) MaterialTheme.colorScheme.primary else accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .clickable(onClick = onSelect),
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(230.dp)) {
            if (block.style in setOf(CoverStyle.MODERN_SLATE, CoverStyle.CORPORATE, CoverStyle.CREATIVE)) {
                Box(modifier = Modifier.width(34.dp).height(230.dp).background(accent))
            } else {
                Box(modifier = Modifier.fillMaxWidth().height(8.dp).background(accent))
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (block.style in setOf(CoverStyle.MODERN_SLATE, CoverStyle.CORPORATE, CoverStyle.CREATIVE)) 50.dp else 24.dp, end = 20.dp, top = 36.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(block.title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = inkColor)
                    Text(block.subtitle, fontSize = 14.sp, color = accent)
                }
                Spacer(Modifier.height(48.dp))
                Column {
                    Text(block.author, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = inkColor)
                    if (block.dateText.isNotBlank()) Text(block.dateText, fontSize = 11.5.sp, color = mutedInkColor)
                }
            }
            if (isActive) {
                Row(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                    IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, "Edit cover", modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, "Delete cover", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }
}

@Composable
fun TocBlockItem(
    block: DocBlock.TableOfContents,
    allBlocks: List<DocBlock>,
    isActive: Boolean,
    inkColor: Color,
    mutedInkColor: Color,
    onJump: (String) -> Unit,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    val headings = remember(allBlocks) {
        allBlocks.filterIsInstance<DocBlock.Paragraph>().filter {
            it.text.isNotBlank() && it.kind in setOf(ParagraphKind.TITLE, ParagraphKind.HEADING_1, ParagraphKind.HEADING_2, ParagraphKind.HEADING_3)
        }
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .border(if (isActive) 1.5.dp else 0.7.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .clickable(onClick = onSelect),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(block.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                if (isActive) IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, "Delete TOC", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)) }
            }
            HorizontalDivider(thickness = 0.6.dp, color = mutedInkColor.copy(alpha = 0.25f))
            if (headings.isEmpty()) {
                Text("—", color = mutedInkColor, fontSize = 12.sp)
            } else {
                headings.forEachIndexed { idx, h ->
                    val indent = when (h.kind) { ParagraphKind.HEADING_2 -> 14.dp; ParagraphKind.HEADING_3 -> 28.dp; else -> 0.dp }
                    Row(modifier = Modifier.fillMaxWidth().clickable { onJump(h.id) }.padding(start = indent, top = 3.dp, bottom = 3.dp)) {
                        Text(h.text, fontSize = 12.5.sp, color = inkColor, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("${(idx / 3) + 1}", fontSize = 11.sp, color = mutedInkColor)
                    }
                }
            }
        }
    }
}

@Composable
fun ListOfFiguresBlockItem(
    block: DocBlock.ListOfFigures,
    allBlocks: List<DocBlock>,
    isActive: Boolean,
    inkColor: Color,
    mutedInkColor: Color,
    onJump: (String) -> Unit,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    val entries = remember(allBlocks) {
        allBlocks.mapNotNull { b ->
            when (b) {
                is DocBlock.Chart -> b.id to "Chart: ${b.title}"
                is DocBlock.Diagram -> b.id to "Diagram: ${b.title}"
                is DocBlock.Table -> b.id to "Table (${b.rows.size}×${b.rows.firstOrNull()?.size ?: 0})"
                is DocBlock.Image -> b.id to "Figure: ${b.caption.ifBlank { "Image" }}"
                else -> null
            }
        }
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = inkColor.copy(alpha = 0.03f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .border(if (isActive) 1.5.dp else 0.7.dp, mutedInkColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .clickable(onClick = onSelect),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(block.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                if (isActive) IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)) }
            }
            entries.forEach { (id, lbl) ->
                Text("• $lbl", fontSize = 12.sp, color = inkColor, modifier = Modifier.fillMaxWidth().clickable { onJump(id) }.padding(vertical = 2.dp))
            }
        }
    }
}

@Composable
fun BibliographyBlockItem(
    block: DocBlock.Bibliography,
    citations: List<CitationEntity>,
    isActive: Boolean,
    inkColor: Color,
    mutedInkColor: Color,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = inkColor.copy(alpha = 0.03f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .border(if (isActive) 1.5.dp else 0.7.dp, mutedInkColor.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
            .clickable(onClick = onSelect),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${block.title} (${block.style.label})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                if (isActive) IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)) }
            }
            citations.forEachIndexed { idx, c ->
                val formatted = when (block.style) {
                    CitationStyle.IEEE -> "[${idx + 1}] ${c.author}, \"${c.title},\" ${c.source}, ${c.year}."
                    CitationStyle.MLA -> "${c.author}. \"${c.title}.\" ${c.source}, ${c.year}."
                    CitationStyle.APA -> "${c.author} (${c.year}). ${c.title}. ${c.source}"
                }
                Text(formatted, fontSize = 12.sp, color = inkColor, modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    }
}
