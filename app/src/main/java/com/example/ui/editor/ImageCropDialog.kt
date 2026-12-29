package com.example.ui.editor

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Rotate90DegreesCw
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.util.ImageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class CropDragMode { NONE, MOVE, TL, TR, BL, BR }

private data class CropPreset(val label: String, val ratio: Float?)

private val CropPresets = listOf(
    CropPreset("Free", null),
    CropPreset("1:1", 1f),
    CropPreset("4:3", 4f / 3f),
    CropPreset("3:4", 3f / 4f),
    CropPreset("16:9", 16f / 9f),
)

/**
 * Full-screen offline interactive photo crop & rotate dialog.
 * Supports dragging any of the 4 corners, moving the crop frame, aspect presets, 90° rotation,
 * and saves the cropped image cleanly on Dispatchers.IO.
 */
@Composable
fun ImageCropDialog(
    fileName: String,
    initialRotationDeg: Float = 0f,
    onDismiss: () -> Unit,
    onCropped: (newFileName: String, aspectRatio: Float) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sourceBmp by remember(fileName) { mutableStateOf<Bitmap?>(null) }
    var workingBmp by remember(fileName) { mutableStateOf<Bitmap?>(null) }
    var rotationSteps by remember(fileName) { mutableIntStateOf(((initialRotationDeg / 90f).roundToInt() % 4 + 4) % 4) }
    var isSaving by remember { mutableStateOf(false) }

    // Normalized crop rect inside working bitmap [0..1]
    var cLeft by remember { mutableFloatStateOf(0.05f) }
    var cTop by remember { mutableFloatStateOf(0.05f) }
    var cRight by remember { mutableFloatStateOf(0.95f) }
    var cBottom by remember { mutableFloatStateOf(0.95f) }
    var activePreset by remember { mutableStateOf(CropPresets.first()) }

    LaunchedEffect(fileName) {
        sourceBmp = ImageHelper.loadBitmap(context, fileName, 1600)
    }

    LaunchedEffect(sourceBmp, rotationSteps) {
        val src = sourceBmp ?: return@LaunchedEffect
        workingBmp = if (rotationSteps == 0) {
            src
        } else {
            withContext(Dispatchers.Default) {
                val m = Matrix().apply { postRotate(rotationSteps * 90f) }
                Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
            }
        }
    }

    fun resetCrop() {
        activePreset = CropPresets.first()
        cLeft = 0f; cTop = 0f; cRight = 1f; cBottom = 1f
    }

    fun applyPreset(preset: CropPreset) {
        activePreset = preset
        val bmp = workingBmp ?: return
        val ratio = preset.ratio ?: return
        val bmpAspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
        val cx = (cLeft + cRight) / 2f
        val cy = (cTop + cBottom) / 2f
        // Convert desired visual ratio into normalized [0..1] fractions
        val normRatio = ratio / bmpAspect
        var w = 0.86f
        var h = w / normRatio
        if (h > 0.86f) {
            h = 0.86f
            w = h * normRatio
        }
        cLeft = (cx - w / 2f).coerceIn(0f, (1f - w).coerceAtLeast(0f))
        cTop = (cy - h / 2f).coerceIn(0f, (1f - h).coerceAtLeast(0f))
        cRight = (cLeft + w).coerceIn(0.1f, 1f)
        cBottom = (cTop + h).coerceIn(0.1f, 1f)
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = Color(0xFF14161A),
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss, enabled = !isSaving) {
                        Icon(Icons.Outlined.Close, "Cancel", tint = Color.White)
                    }
                    Icon(Icons.Outlined.Crop, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Crop Photo",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { rotationSteps = (rotationSteps + 1) % 4; resetCrop() }, enabled = !isSaving) {
                        Icon(Icons.Outlined.Rotate90DegreesCw, "Rotate 90°", tint = Color.White)
                    }
                    IconButton(onClick = { resetCrop() }, enabled = !isSaving) {
                        Icon(Icons.Outlined.Refresh, "Reset", tint = Color.White)
                    }
                }

                // Crop Stage
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = workingBmp
                    if (bmp == null) {
                        CircularProgressIndicator(color = Color.White)
                    } else {
                        val density = LocalDensity.current
                        val stageW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                        val stageH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                        val bmpW = bmp.width.toFloat().coerceAtLeast(1f)
                        val bmpH = bmp.height.toFloat().coerceAtLeast(1f)
                        val fitScale = minOf(stageW / bmpW, stageH / bmpH)
                        val drawW = bmpW * fitScale
                        val drawH = bmpH * fitScale
                        val imgLeft = (stageW - drawW) / 2f
                        val imgTop = (stageH - drawH) / 2f
                        val imgBitmap = remember(bmp) { bmp.asImageBitmap() }
                        val handleRadiusPx = with(density) { 26.dp.toPx() }
                        val accentColor = MaterialTheme.colorScheme.primary

                        var dragMode by remember { mutableStateOf(CropDragMode.NONE) }

                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(bmp, imgLeft, imgTop, drawW, drawH, activePreset) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val cl = imgLeft + cLeft * drawW
                                            val ct = imgTop + cTop * drawH
                                            val cr = imgLeft + cRight * drawW
                                            val cb = imgTop + cBottom * drawH
                                            val dTL = hypot(start.x - cl, start.y - ct)
                                            val dTR = hypot(start.x - cr, start.y - ct)
                                            val dBL = hypot(start.x - cl, start.y - cb)
                                            val dBR = hypot(start.x - cr, start.y - cb)
                                            dragMode = when {
                                                dTL <= handleRadiusPx -> CropDragMode.TL
                                                dTR <= handleRadiusPx -> CropDragMode.TR
                                                dBL <= handleRadiusPx -> CropDragMode.BL
                                                dBR <= handleRadiusPx -> CropDragMode.BR
                                                start.x in cl..cr && start.y in ct..cb -> CropDragMode.MOVE
                                                else -> CropDragMode.NONE
                                            }
                                        },
                                        onDrag = { change, amount ->
                                            if (dragMode == CropDragMode.NONE) return@detectDragGestures
                                            change.consume()
                                            val dx = amount.x / drawW
                                            val dy = amount.y / drawH
                                            val minSize = 0.08f
                                            val fixedRatio = activePreset.ratio
                                            val bmpAspect = bmpW / bmpH

                                            when (dragMode) {
                                                CropDragMode.MOVE -> {
                                                    val w = cRight - cLeft
                                                    val h = cBottom - cTop
                                                    val nl = (cLeft + dx).coerceIn(0f, (1f - w).coerceAtLeast(0f))
                                                    val nt = (cTop + dy).coerceIn(0f, (1f - h).coerceAtLeast(0f))
                                                    cLeft = nl; cTop = nt; cRight = nl + w; cBottom = nt + h
                                                }
                                                CropDragMode.TL -> {
                                                    var nl = (cLeft + dx).coerceIn(0f, cRight - minSize)
                                                    var nt = (cTop + dy).coerceIn(0f, cBottom - minSize)
                                                    if (fixedRatio != null) {
                                                        val normRatio = fixedRatio / bmpAspect
                                                        val nw = cRight - nl
                                                        val nh = (nw / normRatio).coerceIn(minSize, cBottom)
                                                        nt = cBottom - nh
                                                        nl = cRight - (nh * normRatio).coerceAtMost(cRight)
                                                    }
                                                    cLeft = nl; cTop = nt
                                                }
                                                CropDragMode.TR -> {
                                                    var nr = (cRight + dx).coerceIn(cLeft + minSize, 1f)
                                                    var nt = (cTop + dy).coerceIn(0f, cBottom - minSize)
                                                    if (fixedRatio != null) {
                                                        val normRatio = fixedRatio / bmpAspect
                                                        val nw = nr - cLeft
                                                        val nh = (nw / normRatio).coerceIn(minSize, cBottom)
                                                        nt = cBottom - nh
                                                        nr = cLeft + (nh * normRatio).coerceAtMost(1f - cLeft)
                                                    }
                                                    cRight = nr; cTop = nt
                                                }
                                                CropDragMode.BL -> {
                                                    var nl = (cLeft + dx).coerceIn(0f, cRight - minSize)
                                                    var nb = (cBottom + dy).coerceIn(cTop + minSize, 1f)
                                                    if (fixedRatio != null) {
                                                        val normRatio = fixedRatio / bmpAspect
                                                        val nw = cRight - nl
                                                        val nh = (nw / normRatio).coerceIn(minSize, 1f - cTop)
                                                        nb = cTop + nh
                                                        nl = cRight - (nh * normRatio).coerceAtMost(cRight)
                                                    }
                                                    cLeft = nl; cBottom = nb
                                                }
                                                CropDragMode.BR -> {
                                                    var nr = (cRight + dx).coerceIn(cLeft + minSize, 1f)
                                                    var nb = (cBottom + dy).coerceIn(cTop + minSize, 1f)
                                                    if (fixedRatio != null) {
                                                        val normRatio = fixedRatio / bmpAspect
                                                        val nw = nr - cLeft
                                                        val nh = (nw / normRatio).coerceIn(minSize, 1f - cTop)
                                                        nb = cTop + nh
                                                        nr = cLeft + (nh * normRatio).coerceAtMost(1f - cLeft)
                                                    }
                                                    cRight = nr; cBottom = nb
                                                }
                                                CropDragMode.NONE -> Unit
                                            }
                                        },
                                        onDragEnd = { dragMode = CropDragMode.NONE },
                                        onDragCancel = { dragMode = CropDragMode.NONE },
                                    )
                                },
                        ) {
                            // Draw full image
                            drawImage(
                                image = imgBitmap,
                                dstOffset = IntOffset(imgLeft.roundToInt(), imgTop.roundToInt()),
                                dstSize = IntSize(drawW.roundToInt(), drawH.roundToInt()),
                            )

                            val cl = imgLeft + cLeft * drawW
                            val ct = imgTop + cTop * drawH
                            val cr = imgLeft + cRight * drawW
                            val cb = imgTop + cBottom * drawH
                            val cw = (cr - cl).coerceAtLeast(1f)
                            val ch = (cb - ct).coerceAtLeast(1f)

                            // Dark scrim outside crop box
                            val scrim = Color.Black.copy(alpha = 0.58f)
                            drawRect(scrim, Offset(imgLeft, imgTop), Size(drawW, (ct - imgTop).coerceAtLeast(0f)))
                            drawRect(scrim, Offset(imgLeft, cb), Size(drawW, (imgTop + drawH - cb).coerceAtLeast(0f)))
                            drawRect(scrim, Offset(imgLeft, ct), Size((cl - imgLeft).coerceAtLeast(0f), ch))
                            drawRect(scrim, Offset(cr, ct), Size((imgLeft + drawW - cr).coerceAtLeast(0f), ch))

                            // Rule-of-thirds grid
                            val gridC = Color.White.copy(alpha = 0.4f)
                            drawLine(gridC, Offset(cl + cw / 3f, ct), Offset(cl + cw / 3f, cb), 1.2f)
                            drawLine(gridC, Offset(cl + cw * 2f / 3f, ct), Offset(cl + cw * 2f / 3f, cb), 1.2f)
                            drawLine(gridC, Offset(cl, ct + ch / 3f), Offset(cr, ct + ch / 3f), 1.2f)
                            drawLine(gridC, Offset(cl, ct + ch * 2f / 3f), Offset(cr, ct + ch * 2f / 3f), 1.2f)

                            // Outer border
                            drawRect(
                                color = Color.White,
                                topLeft = Offset(cl, ct),
                                size = Size(cw, ch),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.4f),
                            )

                            // Crisp L-bracket corner handles
                            val arm = 24f
                            val strokeW = 7f
                            val cornerC = accentColor.copy(alpha = 1f)
                            // TL
                            drawLine(Color.White, Offset(cl, ct), Offset(cl + arm, ct), strokeW)
                            drawLine(Color.White, Offset(cl, ct), Offset(cl, ct + arm), strokeW)
                            // TR
                            drawLine(Color.White, Offset(cr, ct), Offset(cr - arm, ct), strokeW)
                            drawLine(Color.White, Offset(cr, ct), Offset(cr, ct + arm), strokeW)
                            // BL
                            drawLine(Color.White, Offset(cl, cb), Offset(cl + arm, cb), strokeW)
                            drawLine(Color.White, Offset(cl, cb), Offset(cl, cb - arm), strokeW)
                            // BR
                            drawLine(Color.White, Offset(cr, cb), Offset(cr - arm, cb), strokeW)
                            drawLine(Color.White, Offset(cr, cb), Offset(cr, cb - arm), strokeW)

                            // Subtle handle dots
                            listOf(Offset(cl, ct), Offset(cr, ct), Offset(cl, cb), Offset(cr, cb)).forEach { p ->
                                drawCircle(cornerC, radius = 9f, center = p)
                                drawCircle(Color.White, radius = 5f, center = p)
                            }
                        }
                    }
                }

                // Aspect Presets + Confirm Bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1D2026))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CropPresets.forEach { preset ->
                            FilterChip(
                                selected = activePreset == preset,
                                onClick = { applyPreset(preset) },
                                label = { Text(preset.label, fontSize = 12.sp) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onDismiss, enabled = !isSaving) {
                            Text("Cancel", color = Color.White.copy(alpha = 0.8f))
                        }
                        val cropPctW = ((cRight - cLeft) * 100).roundToInt()
                        val cropPctH = ((cBottom - cTop) * 100).roundToInt()
                        Text("${cropPctW}% × ${cropPctH}%", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                        Button(
                            enabled = !isSaving && workingBmp != null,
                            modifier = Modifier.testTag("apply_crop_button"),
                            onClick = {
                                val bmp = workingBmp ?: return@Button
                                isSaving = true
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        val x = (cLeft * bmp.width).roundToInt().coerceIn(0, bmp.width - 1)
                                        val y = (cTop * bmp.height).roundToInt().coerceIn(0, bmp.height - 1)
                                        val w = ((cRight - cLeft) * bmp.width).roundToInt().coerceIn(1, bmp.width - x)
                                        val h = ((cBottom - cTop) * bmp.height).roundToInt().coerceIn(1, bmp.height - y)
                                        val cropped = Bitmap.createBitmap(bmp, x, y, w, h)
                                        val newName = ImageHelper.saveBitmapAsJpeg(context, cropped, "crop", 90)
                                        val ratio = w.toFloat() / h.toFloat().coerceAtLeast(1f)
                                        newName to ratio
                                    }
                                    isSaving = false
                                    onCropped(result.first, result.second)
                                }
                            },
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Icon(Icons.Outlined.Check, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Apply")
                            }
                        }
                    }
                }
            }
        }
    }
}
