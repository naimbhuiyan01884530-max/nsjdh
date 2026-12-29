package com.example.ui.editor

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.io.PdfExportEngine
import com.example.data.io.PdfStudioEngine
import com.example.data.model.PdfPageTransform
import com.example.data.model.WordDocument
import com.example.ui.i18n.LocalUiStrings
import com.example.ui.theme.LocalWordDocColors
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
    var pdfFile by remember { mutableStateOf<File?>(null) }
    var pageCount by remember { mutableStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var zoom by remember { mutableFloatStateOf(1f) }

    BackHandler(onBack = onBack)

    LaunchedEffect(document.id, document.updatedAt) {
        isLoading = true
        val tmp = File(context.cacheDir, "preview_${document.id}.pdf")
        runCatching {
            tmp.outputStream().use { PdfExportEngine.exportPdf(context, document, it) }
            pageCount = PdfStudioEngine.getPageCount(tmp)
            pdfFile = tmp
        }
        isLoading = false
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
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, strings.close) }
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.preview, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("${document.pageSetup.pageSize.label} (${document.pageSetup.effWidthPt()}×${document.pageSetup.effHeightPt()})  •  ${pageCount}p  •  ${(zoom * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onSavePdf) { Icon(Icons.Outlined.Download, strings.save) }
                IconButton(onClick = onPrint) { Icon(Icons.Outlined.Print, strings.print) }
                IconButton(onClick = onSharePdf) { Icon(Icons.Outlined.Share, strings.share) }
            }
        }

        if (isLoading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.5.dp)
            }
        } else {
            val file = pdfFile
            val hScroll = rememberScrollState()
            val pageAspect = (document.pageSetup.effWidthPt().toFloat() / document.pageSetup.effHeightPt().toFloat().coerceAtLeast(1f)).coerceIn(0.45f, 2.2f)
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
                    if (file != null) {
                        itemsIndexed((0 until pageCount).toList(), key = { _, p -> p }) { _, pageIdx ->
                            var bmp by remember(file, pageIdx) { mutableStateOf<Bitmap?>(null) }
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
                                            .aspectRatio(pageAspect)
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
                var thumb by remember(tx.sourcePageIndex, tx.rotationDeg, tx.isBlank) { mutableStateOf<Bitmap?>(null) }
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
