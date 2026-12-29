package com.example.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DividerStyle
import com.example.data.model.DocAlign
import com.example.data.model.DocBlock
import com.example.data.model.FindMatch
import com.example.data.model.ListType
import com.example.data.model.ParagraphKind
import com.example.data.model.TableStylePreset
import com.example.data.util.ImageHelper
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.resolveFontFamily

@Composable
fun ParagraphBlockItem(
    block: DocBlock.Paragraph,
    numberIndex: Int,
    inkColor: Color,
    mutedInkColor: Color,
    zoomScale: Float,
    matches: List<FindMatch>,
    activeMatch: FindMatch?,
    requestFocus: Boolean,
    isFirstBlock: Boolean,
    onFocusConsumed: () -> Unit,
    onFocused: (TextRange) -> Unit,
    onTextChange: (String, TextRange) -> Unit,
    onMergeWithPrevious: () -> Unit,
    onToggleChecklist: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    val focusRequester = remember(block.id) { FocusRequester() }

    val annotated = remember(block.text, block.spans, matches, activeMatch, primary) {
        RichTextHelper.buildAnnotatedString(block, matches, activeMatch, primary)
    }

    var tfv by remember(block.id) {
        mutableStateOf(TextFieldValue(annotatedString = annotated, selection = TextRange(block.text.length)))
    }

    // Keep TextFieldValue synced when undo/redo/formatting/replace updates block externally
    LaunchedEffect(annotated, block.text) {
        if (tfv.text != block.text || tfv.annotatedString.spanStyles != annotated.spanStyles) {
            val safeSel = TextRange(
                tfv.selection.start.coerceIn(0, block.text.length),
                tfv.selection.end.coerceIn(0, block.text.length),
            )
            tfv = tfv.copy(annotatedString = annotated, selection = safeSel)
        }
    }

    LaunchedEffect(requestFocus) {
        if (requestFocus) {
            runCatching { focusRequester.requestFocus() }
            onFocusConsumed()
        }
    }

    val textAlign = when (block.align) {
        DocAlign.CENTER -> TextAlign.Center
        DocAlign.RIGHT -> TextAlign.End
        DocAlign.JUSTIFY -> TextAlign.Justify
        DocAlign.LEFT -> TextAlign.Start
    }

    val baseFont = if (block.kind == ParagraphKind.CODE) JetBrainsMonoFontFamily else resolveFontFamily(block.defaultFontFamily)
    val baseSize = (block.defaultFontSizeSp * zoomScale).coerceIn(10f, 76f)
    val textStyle = TextStyle(
        fontFamily = baseFont,
        fontSize = baseSize.sp,
        lineHeight = (baseSize * block.lineSpacingMultiplier).sp,
        fontWeight = if (block.kind.isBoldDefault) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (block.kind == ParagraphKind.QUOTE) FontStyle.Italic else FontStyle.Normal,
        color = when (block.kind) {
            ParagraphKind.SUBTITLE -> mutedInkColor
            else -> inkColor
        }.let { if (block.listType == ListType.CHECKLIST && block.isChecked) it.copy(alpha = 0.52f) else it },
        textAlign = textAlign,
        textDecoration = if (block.listType == ListType.CHECKLIST && block.isChecked) TextDecoration.LineThrough else TextDecoration.None,
    )

    val isQuoteOrCallout = block.kind == ParagraphKind.QUOTE || block.kind == ParagraphKind.CALLOUT
    val containerBg = when {
        block.shadingColorArgb != null && (block.shadingColorArgb ushr 24) > 0 -> Color(block.shadingColorArgb)
        block.kind == ParagraphKind.CALLOUT -> primary.copy(alpha = 0.08f)
        block.kind == ParagraphKind.CODE -> inkColor.copy(alpha = 0.06f)
        else -> Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = (block.indentLevel * 18).dp,
                bottom = block.spaceAfterDp.dp,
            )
            .clip(RoundedCornerShape(if (isQuoteOrCallout || block.kind == ParagraphKind.CODE) 6.dp else 0.dp))
            .background(containerBg)
            .let { mod ->
                if (isQuoteOrCallout) {
                    mod.padding(start = 0.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
                } else if (block.kind == ParagraphKind.CODE) {
                    mod.padding(horizontal = 10.dp, vertical = 8.dp)
                } else mod
            },
        verticalAlignment = Alignment.Top,
    ) {
        if (isQuoteOrCallout) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(26.dp)
                    .background(primary.copy(alpha = 0.78f), RoundedCornerShape(2.dp))
            )
            Spacer(Modifier.width(10.dp))
        }

        when (block.listType) {
            ListType.BULLET -> {
                Text(
                    text = "•",
                    style = textStyle.copy(fontWeight = FontWeight.Bold, color = primary),
                    modifier = Modifier.padding(end = 8.dp, top = 0.dp),
                )
            }
            ListType.NUMBERED -> {
                Text(
                    text = "$numberIndex.",
                    style = textStyle.copy(color = primary, fontWeight = FontWeight.Medium),
                    modifier = Modifier.padding(end = 6.dp),
                )
            }
            ListType.CHECKLIST -> {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(24.dp)
                        .clickable(onClick = onToggleChecklist)
                        .padding(end = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (block.isChecked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                        contentDescription = if (block.isChecked) "Checked" else "Unchecked",
                        tint = if (block.isChecked) primary else mutedInkColor,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
            ListType.NONE -> Unit
        }

        BasicTextField(
            value = tfv,
            onValueChange = { updated ->
                val textChanged = updated.text != tfv.text
                tfv = if (textChanged) {
                    updated.copy(
                        annotatedString = RichTextHelper.buildAnnotatedString(
                            block.copy(
                                text = updated.text,
                                spans = RichTextHelper.adjustSpansForTextEdit(block.text, updated.text, block.spans),
                            ),
                            matches,
                            activeMatch,
                            primary,
                        )
                    )
                } else {
                    updated
                }
                if (textChanged) {
                    onTextChange(updated.text, updated.selection)
                } else {
                    onFocused(updated.selection)
                }
            },
            textStyle = textStyle,
            cursorBrush = SolidColor(primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onFocusChanged { fs ->
                    if (fs.isFocused) onFocused(tfv.selection)
                }
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown &&
                        ev.key == Key.Backspace &&
                        tfv.selection.start == 0 &&
                        tfv.selection.end == 0 &&
                        (!isFirstBlock || block.listType != ListType.NONE)
                    ) {
                        onMergeWithPrevious()
                        true
                    } else false
                },
            decorationBox = { inner ->
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (block.text.isEmpty() && isFirstBlock && block.kind == ParagraphKind.NORMAL) {
                        Text(
                            text = "Type here…",
                            style = textStyle.copy(color = mutedInkColor.copy(alpha = 0.5f)),
                        )
                    }
                    inner()
                }
            },
        )
    }
}

@Composable
fun TableBlockItem(
    block: DocBlock.Table,
    isActive: Boolean,
    inkColor: Color,
    zoomScale: Float,
    onSelect: () -> Unit,
    onCellChange: (row: Int, col: Int, text: String) -> Unit,
    onAddRow: () -> Unit,
    onAddCol: () -> Unit,
    onRemoveRow: () -> Unit,
    onRemoveCol: () -> Unit,
    onCycleStyle: () -> Unit,
    onDelete: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    val borderColor = MaterialTheme.colorScheme.outline
    val colCount = block.rows.maxOfOrNull { it.size } ?: 1
    val cellWidth = (118f * zoomScale).coerceIn(92f, 175f).dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clickable(onClick = onSelect),
    ) {
        if (isActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onAddRow) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add row", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onRemoveRow) {
                    Icon(Icons.Outlined.Remove, contentDescription = "Remove row", modifier = Modifier.size(18.dp))
                }
                Text("Row", style = MaterialTheme.typography.labelSmall, color = inkColor.copy(alpha = 0.7f))
                Spacer(Modifier.width(6.dp))
                IconButton(onClick = onAddCol) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add column", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onRemoveCol) {
                    Icon(Icons.Outlined.Remove, contentDescription = "Remove column", modifier = Modifier.size(18.dp))
                }
                Text("Col", style = MaterialTheme.typography.labelSmall, color = inkColor.copy(alpha = 0.7f))
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onCycleStyle) {
                    Icon(Icons.Outlined.Palette, contentDescription = "Table style", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete table", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .border(0.75.dp, if (isActive) primary else borderColor, RoundedCornerShape(4.dp))
                .clip(RoundedCornerShape(4.dp)),
        ) {
            block.rows.forEachIndexed { rIdx, row ->
                val isHdr = block.hasHeaderRow && rIdx == 0
                val rowBg = when {
                    isHdr && block.stylePreset == TableStylePreset.BLUE_HEADER -> primary
                    block.stylePreset == TableStylePreset.STRIPED && rIdx % 2 == 1 -> primary.copy(alpha = 0.06f)
                    isHdr && block.stylePreset == TableStylePreset.CLASSIC -> primary.copy(alpha = 0.1f)
                    else -> Color.Transparent
                }
                val cellTextColor = if (isHdr && block.stylePreset == TableStylePreset.BLUE_HEADER) {
                    MaterialTheme.colorScheme.onPrimary
                } else inkColor

                Row(modifier = Modifier.background(rowBg)) {
                    for (cIdx in 0 until colCount) {
                        val cell = row.getOrNull(cIdx) ?: continue
                        val showVertBorder = block.stylePreset != TableStylePreset.MINIMAL
                        Box(
                            modifier = Modifier
                                .width(cellWidth)
                                .let {
                                    if (showVertBorder) it.border(0.5.dp, borderColor.copy(alpha = 0.7f))
                                    else it.padding(bottom = 0.5.dp)
                                }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                        ) {
                            BasicTextField(
                                value = cell.text,
                                onValueChange = { onCellChange(rIdx, cIdx, it) },
                                textStyle = TextStyle(
                                    fontSize = (12.5f * zoomScale).sp,
                                    color = cellTextColor,
                                    fontWeight = if (cell.bold || isHdr) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                cursorBrush = SolidColor(cellTextColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { if (it.isFocused) onSelect() },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImageBlockItem(
    block: DocBlock.Image,
    isActive: Boolean,
    mutedInkColor: Color,
    onSelect: () -> Unit,
    onWidthChange: (Float) -> Unit,
    onCaptionChange: (String) -> Unit,
    onAlignChange: (DocAlign) -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    var bitmap by remember(block.fileName) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(block.fileName) {
        bitmap = ImageHelper.loadBitmap(context, block.fileName, 1080)
    }

    val align = when (block.align) {
        DocAlign.LEFT -> Alignment.Start
        DocAlign.RIGHT -> Alignment.End
        else -> Alignment.CenterHorizontally
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clickable(onClick = onSelect),
        horizontalAlignment = align,
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = block.caption.ifBlank { "Embedded image" },
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(block.widthFraction.coerceIn(0.25f, 1.0f))
                    .clip(RoundedCornerShape(6.dp))
                    .let {
                        if (isActive) it.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp))
                        else it
                    },
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(100.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text("Image", style = MaterialTheme.typography.bodySmall, color = mutedInkColor)
            }
        }

        if (isActive) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onAlignChange(DocAlign.LEFT) }) {
                            Icon(Icons.AutoMirrored.Outlined.FormatAlignLeft, contentDescription = "Align left", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onAlignChange(DocAlign.CENTER) }) {
                            Icon(Icons.Outlined.FormatAlignCenter, contentDescription = "Align center", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onAlignChange(DocAlign.RIGHT) }) {
                            Icon(Icons.AutoMirrored.Outlined.FormatAlignRight, contentDescription = "Align right", modifier = Modifier.size(18.dp))
                        }
                        Slider(
                            value = block.widthFraction,
                            onValueChange = onWidthChange,
                            valueRange = 0.3f..1.0f,
                            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                        )
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete image", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                    BasicTextField(
                        value = block.caption,
                        onValueChange = onCaptionChange,
                        textStyle = TextStyle(fontSize = 12.sp, fontStyle = FontStyle.Italic, color = mutedInkColor, textAlign = TextAlign.Center),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        decorationBox = { inner ->
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                if (block.caption.isEmpty()) Text("Caption", fontSize = 12.sp, color = mutedInkColor.copy(alpha = 0.6f))
                                inner()
                            }
                        },
                    )
                }
            }
        } else if (block.caption.isNotBlank()) {
            Text(
                text = block.caption,
                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                color = mutedInkColor,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
fun DividerBlockItem(
    block: DocBlock.Divider,
    isActive: Boolean,
    mutedInkColor: Color,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (block.style == DividerStyle.DASHED) {
            Canvas(modifier = Modifier.weight(1f).height(2.dp)) {
                drawLine(
                    color = mutedInkColor.copy(alpha = 0.6f),
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                )
            }
        } else {
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = if (block.style == DividerStyle.THICK) 2.5.dp else 1.dp,
                color = mutedInkColor.copy(alpha = if (block.style == DividerStyle.THICK) 0.7f else 0.45f),
            )
        }
        if (isActive) {
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete divider", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun PageBreakBlockItem(
    isActive: Boolean,
    mutedInkColor: Color,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(modifier = Modifier.weight(1f).height(1.dp)) {
            drawLine(
                color = mutedInkColor.copy(alpha = 0.5f),
                start = Offset(0f, 0f),
                end = Offset(size.width, 0f),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
            )
        }
        Text(
            text = "PAGE BREAK",
            style = MaterialTheme.typography.labelSmall,
            color = mutedInkColor,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        Canvas(modifier = Modifier.weight(1f).height(1.dp)) {
            drawLine(
                color = mutedInkColor.copy(alpha = 0.5f),
                start = Offset(0f, 0f),
                end = Offset(size.width, 0f),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
            )
        }
        if (isActive) {
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete page break", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            }
        }
    }
}
