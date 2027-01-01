package com.example.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ArrowHeadStyle
import com.example.data.model.EditorToolMode
import com.example.data.model.InkStroke
import com.example.data.model.InkTool
import com.example.data.model.NormalizedPoint
import com.example.data.model.OverlayKind
import com.example.data.model.OverlayMaskShape
import com.example.data.model.PageBorderStyle
import com.example.data.model.PageOverlayItem
import com.example.data.model.StationeryStyle
import com.example.data.model.StrokeDashStyle
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.util.ImageHelper
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class SnapGuideState(
    val verticalCenter: Boolean = false,
    val horizontalCenter: Boolean = false,
    val snapXFrac: Float? = null,
    val snapYFrac: Float? = null,
)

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
        val unit = size.width / 595f // scale relative to A4 width pt for 1:1 visual parity across zooms
        when (stationery) {
            StationeryStyle.RULED -> {
                val step = 26f * unit
                var yy = step * 1.4f
                while (yy < size.height) { drawLine(lineCol, Offset(18f * unit, yy), Offset(size.width - 18f * unit, yy), 1f); yy += step }
            }
            StationeryStyle.COLLEGE_RULED -> {
                val step = 20f * unit
                var yy = step * 1.5f
                while (yy < size.height) { drawLine(lineCol, Offset(14f * unit, yy), Offset(size.width - 14f * unit, yy), 1f); yy += step }
                drawLine(Color(0x45BE5A5A), Offset(52f * unit, 0f), Offset(52f * unit, size.height), 1.4f)
            }
            StationeryStyle.GRID -> {
                val step = 22f * unit
                var yy = step; while (yy < size.height) { drawLine(lineCol, Offset(0f, yy), Offset(size.width, yy), 0.9f); yy += step }
                var xx = step; while (xx < size.width) { drawLine(lineCol, Offset(xx, 0f), Offset(xx, size.height), 0.9f); xx += step }
            }
            StationeryStyle.DOT_GRID -> {
                val step = 22f * unit
                var yy = step; while (yy < size.height) { var xx = step; while (xx < size.width) { drawCircle(lineCol, (1.5f * unit).coerceAtLeast(1f), Offset(xx, yy)); xx += step }; yy += step }
            }
            StationeryStyle.CORNELL -> {
                drawLine(lineCol, Offset(size.width * 0.28f, 0f), Offset(size.width * 0.28f, size.height * 0.82f), 1.5f)
                drawLine(lineCol, Offset(0f, size.height * 0.82f), Offset(size.width, size.height * 0.82f), 1.5f)
                val step = 22f * unit
                var yy = step * 1.4f; while (yy < size.height * 0.82f) { drawLine(lineCol.copy(alpha = 0.14f), Offset(0f, yy), Offset(size.width, yy), 1f); yy += step }
            }
            StationeryStyle.MUSIC_STAFF -> {
                var yy = 32f * unit
                while (yy < size.height - 40f * unit) {
                    repeat(5) { k -> drawLine(lineCol, Offset(18f * unit, yy + k * 6f * unit), Offset(size.width - 18f * unit, yy + k * 6f * unit), 1f) }
                    yy += 62f * unit
                }
            }
            StationeryStyle.BLANK -> Unit
        }
        if (showGridlines) {
            val gStep = 36f * unit
            val gCol = Color(0x202B579A)
            var x = gStep; while (x < size.width) { drawLine(gCol, Offset(x, 0f), Offset(x, size.height), 0.75f); x += gStep }
            var y = gStep; while (y < size.height) { drawLine(gCol, Offset(0f, y), Offset(size.width, y), 0.75f); y += gStep }
        }
        if (borderStyle != PageBorderStyle.NONE) {
            val ins = 12f * unit
            val sw = (if (borderStyle == PageBorderStyle.THICK) borderWidthDp * 2f else borderWidthDp) * unit
            val pe = if (borderStyle == PageBorderStyle.DASHED) PathEffect.dashPathEffect(floatArrayOf(12f * unit, 8f * unit), 0f) else null
            drawRect(borderColor, Offset(ins, ins), Size(size.width - ins * 2, size.height - ins * 2), style = Stroke(width = sw.coerceAtLeast(1f), pathEffect = pe))
            if (borderStyle == PageBorderStyle.DOUBLE) {
                val i2 = ins + 5f * unit
                drawRect(borderColor, Offset(i2, i2), Size(size.width - i2 * 2, size.height - i2 * 2), style = Stroke(width = (sw * 0.6f).coerceAtLeast(0.8f)))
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
    snapEnabled: Boolean = true,
    marginLeftFrac: Float = 0.09f,
    marginRightFrac: Float = 0.91f,
    activeInkTool: InkTool,
    activeInkColor: Int,
    activeInkWidth: Float,
    activeInkOpacity: Float,
    straightLineSnap: Boolean = false,
    onAddStroke: (InkStroke) -> Unit,
    onEraseAt: (NormalizedPoint) -> Unit,
    onSelectOverlay: (String?) -> Unit,
    onUpdateOverlay: (PageOverlayItem) -> Unit,
    freeTextMode: Boolean = false,
    onPlaceFreeTextAt: ((Float, Float) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val pageStrokes = remember(inkStrokes, pageIndex) { inkStrokes.filter { it.pageIndex == pageIndex } }
    val pageOverlays = remember(overlays, pageIndex) { overlays.filter { it.pageIndex == pageIndex }.sortedBy { it.zIndex } }
    var livePoints by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }
    var snapGuides by remember { mutableStateOf(SnapGuideState()) }

    val latestAddStroke by rememberUpdatedState(onAddStroke)
    val latestEraseAt by rememberUpdatedState(onEraseAt)
    val latestInkTool by rememberUpdatedState(activeInkTool)
    val latestInkColor by rememberUpdatedState(activeInkColor)
    val latestInkWidth by rememberUpdatedState(activeInkWidth)
    val latestInkOpacity by rememberUpdatedState(activeInkOpacity)
    val latestStraightLine by rememberUpdatedState(straightLineSnap)

    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val boxW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val boxH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        // Tap empty area to deselect overlay when in OVERLAY mode
        if (toolMode == EditorToolMode.OVERLAY && selectedOverlayId != null && !freeTextMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { onSelectOverlay(null) }
                    },
            )
        }

        // MS Word-style Click-Anywhere-to-Type overlay
        if (freeTextMode && onPlaceFreeTextAt != null) {
            val latestPlace by rememberUpdatedState(onPlaceFreeTextAt)
            val tint = MaterialTheme.colorScheme.primary
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tint.copy(alpha = 0.04f))
                    .pointerInput(pageIndex, boxW, boxH) {
                        detectTapGestures { off ->
                            latestPlace(
                                (off.x / boxW).coerceIn(0.02f, 0.92f),
                                (off.y / boxH).coerceIn(0.02f, 0.92f),
                            )
                        }
                    },
                contentAlignment = Alignment.TopCenter,
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tint,
                    shadowElevation = 3.dp,
                    modifier = Modifier.padding(top = 12.dp),
                ) {
                    Text(
                        text = "Tap anywhere to type",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }
        }

        // Draggable / Resizable / Rotatable Floating Overlays
        pageOverlays.forEach { item ->
            OverlayItemBox(
                item = item,
                parentW = boxW,
                parentH = boxH,
                interactive = toolMode != EditorToolMode.INK,
                isSelected = selectedOverlayId == item.id,
                snapEnabled = snapEnabled,
                marginLeftFrac = marginLeftFrac,
                marginRightFrac = marginRightFrac,
                onSelect = { onSelectOverlay(item.id) },
                onUpdate = onUpdateOverlay,
                onGuidesChange = { snapGuides = it },
            )
        }

        // Smart Snap-to-Center & Margin Guide Crosshairs
        if (snapGuides.verticalCenter || snapGuides.horizontalCenter || snapGuides.snapXFrac != null || snapGuides.snapYFrac != null) {
            val guideColor = MaterialTheme.colorScheme.primary
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                if (snapGuides.verticalCenter) {
                    drawLine(guideColor.copy(alpha = 0.8f), Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 1.6f, pathEffect = dash)
                }
                if (snapGuides.horizontalCenter) {
                    drawLine(guideColor.copy(alpha = 0.8f), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 1.6f, pathEffect = dash)
                }
                snapGuides.snapXFrac?.let { xf ->
                    drawLine(guideColor.copy(alpha = 0.55f), Offset(xf * size.width, 0f), Offset(xf * size.width, size.height), 1.2f, pathEffect = dash)
                }
                snapGuides.snapYFrac?.let { yf ->
                    drawLine(guideColor.copy(alpha = 0.55f), Offset(0f, yf * size.height), Offset(size.width, yf * size.height), 1.2f, pathEffect = dash)
                }
            }
        }

        // Hardware-accelerated Ink Drawing Surface
        val inkModifier = if (toolMode == EditorToolMode.INK) {
            Modifier
                .fillMaxSize()
                .pointerInput(pageIndex, boxW, boxH) {
                    detectDragGestures(
                        onDragStart = { start ->
                            val pt = NormalizedPoint((start.x / boxW).coerceIn(0f, 1f), (start.y / boxH).coerceIn(0f, 1f))
                            if (latestInkTool == InkTool.ERASER) latestEraseAt(pt)
                            else livePoints = listOf(pt)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val pt = NormalizedPoint((change.position.x / boxW).coerceIn(0f, 1f), (change.position.y / boxH).coerceIn(0f, 1f))
                            if (latestInkTool == InkTool.ERASER) {
                                latestEraseAt(pt)
                            } else if (latestStraightLine && livePoints.isNotEmpty()) {
                                val start = livePoints.first()
                                val dx = abs(pt.x - start.x)
                                val dy = abs(pt.y - start.y)
                                val snapped = when {
                                    dy < dx * 0.08f -> NormalizedPoint(pt.x, start.y)
                                    dx < dy * 0.08f -> NormalizedPoint(start.x, pt.y)
                                    else -> pt
                                }
                                livePoints = listOf(start, snapped)
                            } else {
                                livePoints = livePoints + pt
                            }
                        },
                        onDragEnd = {
                            if (latestInkTool != InkTool.ERASER && livePoints.size >= 2) {
                                latestAddStroke(
                                    InkStroke(
                                        pageIndex = pageIndex,
                                        points = livePoints,
                                        colorArgb = latestInkColor,
                                        widthPx = latestInkWidth,
                                        opacity = latestInkOpacity,
                                        tool = latestInkTool,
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
            val scaleFactor = (size.width / 595f).coerceAtLeast(0.4f)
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
                        width = (s.widthPx * scaleFactor).coerceIn(1.5f, 48f),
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
                        width = (activeInkWidth * scaleFactor).coerceIn(1.5f, 48f),
                        cap = if (activeInkTool == InkTool.HIGHLIGHTER) StrokeCap.Square else StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
        }
    }
}

private enum class CornerHandle { TL, TR, BL, BR }

@Composable
private fun OverlayItemBox(
    item: PageOverlayItem,
    parentW: Float,
    parentH: Float,
    interactive: Boolean,
    isSelected: Boolean,
    snapEnabled: Boolean,
    marginLeftFrac: Float,
    marginRightFrac: Float,
    onSelect: () -> Unit,
    onUpdate: (PageOverlayItem) -> Unit,
    onGuidesChange: (SnapGuideState) -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var bmp by remember(item.fileName) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.fileName) {
        item.fileName?.let { bmp = ImageHelper.loadBitmap(context, it, 900) }
    }

    // Live gesture state decoupled from parent props during active interaction → zero snap-back glitches!
    var isInteracting by remember(item.id) { mutableStateOf(false) }
    var isRotating by remember(item.id) { mutableStateOf(false) }
    var dragX by remember(item.id) { mutableFloatStateOf(item.xFrac) }
    var dragY by remember(item.id) { mutableFloatStateOf(item.yFrac) }
    var sizeW by remember(item.id) { mutableFloatStateOf(item.wFrac) }
    var sizeH by remember(item.id) { mutableFloatStateOf(item.hFrac) }
    var rotDeg by remember(item.id) { mutableFloatStateOf(item.rotationDeg) }

    LaunchedEffect(item.xFrac, item.yFrac, item.wFrac, item.hFrac, item.rotationDeg, isInteracting) {
        if (!isInteracting) {
            dragX = item.xFrac
            dragY = item.yFrac
            sizeW = item.wFrac
            sizeH = item.hFrac
            rotDeg = item.rotationDeg
        }
    }

    val latestItem by rememberUpdatedState(item)
    val latestParentW by rememberUpdatedState(parentW)
    val latestParentH by rememberUpdatedState(parentH)
    val latestSnapEnabled by rememberUpdatedState(snapEnabled)
    val latestMarginLeft by rememberUpdatedState(marginLeftFrac)
    val latestMarginRight by rememberUpdatedState(marginRightFrac)
    val latestOnUpdate by rememberUpdatedState(onUpdate)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnGuidesChange by rememberUpdatedState(onGuidesChange)

    val density = LocalDensity.current
    val wDp = with(density) { (sizeW * parentW).toDp() }.coerceAtLeast(32.dp)
    val hDp = with(density) { (sizeH * parentH).toDp() }.coerceAtLeast(24.dp)
    val primaryColor = MaterialTheme.colorScheme.primary
    val borderColor = if (item.locked) Color(0xFFE07A5F) else primaryColor

    fun commit() {
        isInteracting = false
        isRotating = false
        latestOnGuidesChange(SnapGuideState())
        latestOnUpdate(
            latestItem.copy(
                xFrac = dragX,
                yFrac = dragY,
                wFrac = sizeW,
                hFrac = sizeH,
                rotationDeg = rotDeg,
            )
        )
    }

    fun applyResizeDelta(corner: CornerHandle, screenDx: Float, screenDy: Float) {
        val pW = latestParentW.coerceAtLeast(1f)
        val pH = latestParentH.coerceAtLeast(1f)
        val dxf = screenDx / pW
        val dyf = screenDy / pH
        val minW = 0.06f
        val minH = 0.04f
        val aspect = (latestItem.wFrac / latestItem.hFrac.coerceAtLeast(0.01f)).coerceIn(0.15f, 8f)

        var nx = dragX
        var ny = dragY
        var nw = sizeW
        var nh = sizeH

        when (corner) {
            CornerHandle.BR -> {
                nw = (nw + dxf).coerceIn(minW, 1f - nx)
                nh = if (latestItem.aspectLocked) (nw / aspect).coerceIn(minH, 1f - ny) else (nh + dyf).coerceIn(minH, 1f - ny)
                if (latestItem.aspectLocked) nw = (nh * aspect).coerceIn(minW, 1f - nx)
            }
            CornerHandle.BL -> {
                val maxDx = nw - minW
                val effDx = dxf.coerceIn(-nx, maxDx)
                val rightEdge = nx + nw
                nx += effDx; nw -= effDx
                if (latestItem.aspectLocked) {
                    nh = (nw / aspect).coerceIn(minH, 1f - ny)
                    nw = (nh * aspect).coerceIn(minW, rightEdge)
                    nx = (rightEdge - nw).coerceAtLeast(0f)
                } else {
                    nh = (nh + dyf).coerceIn(minH, 1f - ny)
                }
            }
            CornerHandle.TR -> {
                val maxDy = nh - minH
                val effDy = dyf.coerceIn(-ny, maxDy)
                val bottomEdge = ny + nh
                ny += effDy; nh -= effDy
                if (latestItem.aspectLocked) {
                    nw = (nh * aspect).coerceIn(minW, 1f - nx)
                    nh = (nw / aspect).coerceIn(minH, bottomEdge)
                    ny = (bottomEdge - nh).coerceAtLeast(0f)
                } else {
                    nw = (nw + dxf).coerceIn(minW, 1f - nx)
                }
            }
            CornerHandle.TL -> {
                val rightEdge = nx + nw
                val bottomEdge = ny + nh
                val effDx = dxf.coerceIn(-nx, nw - minW)
                val effDy = dyf.coerceIn(-ny, nh - minH)
                nx += effDx; nw -= effDx
                if (latestItem.aspectLocked) {
                    nh = (nw / aspect).coerceIn(minH, bottomEdge)
                    nw = (nh * aspect).coerceIn(minW, rightEdge)
                    nx = (rightEdge - nw).coerceAtLeast(0f)
                    ny = (bottomEdge - nh).coerceAtLeast(0f)
                } else {
                    ny += effDy; nh -= effDy
                }
            }
        }
        dragX = nx; dragY = ny; sizeW = nw; sizeH = nh
    }

    // Outer container positioned & rotated smoothly via graphicsLayer (GPU accelerated!)
    // Selection border, tap, drag, and handles live OUTSIDE alpha/flip so they never fade, mirror, or flicker.
    Box(
        modifier = Modifier
            .offset { IntOffset((dragX * parentW).roundToInt(), (dragY * parentH).roundToInt()) }
            .size(wDp, hDp)
            .graphicsLayer {
                rotationZ = rotDeg
            },
    ) {
        // Inner visual body (supports Flip H/V, Drop Shadow, Clip Mask & opacity independently from border and handles!)
        val isEditableTextOverlay = isSelected && !item.locked &&
            (item.kind == OverlayKind.TEXT_BOX || item.kind == OverlayKind.STICKY_NOTE || item.kind == OverlayKind.CALLOUT)
        val maskClipShape = remember(item.maskShape, item.cornerRadiusDp) { overlayMaskToShape(item.maskShape, item.cornerRadiusDp) }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .let { mod ->
                    if (item.hasShadow) mod.shadow(elevation = 6.dp, shape = maskClipShape ?: RoundedCornerShape(item.cornerRadiusDp.dp), clip = false)
                    else mod
                }
                .let { mod ->
                    if (maskClipShape != null) mod.clip(maskClipShape) else mod
                }
                .graphicsLayer {
                    scaleX = if (item.flipH) -1f else 1f
                    scaleY = if (item.flipV) -1f else 1f
                }
                .alpha(item.opacity.coerceIn(0.08f, 1f)),
        ) {
            if (!isEditableTextOverlay) {
                OverlayVisualContent(item = item, bmp = bmp)
            }
        }

        // Direct on-canvas editing for selected floating TEXT_BOX (true click-anywhere-to-type!)
        if (isEditableTextOverlay) {
            val fr = remember(item.id) { FocusRequester() }
            LaunchedEffect(item.id) {
                if (item.text.isEmpty()) runCatching { fr.requestFocus() }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.4.dp, borderColor, RoundedCornerShape(3.dp))
                    .padding(6.dp),
                contentAlignment = Alignment.TopStart,
            ) {
                BasicTextField(
                    value = item.text,
                    onValueChange = { txt -> latestOnUpdate(item.copy(text = txt)) },
                    textStyle = TextStyle(color = Color(item.textColorArgb), fontSize = 12.sp),
                    cursorBrush = SolidColor(borderColor),
                    modifier = Modifier
                        .fillMaxSize()
                        .focusRequester(fr),
                    decorationBox = { inner ->
                        Box {
                            if (item.text.isEmpty()) {
                                Text("Type here...", color = Color(item.textColorArgb).copy(alpha = 0.45f), fontSize = 12.sp)
                            }
                            inner()
                        }
                    },
                )
            }
        }

        // Unflipped, full-opacity stable selection frame + gesture catcher
        Box(
            modifier = Modifier
                .fillMaxSize()
                .let { mod ->
                    if (isSelected && !isEditableTextOverlay) mod.border(1.8.dp, borderColor, RoundedCornerShape(3.dp))
                    else mod
                }
                .let { mod ->
                    if (!interactive || isEditableTextOverlay) mod
                    else if (item.locked) {
                        mod.pointerInput(item.id, true) {
                            detectTapGestures(onTap = { latestOnSelect() })
                        }
                    } else {
                        mod
                            .pointerInput(item.id, false) {
                                detectTapGestures(onTap = { latestOnSelect() })
                            }
                            .pointerInput(item.id, "drag") {
                                detectDragGestures(
                                    onDragStart = {
                                        isInteracting = true
                                        latestOnSelect()
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        val pW = latestParentW.coerceAtLeast(1f)
                                        val pH = latestParentH.coerceAtLeast(1f)
                                        val rad = Math.toRadians(rotDeg.toDouble())
                                        val sx = (amount.x * cos(rad) - amount.y * sin(rad)).toFloat()
                                        val sy = (amount.x * sin(rad) + amount.y * cos(rad)).toFloat()
                                        var nx = (dragX + sx / pW).coerceIn(0f, (1f - sizeW).coerceAtLeast(0f))
                                        var ny = (dragY + sy / pH).coerceIn(0f, (1f - sizeH).coerceAtLeast(0f))

                                        if (latestSnapEnabled) {
                                            val tol = 0.016f
                                            val cx = nx + sizeW / 2f
                                            val cy = ny + sizeH / 2f
                                            val vCenter = abs(cx - 0.5f) < tol
                                            val hCenter = abs(cy - 0.5f) < tol
                                            var snapX: Float? = null
                                            if (vCenter) nx = (0.5f - sizeW / 2f).coerceIn(0f, 1f)
                                            else if (abs(nx - latestMarginLeft) < tol) { nx = latestMarginLeft; snapX = latestMarginLeft }
                                            else if (abs(nx + sizeW - latestMarginRight) < tol) { nx = (latestMarginRight - sizeW).coerceIn(0f, 1f); snapX = latestMarginRight }

                                            if (hCenter) ny = (0.5f - sizeH / 2f).coerceIn(0f, 1f)
                                            latestOnGuidesChange(SnapGuideState(vCenter, hCenter, snapX, null))
                                        }
                                        dragX = nx
                                        dragY = ny
                                    },
                                    onDragEnd = { commit() },
                                    onDragCancel = { commit() },
                                )
                            }
                    }
                },
        )

        // Lock indicator pill when selected & locked
        if (isSelected && item.locked) {
            Surface(
                shape = CircleShape,
                color = Color(0xFFE07A5F),
                shadowElevation = 2.dp,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 10.dp, y = (-10).dp).size(22.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Lock, "Locked", tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
        }

        // Selection Controls: 4 Corner Resize Handles + Smooth Top Rotate Stem Handle
        if (isSelected && interactive && !item.locked) {
            var rotateStartAngle by remember(item.id) { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-40).dp)
                    .size(48.dp)
                    .pointerInput(item.id, "rotate") {
                        detectDragGestures(
                            onDragStart = {
                                isInteracting = true
                                isRotating = true
                                rotateStartAngle = rotDeg
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                val radiusPx = (hDp.value * density.density * 0.5f + 26f * density.density).coerceAtLeast(48f)
                                val dDeg = (amount.x / radiusPx) * (180f / PI.toFloat())
                                var next = (rotateStartAngle + dDeg) % 360f
                                if (next < 0f) next += 360f
                                rotateStartAngle = next
                                val snapped = listOf(0f, 45f, 90f, 135f, 180f, 225f, 270f, 315f, 360f)
                                    .firstOrNull { abs(next - it) < 4.5f }
                                if (snapped != null && abs(rotDeg - (snapped % 360f)) > 1f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                rotDeg = (snapped ?: next) % 360f
                            },
                            onDragEnd = { commit() },
                            onDragCancel = { commit() },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .size(width = 1.6.dp, height = 18.dp)
                        .background(primaryColor),
                )
                Surface(
                    shape = CircleShape,
                    color = primaryColor,
                    shadowElevation = 3.dp,
                    modifier = Modifier.align(Alignment.TopCenter).size(26.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.RotateRight, "Rotate", tint = Color.White, modifier = Modifier.size(15.dp))
                    }
                }
            }

            if (isRotating) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    shadowElevation = 3.dp,
                    modifier = Modifier.align(Alignment.TopCenter).offset(y = (-68).dp),
                ) {
                    Text(
                        text = "${rotDeg.roundToInt()}°",
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }

            // 4 Corner Smooth Resize Handles (44dp comfortable touch targets)
            val corners = listOf(
                CornerHandle.TL to Alignment.TopStart,
                CornerHandle.TR to Alignment.TopEnd,
                CornerHandle.BL to Alignment.BottomStart,
                CornerHandle.BR to Alignment.BottomEnd,
            )
            corners.forEach { (corner, align) ->
                val ox = if (corner == CornerHandle.TL || corner == CornerHandle.BL) (-20).dp else 20.dp
                val oy = if (corner == CornerHandle.TL || corner == CornerHandle.TR) (-20).dp else 20.dp
                Box(
                    modifier = Modifier
                        .align(align)
                        .offset(x = ox, y = oy)
                        .size(44.dp)
                        .pointerInput(item.id, corner) {
                            detectDragGestures(
                                onDragStart = { isInteracting = true },
                                onDrag = { change, amount ->
                                    change.consume()
                                    applyResizeDelta(corner, amount.x, amount.y)
                                },
                                onDragEnd = { commit() },
                                onDragCancel = { commit() },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(2.4.dp, primaryColor, CircleShape),
                    )
                }
            }
        }
    }
}

internal fun overlayMaskToShape(mask: OverlayMaskShape, cornerRadiusDp: Float): Shape? = when (mask) {
    OverlayMaskShape.NONE -> null
    OverlayMaskShape.ROUNDED -> RoundedCornerShape(cornerRadiusDp.coerceAtLeast(4f).dp)
    OverlayMaskShape.CIRCLE -> CircleShape
    OverlayMaskShape.PILL -> RoundedCornerShape(percent = 50)
    OverlayMaskShape.DIAMOND -> object : Shape {
        override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
            val p = Path().apply {
                moveTo(size.width / 2f, 0f)
                lineTo(size.width, size.height / 2f)
                lineTo(size.width / 2f, size.height)
                lineTo(0f, size.height / 2f)
                close()
            }
            return Outline.Generic(p)
        }
    }
}

private fun dashEffectFor(style: StrokeDashStyle, widthPx: Float): PathEffect? = when (style) {
    StrokeDashStyle.SOLID -> null
    StrokeDashStyle.DASHED -> PathEffect.dashPathEffect(floatArrayOf(maxOf(10f, widthPx * 3.5f), maxOf(6f, widthPx * 2.2f)), 0f)
    StrokeDashStyle.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(maxOf(2f, widthPx * 0.9f), maxOf(5f, widthPx * 2.2f)), 0f)
}

@Composable
private fun OverlayVisualContent(item: PageOverlayItem, bmp: Bitmap?) {
    val rad = item.cornerRadiusDp.coerceIn(0f, 32f).dp
    when (item.kind) {
        OverlayKind.REDACTION -> Box(Modifier.fillMaxSize().background(Color.Black))
        OverlayKind.SIGNATURE, OverlayKind.IMAGE -> {
            bmp?.let { b ->
                Image(
                    bitmap = b.asImageBitmap(),
                    contentDescription = item.kind.label,
                    contentScale = if (item.maskShape == OverlayMaskShape.CIRCLE || item.maskShape == OverlayMaskShape.DIAMOND) ContentScale.Crop else ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        OverlayKind.STAMP -> {
            val hasFill = (item.fillArgb ushr 24) > 0
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (hasFill) Modifier.clip(RoundedCornerShape(rad)).background(Color(item.fillArgb)) else Modifier)
                    .border(item.strokeWidthDp.coerceAtLeast(0.5f).dp, Color(item.strokeArgb), RoundedCornerShape(rad)),
                contentAlignment = Alignment.Center,
            ) {
                Text(item.text.uppercase().ifBlank { "STAMP" }, color = Color(item.strokeArgb), fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
            }
        }
        OverlayKind.WORDART -> {
            val c1 = Color(item.strokeArgb)
            val c2 = if ((item.fillArgb ushr 24) > 0) Color(item.fillArgb) else c1.copy(alpha = 0.72f)
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(rad))
                    .background(Brush.linearGradient(listOf(c1, c2)))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                val dynFont = (maxHeight.value * 0.48f).coerceIn(10f, 68f)
                Text(
                    text = item.text.ifBlank { "WordArt" },
                    fontSize = dynFont.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(item.textColorArgb),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium.copy(
                        shadow = Shadow(color = Color.Black.copy(alpha = 0.35f), offset = Offset(1.5f, 2f), blurRadius = 4f),
                    ),
                )
            }
        }
        OverlayKind.STICKER -> {
            val fill = if ((item.fillArgb ushr 24) > 0) Color(item.fillArgb) else Color(item.strokeArgb).copy(alpha = 0.16f)
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(999.dp))
                    .background(fill)
                    .border(item.strokeWidthDp.coerceAtLeast(0.5f).dp, Color(item.strokeArgb), RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = item.text.ifBlank { "★" },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(item.textColorArgb),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
        OverlayKind.EQUATION -> {
            val context = LocalContext.current
            val hasFill = (item.fillArgb ushr 24) > 0
            val hasBorder = item.strokeWidthDp > 0.2f && (item.strokeArgb ushr 24) > 0
            val formula = item.text.ifBlank { "E = mc^2" }
            val padX = if (item.tightFit) (if (hasBorder) item.strokeWidthDp + 1f else 0f) else (if (hasBorder) 4f else 1f)
            val padY = if (item.tightFit) (if (hasBorder) item.strokeWidthDp + 1f else 0f) else (if (hasBorder) 3f else 1f)
            val refFont = 18f
            val (natW, natH) = remember(formula, item.textColorArgb, item.equationVariant) {
                measureMathEquationSizePx(
                    context = context,
                    formula = formula,
                    maxWidthPx = 2000f,
                    baseFontPx = refFont,
                    inkColor = item.textColorArgb,
                    autoWrap = false,
                    variant = item.equationVariant,
                )
            }
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .then(if (hasFill) Modifier.clip(RoundedCornerShape(rad)).background(Color(item.fillArgb)) else Modifier)
                    .then(if (hasBorder) Modifier.border(item.strokeWidthDp.dp, Color(item.strokeArgb), RoundedCornerShape(rad)) else Modifier)
                    .padding(horizontal = padX.dp, vertical = padY.dp),
                contentAlignment = Alignment.Center,
            ) {
                val availW = (maxWidth.value).coerceAtLeast(6f)
                val availH = (maxHeight.value).coerceAtLeast(6f)
                // True proportional container-driven scaling (0.2x to 6.5x+, NO 1.4x clamp!)
                val scaleFit = minOf(availW / natW.coerceAtLeast(1f), availH / natH.coerceAtLeast(1f))
                val scaledFontSp = (refFont * scaleFit).coerceIn(4f, 128f)
                MathEquationView(
                    formula = formula,
                    color = Color(item.textColorArgb),
                    fontSizeSp = scaledFontSp,
                    align = com.example.data.model.EquationAlign.CENTER,
                    autoWrap = false,
                    maxWidthDp = (availW + 40f).coerceAtLeast(24f),
                    wrapContentWidth = true,
                    variant = item.equationVariant,
                )
            }
        }
        OverlayKind.TEXT_BOX, OverlayKind.STICKY_NOTE, OverlayKind.CALLOUT -> {
            val bg = if (item.kind == OverlayKind.STICKY_NOTE && (item.fillArgb ushr 24) == 0) Color(0xFFFFF4B8) else Color(item.fillArgb)
            val showBorder = item.strokeWidthDp > 0.1f && (item.strokeArgb ushr 24) > 0
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(rad))
                    .background(bg)
                    .let { m -> if (showBorder) m.border(item.strokeWidthDp.dp, Color(item.strokeArgb), RoundedCornerShape(rad)) else m }
                    .padding(6.dp),
                contentAlignment = Alignment.TopStart,
            ) {
                Text(
                    text = if (item.text.isBlank()) (if (item.kind == OverlayKind.TEXT_BOX && !showBorder) "" else item.kind.label) else item.text,
                    fontSize = 12.sp,
                    color = Color(item.textColorArgb),
                    textAlign = TextAlign.Start,
                )
            }
        }
        else -> {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val wPx = item.strokeWidthDp.coerceAtLeast(0.4f).dp.toPx()
                val dash = dashEffectFor(item.dashStyle, wPx)
                val stroke = Stroke(width = wPx, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash)
                val sc = Color(item.strokeArgb)
                val fc = Color(item.fillArgb)
                val hasFill = (item.fillArgb ushr 24) > 0
                val crPx = item.cornerRadiusDp.dp.toPx()
                when (item.kind) {
                    OverlayKind.RECT -> { if (hasFill) drawRect(fc); if (wPx > 0.2f) drawRect(sc, style = stroke) }
                    OverlayKind.ROUNDED_RECT -> {
                        if (hasFill) drawRoundRect(fc, cornerRadius = CornerRadius(crPx))
                        if (wPx > 0.2f) drawRoundRect(sc, cornerRadius = CornerRadius(crPx), style = stroke)
                    }
                    OverlayKind.CIRCLE -> { if (hasFill) drawOval(fc); if (wPx > 0.2f) drawOval(sc, style = stroke) }
                    OverlayKind.TRIANGLE -> {
                        val p = Path().apply { moveTo(size.width / 2f, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
                        if (hasFill) drawPath(p, fc); if (wPx > 0.2f) drawPath(p, sc, style = stroke)
                    }
                    OverlayKind.DIAMOND -> {
                        val p = Path().apply { moveTo(size.width / 2f, 0f); lineTo(size.width, size.height / 2f); lineTo(size.width / 2f, size.height); lineTo(0f, size.height / 2f); close() }
                        if (hasFill) drawPath(p, fc); if (wPx > 0.2f) drawPath(p, sc, style = stroke)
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
                        if (hasFill) drawPath(p, fc); if (wPx > 0.2f) drawPath(p, sc, style = stroke)
                    }
                    OverlayKind.HEART -> {
                        val w = size.width; val h = size.height
                        val p = Path().apply {
                            moveTo(w * 0.5f, h * 0.92f)
                            cubicTo(w * 0.08f, h * 0.62f, w * 0.02f, h * 0.26f, w * 0.28f, h * 0.14f)
                            cubicTo(w * 0.42f, h * 0.08f, w * 0.5f, h * 0.24f, w * 0.5f, h * 0.30f)
                            cubicTo(w * 0.5f, h * 0.24f, w * 0.58f, h * 0.08f, w * 0.72f, h * 0.14f)
                            cubicTo(w * 0.98f, h * 0.26f, w * 0.92f, h * 0.62f, w * 0.5f, h * 0.92f)
                            close()
                        }
                        if (hasFill) drawPath(p, fc); if (wPx > 0.2f) drawPath(p, sc, style = stroke)
                    }
                    OverlayKind.HEXAGON -> {
                        val p = Path()
                        val cx = size.width / 2f; val cy = size.height / 2f
                        for (i in 0 until 6) {
                            val a = Math.toRadians(-90.0 + i * 60.0)
                            val x = cx + (cos(a) * cx * 0.96f).toFloat()
                            val y = cy + (sin(a) * cy * 0.96f).toFloat()
                            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                        }
                        p.close()
                        if (hasFill) drawPath(p, fc); if (wPx > 0.2f) drawPath(p, sc, style = stroke)
                    }
                    OverlayKind.BANNER -> {
                        val w = size.width; val h = size.height
                        val notch = minOf(w * 0.12f, h * 0.5f)
                        val p = Path().apply {
                            moveTo(0f, 0f); lineTo(w, 0f); lineTo(w - notch, h / 2f)
                            lineTo(w, h); lineTo(0f, h); lineTo(notch, h / 2f); close()
                        }
                        if (hasFill) drawPath(p, fc); if (wPx > 0.2f) drawPath(p, sc, style = stroke)
                    }
                    OverlayKind.BRACKET -> {
                        val w = size.width; val h = size.height
                        val p = Path().apply {
                            moveTo(w * 0.65f, 0f)
                            cubicTo(w * 0.2f, 0f, w * 0.45f, h * 0.42f, w * 0.08f, h * 0.5f)
                            cubicTo(w * 0.45f, h * 0.58f, w * 0.2f, h, w * 0.65f, h)
                        }
                        drawPath(p, sc, style = stroke)
                    }
                    OverlayKind.ARROW -> {
                        val cy = size.height / 2f
                        val h = minOf(size.height * 0.42f, 14.dp.toPx() + wPx * 1.2f)
                        drawLine(sc, Offset(0f, cy), Offset(size.width, cy), strokeWidth = wPx, cap = StrokeCap.Round, pathEffect = dash)
                        when (item.arrowStyle) {
                            ArrowHeadStyle.SINGLE -> {
                                drawLine(sc, Offset(size.width, cy), Offset(size.width - h, cy - h * 0.65f), strokeWidth = wPx, cap = StrokeCap.Round)
                                drawLine(sc, Offset(size.width, cy), Offset(size.width - h, cy + h * 0.65f), strokeWidth = wPx, cap = StrokeCap.Round)
                            }
                            ArrowHeadStyle.DOUBLE -> {
                                drawLine(sc, Offset(size.width, cy), Offset(size.width - h, cy - h * 0.65f), strokeWidth = wPx, cap = StrokeCap.Round)
                                drawLine(sc, Offset(size.width, cy), Offset(size.width - h, cy + h * 0.65f), strokeWidth = wPx, cap = StrokeCap.Round)
                                drawLine(sc, Offset(0f, cy), Offset(h, cy - h * 0.65f), strokeWidth = wPx, cap = StrokeCap.Round)
                                drawLine(sc, Offset(0f, cy), Offset(h, cy + h * 0.65f), strokeWidth = wPx, cap = StrokeCap.Round)
                            }
                            ArrowHeadStyle.DOT -> {
                                drawCircle(sc, radius = (wPx * 1.9f).coerceAtLeast(5f), center = Offset(size.width, cy))
                                drawCircle(sc, radius = (wPx * 1.9f).coerceAtLeast(5f), center = Offset(0f, cy))
                            }
                            ArrowHeadStyle.NONE -> Unit
                        }
                    }
                    OverlayKind.LINE -> drawLine(sc, Offset(0f, size.height), Offset(size.width, 0f), strokeWidth = wPx, cap = StrokeCap.Round, pathEffect = dash)
                    else -> Unit
                }
            }
        }
    }
}
