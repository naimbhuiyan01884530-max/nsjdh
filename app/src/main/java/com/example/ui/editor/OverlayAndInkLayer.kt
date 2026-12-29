package com.example.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EditorToolMode
import com.example.data.model.InkStroke
import com.example.data.model.InkTool
import com.example.data.model.NormalizedPoint
import com.example.data.model.OverlayKind
import com.example.data.model.PageBorderStyle
import com.example.data.model.PageOverlayItem
import com.example.data.model.StationeryStyle
import com.example.data.util.ImageHelper
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun StationeryAndBorderBackground(
    stationery: StationeryStyle,
    borderStyle: PageBorderStyle,
    borderColor: Color,
    borderWidthDp: Float,
    showGridlines: Boolean,
    isDarkPaper: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val lineCol = if (isDarkPaper) Color(0x28B4C3DC) else Color(0x3C6482AA)
        when (stationery) {
            StationeryStyle.RULED -> {
                var yy = 28.dp.toPx()
                while (yy < size.height) { drawLine(lineCol, Offset(14.dp.toPx(), yy), Offset(size.width - 14.dp.toPx(), yy), 1f); yy += 28.dp.toPx() }
            }
            StationeryStyle.COLLEGE_RULED -> {
                var yy = 24.dp.toPx()
                while (yy < size.height) { drawLine(lineCol, Offset(10.dp.toPx(), yy), Offset(size.width - 10.dp.toPx(), yy), 1f); yy += 22.dp.toPx() }
                drawLine(Color(0x45BE5A5A), Offset(42.dp.toPx(), 0f), Offset(42.dp.toPx(), size.height), 1.4f)
            }
            StationeryStyle.GRID -> {
                val step = 22.dp.toPx()
                var yy = step; while (yy < size.height) { drawLine(lineCol, Offset(0f, yy), Offset(size.width, yy), 0.9f); yy += step }
                var xx = step; while (xx < size.width) { drawLine(lineCol, Offset(xx, 0f), Offset(xx, size.height), 0.9f); xx += step }
            }
            StationeryStyle.DOT_GRID -> {
                val step = 22.dp.toPx()
                var yy = step; while (yy < size.height) { var xx = step; while (xx < size.width) { drawCircle(lineCol, 1.4.dp.toPx(), Offset(xx, yy)); xx += step }; yy += step }
            }
            StationeryStyle.CORNELL -> {
                drawLine(lineCol, Offset(size.width * 0.28f, 0f), Offset(size.width * 0.28f, size.height * 0.82f), 1.5f)
                drawLine(lineCol, Offset(0f, size.height * 0.82f), Offset(size.width, size.height * 0.82f), 1.5f)
                var yy = 28.dp.toPx(); while (yy < size.height * 0.82f) { drawLine(lineCol.copy(alpha = 0.14f), Offset(0f, yy), Offset(size.width, yy), 1f); yy += 24.dp.toPx() }
            }
            StationeryStyle.MUSIC_STAFF -> {
                var yy = 24.dp.toPx()
                while (yy < size.height - 40.dp.toPx()) {
                    repeat(5) { k -> drawLine(lineCol, Offset(12.dp.toPx(), yy + k * 6.dp.toPx()), Offset(size.width - 12.dp.toPx(), yy + k * 6.dp.toPx()), 1f) }
                    yy += 62.dp.toPx()
                }
            }
            StationeryStyle.BLANK -> Unit
        }
        if (showGridlines) {
            val gStep = 32.dp.toPx()
            val gCol = Color(0x1E2B579A)
            var x = gStep; while (x < size.width) { drawLine(gCol, Offset(x, 0f), Offset(x, size.height), 0.7f); x += gStep }
            var y = gStep; while (y < size.height) { drawLine(gCol, Offset(0f, y), Offset(size.width, y), 0.7f); y += gStep }
        }
        if (borderStyle != PageBorderStyle.NONE) {
            val ins = 6.dp.toPx()
            val sw = (if (borderStyle == PageBorderStyle.THICK) borderWidthDp * 2f else borderWidthDp).dp.toPx()
            val pe = if (borderStyle == PageBorderStyle.DASHED) PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f) else null
            drawRect(borderColor, Offset(ins, ins), Size(size.width - ins * 2, size.height - ins * 2), style = Stroke(width = sw, pathEffect = pe))
            if (borderStyle == PageBorderStyle.DOUBLE) {
                val i2 = ins + 5.dp.toPx()
                drawRect(borderColor, Offset(i2, i2), Size(size.width - i2 * 2, size.height - i2 * 2), style = Stroke(width = sw * 0.6f))
            }
        }
    }
}

@Composable
fun PageInkAndOverlayLayer(
    pageIndex: Int,
    toolMode: EditorToolMode,
    inkStrokes: List<InkStroke>,
    overlays: List<PageOverlayItem>,
    selectedOverlayId: String?,
    activeInkTool: InkTool,
    activeInkColor: Int,
    activeInkWidth: Float,
    activeInkOpacity: Float,
    onAddStroke: (InkStroke) -> Unit,
    onEraseAt: (NormalizedPoint) -> Unit,
    onSelectOverlay: (String?) -> Unit,
    onUpdateOverlay: (PageOverlayItem) -> Unit,
    onDeleteOverlay: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pageStrokes = remember(inkStrokes, pageIndex) { inkStrokes.filter { it.pageIndex == pageIndex } }
    val pageOverlays = remember(overlays, pageIndex) { overlays.filter { it.pageIndex == pageIndex }.sortedBy { it.zIndex } }
    var livePoints by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }

    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val boxW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val boxH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        // Draggable Floating Overlays
        pageOverlays.forEach { item ->
            OverlayItemBox(
                item = item,
                parentW = boxW,
                parentH = boxH,
                interactive = toolMode != EditorToolMode.INK,
                isSelected = selectedOverlayId == item.id,
                onSelect = { onSelectOverlay(item.id) },
                onUpdate = onUpdateOverlay,
                onDelete = { onDeleteOverlay(item.id) },
            )
        }

        // Hardware-accelerated Ink Drawing Surface
        val inkModifier = if (toolMode == EditorToolMode.INK) {
            Modifier
                .fillMaxSize()
                .pointerInput(pageIndex, activeInkTool, activeInkColor, activeInkWidth, activeInkOpacity, boxW, boxH) {
                    detectDragGestures(
                        onDragStart = { start ->
                            val pt = NormalizedPoint((start.x / boxW).coerceIn(0f, 1f), (start.y / boxH).coerceIn(0f, 1f))
                            if (activeInkTool == InkTool.ERASER) onEraseAt(pt)
                            else livePoints = listOf(pt)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val pt = NormalizedPoint((change.position.x / boxW).coerceIn(0f, 1f), (change.position.y / boxH).coerceIn(0f, 1f))
                            if (activeInkTool == InkTool.ERASER) onEraseAt(pt)
                            else livePoints = livePoints + pt
                        },
                        onDragEnd = {
                            if (activeInkTool != InkTool.ERASER && livePoints.size >= 2) {
                                onAddStroke(
                                    InkStroke(
                                        pageIndex = pageIndex,
                                        points = livePoints,
                                        colorArgb = activeInkColor,
                                        widthPx = activeInkWidth,
                                        opacity = activeInkOpacity,
                                        tool = activeInkTool,
                                    )
                                )
                            }
                            livePoints = emptyList()
                        },
                        onDragCancel = { livePoints = emptyList() },
                    )
                }
        } else {
            Modifier.fillMaxSize()
        }

        Canvas(modifier = inkModifier) {
            for (s in pageStrokes) {
                if (s.points.size < 2 || s.tool == InkTool.ERASER) continue
                val path = Path().apply {
                    moveTo(s.points.first().x * size.width, s.points.first().y * size.height)
                    s.points.drop(1).forEach { lineTo(it.x * size.width, it.y * size.height) }
                }
                val effAlpha = s.opacity * if (s.tool == InkTool.HIGHLIGHTER) 0.42f else 1f
                drawPath(
                    path = path,
                    color = Color(s.colorArgb).copy(alpha = effAlpha.coerceIn(0.05f, 1f)),
                    style = Stroke(
                        width = s.widthPx.coerceIn(1.5f, 40f),
                        cap = if (s.tool == InkTool.HIGHLIGHTER) StrokeCap.Square else StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
            if (livePoints.size >= 2) {
                val path = Path().apply {
                    moveTo(livePoints.first().x * size.width, livePoints.first().y * size.height)
                    livePoints.drop(1).forEach { lineTo(it.x * size.width, it.y * size.height) }
                }
                val effAlpha = activeInkOpacity * if (activeInkTool == InkTool.HIGHLIGHTER) 0.42f else 1f
                drawPath(
                    path = path,
                    color = Color(activeInkColor).copy(alpha = effAlpha.coerceIn(0.05f, 1f)),
                    style = Stroke(
                        width = activeInkWidth,
                        cap = if (activeInkTool == InkTool.HIGHLIGHTER) StrokeCap.Square else StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
        }
    }
}

@Composable
private fun OverlayItemBox(
    item: PageOverlayItem,
    parentW: Float,
    parentH: Float,
    interactive: Boolean,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onUpdate: (PageOverlayItem) -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    var bmp by remember(item.fileName) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.fileName) {
        item.fileName?.let { bmp = ImageHelper.loadBitmap(context, it, 900) }
    }

    var dragX by remember(item.id, item.xFrac) { mutableStateOf(item.xFrac) }
    var dragY by remember(item.id, item.yFrac) { mutableStateOf(item.yFrac) }
    var sizeW by remember(item.id, item.wFrac) { mutableStateOf(item.wFrac) }
    var sizeH by remember(item.id, item.hFrac) { mutableStateOf(item.hFrac) }

    val density = LocalDensity.current
    val wDp = with(density) { (sizeW * parentW).toDp() }.coerceAtLeast(36.dp)
    val hDp = with(density) { (sizeH * parentH).toDp() }.coerceAtLeast(28.dp)

    Box(
        modifier = Modifier
            .offset { IntOffset((dragX * parentW).roundToInt(), (dragY * parentH).roundToInt()) }
            .size(wDp, hDp)
            .rotate(item.rotationDeg)
            .alpha(item.opacity.coerceIn(0.1f, 1f))
            .let { mod ->
                if (interactive && !item.locked) {
                    mod
                        .clickable(onClick = onSelect)
                        .pointerInput(item.id, item.locked, parentW, parentH) {
                            detectDragGestures(
                                onDragStart = { onSelect() },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragX = (dragX + amount.x / parentW).coerceIn(0f, (1f - sizeW).coerceAtLeast(0f))
                                    dragY = (dragY + amount.y / parentH).coerceIn(0f, (1f - sizeH).coerceAtLeast(0f))
                                },
                                onDragEnd = { onUpdate(item.copy(xFrac = dragX, yFrac = dragY)) },
                            )
                        }
                } else if (interactive) {
                    mod.clickable(onClick = onSelect)
                } else mod
            }
            .let { mod ->
                if (isSelected) mod.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
                else mod
            },
    ) {
        when (item.kind) {
            OverlayKind.REDACTION -> Box(Modifier.fillMaxSize().background(Color.Black))
            OverlayKind.SIGNATURE, OverlayKind.IMAGE -> {
                bmp?.let { b ->
                    Image(bitmap = b.asImageBitmap(), contentDescription = item.kind.label, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
            }
            OverlayKind.STAMP -> {
                Box(
                    Modifier.fillMaxSize().border(2.dp, Color(item.strokeArgb), RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(item.text.uppercase(), color = Color(item.strokeArgb), fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                }
            }
            OverlayKind.TEXT_BOX, OverlayKind.STICKY_NOTE, OverlayKind.CALLOUT -> {
                val bg = if (item.kind == OverlayKind.STICKY_NOTE && (item.fillArgb ushr 24) == 0) Color(0xFFFFF4B8) else Color(item.fillArgb)
                Box(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)).background(bg).border(1.2.dp, Color(item.strokeArgb), RoundedCornerShape(8.dp)).padding(6.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(item.text.ifBlank { item.kind.label }, fontSize = 12.sp, color = Color(item.textColorArgb), textAlign = TextAlign.Start)
                }
            }
            else -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = item.strokeWidthDp.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val sc = Color(item.strokeArgb)
                    val fc = Color(item.fillArgb)
                    val hasFill = (item.fillArgb ushr 24) > 0
                    when (item.kind) {
                        OverlayKind.RECT -> { if (hasFill) drawRect(fc); drawRect(sc, style = stroke) }
                        OverlayKind.ROUNDED_RECT -> { if (hasFill) drawRoundRect(fc, cornerRadius = CornerRadius(12.dp.toPx())); drawRoundRect(sc, cornerRadius = CornerRadius(12.dp.toPx()), style = stroke) }
                        OverlayKind.CIRCLE -> { if (hasFill) drawOval(fc); drawOval(sc, style = stroke) }
                        OverlayKind.TRIANGLE -> {
                            val p = Path().apply { moveTo(size.width / 2f, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
                            if (hasFill) drawPath(p, fc); drawPath(p, sc, style = stroke)
                        }
                        OverlayKind.DIAMOND -> {
                            val p = Path().apply { moveTo(size.width / 2f, 0f); lineTo(size.width, size.height / 2f); lineTo(size.width / 2f, size.height); lineTo(0f, size.height / 2f); close() }
                            if (hasFill) drawPath(p, fc); drawPath(p, sc, style = stroke)
                        }
                        OverlayKind.STAR -> {
                            val p = Path()
                            val cx = size.width / 2f; val cy = size.height / 2f
                            for (i in 0 until 10) {
                                val a = Math.toRadians(-90.0 + i * 36.0)
                                val f = if (i % 2 == 0) 1f else 0.44f
                                val x = cx + (cos(a) * cx * f).toFloat()
                                val y = cy + (sin(a) * cy * f).toFloat()
                                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                            }
                            p.close()
                            if (hasFill) drawPath(p, fc); drawPath(p, sc, style = stroke)
                        }
                        OverlayKind.ARROW -> {
                            drawLine(sc, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = stroke.width)
                            val h = minOf(size.height * 0.4f, 14.dp.toPx())
                            drawLine(sc, Offset(size.width, size.height / 2f), Offset(size.width - h, size.height / 2f - h * 0.7f), strokeWidth = stroke.width)
                            drawLine(sc, Offset(size.width, size.height / 2f), Offset(size.width - h, size.height / 2f + h * 0.7f), strokeWidth = stroke.width)
                        }
                        OverlayKind.LINE -> drawLine(sc, Offset(0f, size.height), Offset(size.width, 0f), strokeWidth = stroke.width)
                        else -> Unit
                    }
                }
            }
        }

        // Selection Controls (Lock / Delete / Corner Resize Handle)
        if (isSelected && interactive) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(y = (-26).dp),
            ) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                    Icon(
                        imageVector = if (item.locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                        contentDescription = "Lock",
                        modifier = Modifier.size(22.dp).clickable { onUpdate(item.copy(locked = !item.locked)) }.padding(3.dp),
                    )
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.errorContainer, shadowElevation = 2.dp, modifier = Modifier.padding(start = 4.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Delete overlay",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(22.dp).clickable(onClick = onDelete).padding(3.dp),
                    )
                }
            }

            if (!item.locked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .pointerInput(item.id, parentW, parentH) {
                            detectDragGestures(
                                onDrag = { change, amount ->
                                    change.consume()
                                    sizeW = (sizeW + amount.x / parentW).coerceIn(0.08f, 0.96f)
                                    sizeH = (sizeH + amount.y / parentH).coerceIn(0.05f, 0.85f)
                                },
                                onDragEnd = { onUpdate(item.copy(wFrac = sizeW, hFrac = sizeH)) },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.OpenWith, "Resize", tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
        }
    }
}
