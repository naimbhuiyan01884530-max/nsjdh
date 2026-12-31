package com.example.ui.editor

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.io.PdfExportEngine
import com.example.data.io.PdfStudioEngine
import com.example.data.model.PdfPageTransform
import com.example.data.model.WordDocument
import com.example.ui.i18n.LocalUiStrings
import com.example.ui.theme.LocalWordDocColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun LivePdfPreviewScreen(
    document: WordDocument,
    onBack: () -> Unit,
    onSavePdf: () -> Unit,
    onPrint: () -> Unit,
    onSharePdf: () -> Unit,
) {
    val context = LocalContext.current
    val extraColors = LocalWordDocColors.current
    val strings = LocalUiStrings.current
    val isExternalPdf = document.sourcePdfFile != null
    val sourceFile = remember(document.sourcePdfFile) {
        document.sourcePdfFile?.let { PdfStudioEngine.getPdfFile(context, it) }
    }

    var generatedPdfFile by remember { mutableStateOf<File?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(!isExternalPdf) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var zoom by remember { mutableFloatStateOf(1f) }

    val externalTransforms = remember(document.id, document.pdfPageTransforms, sourceFile) {
        if (!isExternalPdf) emptyList()
        else document.pdfPageTransforms.ifEmpty {
            val cnt = sourceFile?.let { PdfStudioEngine.getPageCount(it) } ?: 0
            List(cnt) { PdfPageTransform(it) }
        }
    }

    BackHandler(onBack = onBack)

    // ZERO-COPY FAST PATH for external PDFs (40-300 MB): never rebuild the whole PDF upfront!
    LaunchedEffect(document.id, document.updatedAt, isExternalPdf) {
        errorMessage = null
        if (isExternalPdf) {
            isLoading = false
            pageCount = withContext(Dispatchers.IO) {
                externalTransforms.size.takeIf { it > 0 } ?: (sourceFile?.let { PdfStudioEngine.getPageCount(it) } ?: 0)
            }
            if (pageCount == 0 && (sourceFile == null || !sourceFile.exists())) {
                errorMessage = "PDF file could not be opened."
            }
        } else {
            isLoading = true
            val tmp = File(context.cacheDir, "preview_${document.id}.pdf")
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    tmp.outputStream().use { PdfExportEngine.exportPdf(context, document, it) }
                    PdfStudioEngine.invalidateFileCache(tmp)
                    PdfStudioEngine.getPageCount(tmp)
                }
            }
            result.onSuccess { cnt ->
                pageCount = cnt
                generatedPdfFile = tmp
            }.onFailure {
                errorMessage = it.message ?: "Preview failed"
            }
            isLoading = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(extraColors.deskBackground),
    ) {
        Surface(
            color = extraColors.chromeSurface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("preview_back_button")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, strings.close)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        strings.preview,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (isExternalPdf) {
                            "PDF  •  ${pageCount}p  •  ${(zoom * 100).toInt()}%"
                        } else {
                            "${document.pageSetup.pageSize.label} (${document.pageSetup.effWidthPt()}×${document.pageSetup.effHeightPt()})  •  ${pageCount}p  •  ${(zoom * 100).toInt()}%"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onSavePdf) { Icon(Icons.Outlined.Download, strings.save) }
                IconButton(onClick = onPrint) { Icon(Icons.Outlined.Print, strings.print) }
                IconButton(onClick = onSharePdf) { Icon(Icons.Outlined.Share, strings.share) }
            }
        }

        when {
            isLoading -> {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(strokeWidth = 2.5.dp)
                        Text("Preparing preview…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            errorMessage != null -> {
                Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(errorMessage ?: "Error", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }
            else -> {
                val hScroll = rememberScrollState()
                val defaultAspect = (document.pageSetup.effWidthPt().toFloat() / document.pageSetup.effHeightPt().toFloat().coerceAtLeast(1f)).coerceIn(0.45f, 2.2f)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pinchZoomOnly { factor ->
                            zoom = (zoom * factor).coerceIn(0.6f, 3.0f)
                        },
                ) {
                    val basePageW = (maxWidth - 28.dp).coerceIn(220.dp, 820.dp)
                    val scaledPageW = basePageW * zoom
                    val containerW = if (scaledPageW + 28.dp > maxWidth) scaledPageW + 28.dp else maxWidth
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .let { mod ->
                                if (scaledPageW + 28.dp > maxWidth) mod.horizontalScroll(hScroll) else mod
                            },
                    ) {
                        LazyColumn(
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(containerW),
                        ) {
                            if (isExternalPdf && sourceFile != null) {
                                // Instant Zero-Copy Annotated PDF Page Preview!
                                itemsIndexed(externalTransforms, key = { idx, tx -> "${idx}_${tx.sourcePageIndex}_${tx.rotationDeg}_${tx.isBlank}" }) { pos, tx ->
                                    val cached = remember(sourceFile, tx.sourcePageIndex, tx.rotationDeg) {
                                        if (tx.isBlank) null
                                        else PdfStudioEngine.getCachedPdfPageBitmap(sourceFile, tx.sourcePageIndex, 1080, tx.rotationDeg)
                                    }
                                    var bmp by remember(sourceFile, tx.sourcePageIndex, tx.rotationDeg, tx.isBlank) { mutableStateOf(cached) }
                                    var aspect by remember(sourceFile, tx.sourcePageIndex, tx.rotationDeg, tx.isBlank) {
                                        mutableFloatStateOf(
                                            cached?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: defaultAspect
                                        )
                                    }
                                    LaunchedEffect(sourceFile, tx.sourcePageIndex, tx.rotationDeg, tx.isBlank) {
                                        if (!tx.isBlank) {
                                            if (bmp == null) {
                                                aspect = PdfStudioEngine.getPageAspectRatio(sourceFile, tx.sourcePageIndex).let { a ->
                                                    if (tx.rotationDeg % 180 != 0) (1f / a).coerceIn(0.35f, 2.8f) else a
                                                }
                                            }
                                            val rendered = PdfStudioEngine.renderPdfPageBitmap(sourceFile, tx.sourcePageIndex, maxWidthPx = 1240, rotationDeg = tx.rotationDeg)
                                            if (rendered != null) {
                                                bmp = rendered
                                                aspect = (rendered.width.toFloat() / rendered.height.coerceAtLeast(1)).coerceIn(0.35f, 2.8f)
                                            }
                                        }
                                    }
                                    val pageInk = remember(document.inkStrokes, pos) { document.inkStrokes.filter { it.pageIndex == pos } }
                                    val pageOverlays = remember(document.overlays, pos) { document.overlays.filter { it.pageIndex == pos }.sortedBy { it.zIndex } }

                                    Column(
                                        modifier = Modifier.width(scaledPageW),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(aspect)
                                                .shadow(3.dp, RoundedCornerShape(4.dp))
                                                .clip(RoundedCornerShape(4.dp))
                                                .clipToBounds()
                                                .background(Color.White),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (tx.isBlank) {
                                                Text("Blank Page", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                            } else {
                                                val b = bmp
                                                if (b != null) {
                                                    Image(
                                                        bitmap = b.asImageBitmap(),
                                                        contentDescription = "Page ${pos + 1}",
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                } else {
                                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                                }
                                            }
                                            if (pageInk.isNotEmpty() || pageOverlays.isNotEmpty()) {
                                                Canvas(modifier = Modifier.fillMaxSize()) {
                                                    PdfStudioEngine.drawInkAndOverlaysOnCanvas(
                                                        context = context,
                                                        canvas = drawContext.canvas.nativeCanvas,
                                                        pageW = size.width,
                                                        pageH = size.height,
                                                        ink = pageInk,
                                                        overlays = pageOverlays,
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text("${pos + 1} / $pageCount", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            } else {
                                val file = generatedPdfFile
                                if (file != null) {
                                    itemsIndexed((0 until pageCount).toList(), key = { _, p -> p }) { _, pageIdx ->
                                        val cached = remember(file, pageIdx) {
                                            PdfStudioEngine.getCachedPdfPageBitmap(file, pageIdx, maxWidthPx = 1280)
                                        }
                                        var bmp by remember(file, pageIdx) { mutableStateOf(cached) }
                                        LaunchedEffect(file, pageIdx) {
                                            bmp = PdfStudioEngine.renderPdfPageBitmap(file, pageIdx, maxWidthPx = 1280)
                                        }
                                        Column(
                                            modifier = Modifier.width(scaledPageW),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            val b = bmp
                                            if (b != null) {
                                                Image(
                                                    bitmap = b.asImageBitmap(),
                                                    contentDescription = "Page ${pageIdx + 1}",
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(b.width.toFloat() / b.height.coerceAtLeast(1))
                                                        .shadow(3.dp, RoundedCornerShape(4.dp))
                                                        .background(Color.White),
                                                )
                                            } else {
                                                Box(
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(defaultAspect)
                                                        .background(Color.White),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                                }
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text("${pageIdx + 1} / $pageCount", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = extraColors.chromeSurface,
            modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton(onClick = { zoom = 1f }) { Text("100%") }
                TextButton(onClick = { zoom = 1.5f }) { Text("150%") }
                TextButton(onClick = { zoom = 2f }) { Text("200%") }
                TextButton(onClick = onSavePdf) { Text("PDF") }
            }
        }
    }
}

@Composable
fun PdfPageOrganizerScreen(
    document: WordDocument,
    onBack: () -> Unit,
    onSaveTransforms: (List<PdfPageTransform>) -> Unit,
    onExtractSelected: (List<Int>) -> Unit,
) {
    val context = LocalContext.current
    val extraColors = LocalWordDocColors.current
    val strings = LocalUiStrings.current
    val sourceFile = remember(document.sourcePdfFile) { document.sourcePdfFile?.let { PdfStudioEngine.getPdfFile(context, it) } }
    val items = remember(document.id) {
        mutableStateListOf<PdfPageTransform>().apply {
            addAll(document.pdfPageTransforms.ifEmpty {
                val cnt = sourceFile?.let { PdfStudioEngine.getPageCount(it) } ?: 1
                List(cnt) { PdfPageTransform(it) }
            })
        }
    }
    val selectedIndices = remember { mutableStateListOf<Int>() }

    BackHandler(onBack = onBack)

    Column(modifier = Modifier.fillMaxSize().background(extraColors.deskBackground)) {
        Surface(
            color = extraColors.chromeSurface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, strings.close) }
                Text("${strings.pageOrganizer} (${items.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (selectedIndices.isNotEmpty()) {
                    TextButton(onClick = { onExtractSelected(selectedIndices.sorted()) }) {
                        Text("Split (${selectedIndices.size})")
                    }
                }
                IconButton(onClick = { items.add(PdfPageTransform(-1, 0, isBlank = true)) }) {
                    Icon(Icons.Outlined.Add, "Blank page")
                }
                TextButton(onClick = { onSaveTransforms(items.toList()); onBack() }) { Text(strings.done) }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f).fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            itemsIndexed(items) { idx, tx ->
                val isSelected = selectedIndices.contains(idx)
                var thumb by remember(tx.sourcePageIndex, tx.rotationDeg, tx.isBlank) {
                    mutableStateOf(
                        if (!tx.isBlank && sourceFile != null) {
                            PdfStudioEngine.getCachedPdfPageBitmap(sourceFile, tx.sourcePageIndex, maxWidthPx = 420, rotationDeg = tx.rotationDeg)
                        } else null
                    )
                }
                LaunchedEffect(tx.sourcePageIndex, tx.rotationDeg, tx.isBlank) {
                    if (!tx.isBlank && sourceFile != null) {
                        thumb = PdfStudioEngine.renderPdfPageBitmap(sourceFile, tx.sourcePageIndex, maxWidthPx = 420, rotationDeg = tx.rotationDeg)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier
                        .border(if (isSelected) 2.dp else 0.7.dp, if (isSelected) MaterialTheme.colorScheme.primary else extraColors.subtleDivider, RoundedCornerShape(10.dp))
                        .clickable {
                            if (isSelected) selectedIndices.remove(idx) else selectedIndices.add(idx)
                        },
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier.fillMaxWidth().aspectRatio(0.75f).clip(RoundedCornerShape(6.dp)).background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (tx.isBlank) {
                                Text("Blank", fontSize = 11.sp, color = Color.Gray)
                            } else {
                                thumb?.let { Image(bitmap = it.asImageBitmap(), contentDescription = "Page ${idx + 1}", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Black.copy(alpha = 0.6f),
                                modifier = Modifier.align(Alignment.TopStart).padding(4.dp),
                            ) {
                                Text("${idx + 1}", color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            IconButton(onClick = { if (idx > 0) { val m = items.removeAt(idx); items.add(idx - 1, m) } }) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Move left", modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { items[idx] = tx.copy(rotationDeg = (tx.rotationDeg + 90) % 360) }) {
                                Icon(Icons.Outlined.RotateRight, "Rotate", modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { items.add(idx + 1, tx) }) {
                                Icon(Icons.Outlined.ContentCopy, "Duplicate", modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { if (items.size > 1) { items.removeAt(idx); selectedIndices.remove(idx) } }) {
                                Icon(Icons.Outlined.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { if (idx < items.lastIndex) { val m = items.removeAt(idx); items.add(idx + 1, m) } }) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowForward, "Move right", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
