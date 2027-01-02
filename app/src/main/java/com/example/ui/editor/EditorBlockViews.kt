package com.example.ui.editor

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.BorderOuter
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DividerStyle
import com.example.data.model.DocAlign
import com.example.data.model.DocBlock
import com.example.data.model.FindMatch
import com.example.data.model.ImageFilterMode
import com.example.data.model.ImageFrameStyle
import com.example.data.model.ListType
import com.example.data.model.NumberingStyle
import com.example.data.model.ParagraphBorderStyle
import com.example.data.model.ParagraphKind
import com.example.data.model.TableBorderStyle
import com.example.data.model.TableStylePreset
import com.example.data.model.TextEffectStyle
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.style.TextDirection
import com.example.data.util.ImageHelper
import com.example.data.util.ScanFilterHelper
import com.example.data.util.TableFormulaEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.resolveFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun formatListMarker(index: Int, style: NumberingStyle): String = when (style) {
    NumberingStyle.DECIMAL -> "$index."
    NumberingStyle.ALPHA -> "${('a' + ((index - 1) % 26))}."
    NumberingStyle.ROMAN -> romanLower(index) + "."
    NumberingStyle.OUTLINE -> "1.$index"
}

private fun romanLower(n: Int): String {
    val map = listOf(10 to "x", 9 to "ix", 5 to "v", 4 to "iv", 1 to "i")
    var num = n.coerceAtLeast(1)
    val sb = StringBuilder()
    for ((v, s) in map) {
        while (num >= v) { sb.append(s); num -= v }
    }
    return sb.toString()
}

@Composable
fun ParagraphBlockItem(
    block: DocBlock.Paragraph,
    numberIndex: Int,
    lineNumber: Int,
    showLineNumbers: Boolean,
    dimmed: Boolean,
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
    isActive: Boolean = false,
    showFormattingMarks: Boolean = false,
    readOnlyDoc: Boolean = false,
) {
    val primary = MaterialTheme.colorScheme.primary
    val focusRequester = remember(block.id) { FocusRequester() }
    val caretAlpha = rememberSmoothCaretAlpha(isActive && !block.locked && !readOnlyDoc)

    val annotated = remember(block.text, block.spans, block.defaultFontFamily, matches, activeMatch, primary) {
        RichTextHelper.buildAnnotatedString(block, matches, activeMatch, primary)
    }

    var tfv by remember(block.id) {
        mutableStateOf(TextFieldValue(annotatedString = annotated, selection = TextRange(block.text.length)))
    }
    var lastLocalText by remember(block.id) { mutableStateOf(block.text) }
    var lastKnownSpans by remember(block.id) { mutableStateOf(block.spans) }

    LaunchedEffect(block.text, block.spans, matches, activeMatch) {
        val textChangedExternally = block.text != lastLocalText
        val spansChangedExternally = block.spans != lastKnownSpans
        if (textChangedExternally || spansChangedExternally) {
            val safeSel = TextRange(
                tfv.selection.start.coerceIn(0, block.text.length),
                tfv.selection.end.coerceIn(0, block.text.length),
            )
            val preserveComposition = if (!textChangedExternally) tfv.composition else null
            tfv = tfv.copy(
                annotatedString = annotated,
                selection = safeSel,
                composition = preserveComposition,
            )
            lastLocalText = block.text
            lastKnownSpans = block.spans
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
    val baseSize = (block.defaultFontSizeSp * zoomScale).coerceIn(8f, 44f)
    val exactLineH = (PageLayoutSpec.paragraphLineHeightPt(block) * zoomScale)
    val fxShadow = when (block.textEffect) {
        TextEffectStyle.SHADOW -> Shadow(color = inkColor.copy(alpha = 0.42f), offset = Offset(2f, 2f), blurRadius = 4f)
        TextEffectStyle.OUTLINE -> Shadow(color = inkColor.copy(alpha = 0.7f), offset = Offset(0f, 0f), blurRadius = 2.5f)
        TextEffectStyle.GLOW -> Shadow(color = primary.copy(alpha = 0.65f), offset = Offset(0f, 0f), blurRadius = 9f)
        TextEffectStyle.NONE -> null
    }
    val textStyle = TextStyle(
        fontFamily = baseFont,
        fontSize = baseSize.sp,
        lineHeight = exactLineH.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.None,
        ),
        letterSpacing = if (block.letterSpacingSp != 0f) block.letterSpacingSp.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
        textDirection = if (block.isRtl) TextDirection.Rtl else TextDirection.Content,
        shadow = fxShadow,
        fontWeight = if (block.kind.isBoldDefault) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (block.kind == ParagraphKind.QUOTE) FontStyle.Italic else FontStyle.Normal,
        color = when {
            block.textEffect == TextEffectStyle.OUTLINE -> inkColor.copy(alpha = 0.25f)
            block.kind == ParagraphKind.SUBTITLE -> mutedInkColor
            else -> inkColor
        }.let { if (block.listType == ListType.CHECKLIST && block.isChecked) it.copy(alpha = 0.52f) else it },
        textAlign = if (block.isRtl && block.align == DocAlign.LEFT) TextAlign.End else textAlign,
        textDecoration = if (block.listType == ListType.CHECKLIST && block.isChecked) TextDecoration.LineThrough else TextDecoration.None,
    )

    val isQuoteOrCallout = block.kind == ParagraphKind.QUOTE || block.kind == ParagraphKind.CALLOUT
    val containerBg = when {
        block.shadingColorArgb != null && (block.shadingColorArgb ushr 24) > 0 -> Color(block.shadingColorArgb)
        block.kind == ParagraphKind.CALLOUT -> primary.copy(alpha = 0.08f)
        block.kind == ParagraphKind.CODE -> inkColor.copy(alpha = 0.06f)
        else -> Color.Transparent
    }
    val activeBarColor = if (block.locked) Color(0xFFE07A5F) else primary.copy(alpha = 0.72f)
    val showLeftBarOverlay = isActive && !isQuoteOrCallout && block.borderStyle != ParagraphBorderStyle.LEFT_ACCENT

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (dimmed) 0.34f else 1f)
            .padding(
                start = (block.indentLevel * PageLayoutSpec.INDENT_STEP_PT + block.firstLineIndentDp).dp,
                top = block.spaceBeforeDp.dp,
                bottom = PageLayoutSpec.paragraphSpaceAfterPt(block).dp,
            )
            .drawBehind {
                if (showLeftBarOverlay) {
                    val barW = 2.5.dp.toPx()
                    val barH = minOf(size.height, 20.dp.toPx())
                    drawRoundRect(
                        color = activeBarColor,
                        topLeft = Offset(-5.5.dp.toPx(), 1.dp.toPx()),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    )
                }
            }
            .clip(RoundedCornerShape(if (isQuoteOrCallout || block.kind == ParagraphKind.CODE || block.borderStyle == ParagraphBorderStyle.BOX) 6.dp else 0.dp))
            .background(containerBg)
            .let { mod ->
                when (block.borderStyle) {
                    ParagraphBorderStyle.BOX -> mod.border(1.dp, primary.copy(alpha = 0.45f), RoundedCornerShape(6.dp)).padding(8.dp)
                    ParagraphBorderStyle.TOP_BOTTOM -> mod.border(0.8.dp, mutedInkColor.copy(alpha = 0.4f)).padding(vertical = 6.dp, horizontal = 4.dp)
                    else -> mod
                }
            }
            .let { mod ->
                if (isQuoteOrCallout) mod.padding(start = 0.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
                else if (block.kind == ParagraphKind.CODE) mod.padding(horizontal = 10.dp, vertical = 8.dp)
                else mod
            },
        verticalAlignment = Alignment.Top,
    ) {
        if (showLineNumbers) {
            Text(
                text = lineNumber.toString(),
                fontSize = 10.sp,
                color = mutedInkColor.copy(alpha = 0.55f),
                modifier = Modifier.width(24.dp).padding(top = 3.dp, end = 4.dp),
                textAlign = TextAlign.End,
            )
        }

        if (isQuoteOrCallout || block.borderStyle == ParagraphBorderStyle.LEFT_ACCENT) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(26.dp)
                    .background(primary.copy(alpha = 0.78f), RoundedCornerShape(2.dp))
            )
            Spacer(Modifier.width((PageLayoutSpec.QUOTE_BAR_RESERVE_PT - 3f).dp))
        }

        when (block.listType) {
            ListType.BULLET -> {
                Box(modifier = Modifier.width(PageLayoutSpec.LIST_MARKER_RESERVE_PT.dp), contentAlignment = Alignment.TopStart) {
                    Text(
                        text = block.bulletGlyph.glyph,
                        style = textStyle.copy(fontWeight = FontWeight.Bold, color = primary),
                    )
                }
            }
            ListType.NUMBERED -> {
                Box(modifier = Modifier.width(PageLayoutSpec.LIST_MARKER_RESERVE_PT.dp), contentAlignment = Alignment.TopStart) {
                    Text(
                        text = formatListMarker(numberIndex, block.numberingStyle),
                        style = textStyle.copy(color = primary, fontWeight = FontWeight.Medium),
                        maxLines = 1,
                    )
                }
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

        if (block.dropCap && block.text.isNotEmpty() && block.listType == ListType.NONE) {
            Text(
                text = block.text.first().uppercase(),
                fontFamily = baseFont,
                fontSize = (baseSize * 2.2f).sp,
                fontWeight = FontWeight.Bold,
                color = primary,
                lineHeight = (baseSize * 2.0f).sp,
                modifier = Modifier.padding(end = 4.dp),
            )
        }

        val hasInlineMath = remember(block.text) { com.example.data.util.MathAutoDetector.hasInlineMath(block.text) }
        if (!isActive && hasInlineMath) {
            @OptIn(ExperimentalLayoutApi::class)
            val inlineSegs = remember(block.text) { com.example.data.util.MathAutoDetector.splitInlineMathSegments(block.text) }
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier
                    .weight(1f)
                    .noRippleClickable { onFocused(TextRange(block.text.length)) },
                itemVerticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                inlineSegs.forEach { seg ->
                    when (seg) {
                        is com.example.data.util.InlineMathSegment.Plain -> {
                            val subStart = block.text.indexOf(seg.text).coerceAtLeast(0)
                            val subEnd = (subStart + seg.text.length).coerceAtMost(annotated.length)
                            val styledSeg = if (subEnd > subStart && subStart < annotated.length) {
                                annotated.subSequence(subStart, subEnd)
                            } else {
                                androidx.compose.ui.text.AnnotatedString(seg.text)
                            }
                            Text(text = styledSeg, style = textStyle)
                        }
                        is com.example.data.util.InlineMathSegment.MathExpr -> {
                            MathEquationView(
                                formula = seg.latex,
                                color = inkColor,
                                fontSizeSp = (baseSize * 1.04f).coerceIn(11f, 28f),
                                align = com.example.data.model.EquationAlign.LEFT,
                                autoWrap = false,
                                maxWidthDp = 280f,
                                wrapContentWidth = true,
                            )
                        }
                    }
                }
            }
        } else {
            BasicTextField(
                value = tfv,
                onValueChange = { updated ->
                    val textChanged = updated.text != tfv.text
                    if (textChanged) {
                        val nextSpans = RichTextHelper.adjustSpansForTextEdit(lastLocalText, updated.text, block.spans)
                        lastLocalText = updated.text
                        lastKnownSpans = nextSpans
                        tfv = updated.copy(
                            annotatedString = RichTextHelper.buildAnnotatedString(
                                block.copy(text = updated.text, spans = nextSpans),
                                matches,
                                activeMatch,
                                primary,
                            )
                        )
                        onTextChange(updated.text, updated.selection)
                    } else {
                        tfv = tfv.copy(selection = updated.selection, composition = updated.composition)
                        onFocused(updated.selection)
                    }
                },
                textStyle = textStyle,
                readOnly = block.locked || readOnlyDoc,
                cursorBrush = SolidColor(if (block.locked || readOnlyDoc) Color.Transparent else primary.copy(alpha = caretAlpha)),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .onFocusChanged { fs -> if (fs.isFocused) onFocused(tfv.selection) }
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
                                style = textStyle.copy(color = mutedInkColor.copy(alpha = 0.48f)),
                            )
                        }
                        inner()
                    }
                },
            )
        }
        if (showFormattingMarks) {
            Text(
                text = "¶",
                fontSize = (baseSize * 0.78f).sp,
                color = primary.copy(alpha = 0.48f),
                modifier = Modifier.padding(start = 2.dp, top = 1.dp),
            )
        }
    }
}

/**
 * Editable visual slice of a long DocBlock.Paragraph split across multiple fixed-height pages.
 * Changes inside [slice.startChar..slice.endChar) patch seamlessly back into the unified parent
 * paragraph while preserving undo/redo, rich spans, and Bengali conjunct shaping.
 */
@Composable
fun ParagraphSliceItem(
    block: DocBlock.Paragraph,
    slice: PageFragment.ParagraphSlice,
    numberIndex: Int,
    lineNumber: Int,
    showLineNumbers: Boolean,
    dimmed: Boolean,
    inkColor: Color,
    mutedInkColor: Color,
    zoomScale: Float,
    matches: List<FindMatch>,
    activeMatch: FindMatch?,
    requestFocus: Boolean,
    requestedGlobalCursor: Int?,
    isFirstBlock: Boolean,
    onFocusConsumed: () -> Unit,
    onFocused: (TextRange) -> Unit,
    onSliceTextChange: (String, TextRange) -> Unit,
    onMergeWithPrevious: () -> Unit,
    onToggleChecklist: () -> Unit,
    isActive: Boolean = false,
) {
    val primary = MaterialTheme.colorScheme.primary
    val safeStart = slice.startChar.coerceIn(0, block.text.length)
    val safeEnd = slice.endChar.coerceIn(safeStart, block.text.length)
    val sliceText = block.text.substring(safeStart, safeEnd)
    val focusKey = "${block.id}_${slice.startChar}_${slice.isFirstSlice}"
    val focusRequester = remember(block.id, slice.isFirstSlice, slice.blockIndex) { FocusRequester() }
    val bringIntoView = remember(block.id, slice.isFirstSlice) { BringIntoViewRequester() }

    val annotated = remember(block.text, block.spans, block.defaultFontFamily, safeStart, safeEnd, matches, activeMatch, primary) {
        RichTextHelper.buildAnnotatedStringForSlice(block, safeStart, safeEnd, matches, activeMatch, primary)
    }

    var tfv by remember(block.id, slice.isFirstSlice, slice.blockIndex) {
        val initSel = requestedGlobalCursor?.let { (it - safeStart).coerceIn(0, sliceText.length) } ?: sliceText.length
        mutableStateOf(TextFieldValue(annotatedString = annotated, selection = TextRange(initSel)))
    }
    val caretAlpha = rememberSmoothCaretAlpha(isActive && !block.locked)
    var lastLocalSliceText by remember(block.id, slice.isFirstSlice, slice.blockIndex) { mutableStateOf(sliceText) }
    var lastKnownSliceSpans by remember(block.id, slice.isFirstSlice, slice.blockIndex) { mutableStateOf(block.spans) }

    LaunchedEffect(sliceText, block.spans, matches, activeMatch) {
        val textChangedExternally = sliceText != lastLocalSliceText
        val spansChangedExternally = block.spans != lastKnownSliceSpans
        if (textChangedExternally || spansChangedExternally) {
            val safeSel = TextRange(
                tfv.selection.start.coerceIn(0, sliceText.length),
                tfv.selection.end.coerceIn(0, sliceText.length),
            )
            tfv = tfv.copy(
                annotatedString = annotated,
                selection = safeSel,
                composition = if (!textChangedExternally) tfv.composition else null,
            )
            lastLocalSliceText = sliceText
            lastKnownSliceSpans = block.spans
        }
    }

    LaunchedEffect(requestFocus, requestedGlobalCursor, focusKey) {
        if (requestFocus) {
            val targetLocal = (requestedGlobalCursor ?: safeStart).let { (it - safeStart).coerceIn(0, sliceText.length) }
            tfv = tfv.copy(annotatedString = annotated, selection = TextRange(targetLocal))
            runCatching { focusRequester.requestFocus() }
            runCatching { bringIntoView.bringIntoView() }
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
    val baseSize = (block.defaultFontSizeSp * zoomScale).coerceIn(8f, 44f)
    val exactLineH = (PageLayoutSpec.paragraphLineHeightPt(block) * zoomScale)
    val textStyle = TextStyle(
        fontFamily = baseFont,
        fontSize = baseSize.sp,
        lineHeight = exactLineH.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.None,
        ),
        letterSpacing = if (block.letterSpacingSp != 0f) block.letterSpacingSp.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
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
    val activeBarColor = if (block.locked) Color(0xFFE07A5F) else primary.copy(alpha = 0.72f)
    val showLeftBarOverlay = isActive && !isQuoteOrCallout && block.borderStyle != ParagraphBorderStyle.LEFT_ACCENT

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoView)
            .alpha(if (dimmed) 0.34f else 1f)
            .padding(
                start = (block.indentLevel * PageLayoutSpec.INDENT_STEP_PT + if (slice.isFirstSlice) block.firstLineIndentDp else 0f).dp,
                top = if (slice.isFirstSlice) block.spaceBeforeDp.dp else PageLayoutSpec.CONTINUATION_SLICE_TOP_PAD_PT.dp,
                bottom = if (slice.isLastSlice) PageLayoutSpec.paragraphSpaceAfterPt(block).dp else 0.dp,
            )
            .drawBehind {
                if (showLeftBarOverlay) {
                    val barW = 2.5.dp.toPx()
                    val barH = minOf(size.height, 20.dp.toPx())
                    drawRoundRect(
                        color = activeBarColor,
                        topLeft = Offset(-5.5.dp.toPx(), 1.dp.toPx()),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    )
                }
            }
            .clip(RoundedCornerShape(if (isQuoteOrCallout || block.kind == ParagraphKind.CODE || block.borderStyle == ParagraphBorderStyle.BOX) 6.dp else 0.dp))
            .background(containerBg)
            .let { mod ->
                if (isQuoteOrCallout) mod.padding(start = 0.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
                else if (block.kind == ParagraphKind.CODE) mod.padding(horizontal = 10.dp, vertical = 8.dp)
                else mod
            },
        verticalAlignment = Alignment.Top,
    ) {
        if (showLineNumbers && slice.isFirstSlice) {
            Text(
                text = lineNumber.toString(),
                fontSize = 10.sp,
                color = mutedInkColor.copy(alpha = 0.55f),
                modifier = Modifier.width(24.dp).padding(top = 3.dp, end = 4.dp),
                textAlign = TextAlign.End,
            )
        } else if (showLineNumbers) {
            Spacer(Modifier.width(24.dp))
        }

        if (isQuoteOrCallout || block.borderStyle == ParagraphBorderStyle.LEFT_ACCENT) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(26.dp)
                    .background(primary.copy(alpha = 0.78f), RoundedCornerShape(2.dp))
            )
            Spacer(Modifier.width((PageLayoutSpec.QUOTE_BAR_RESERVE_PT - 3f).dp))
        }

        if (slice.isFirstSlice) {
            when (block.listType) {
                ListType.BULLET -> {
                    Box(modifier = Modifier.width(PageLayoutSpec.LIST_MARKER_RESERVE_PT.dp), contentAlignment = Alignment.TopStart) {
                        Text(
                            text = block.bulletGlyph.glyph,
                            style = textStyle.copy(fontWeight = FontWeight.Bold, color = primary),
                        )
                    }
                }
                ListType.NUMBERED -> {
                    Box(modifier = Modifier.width(PageLayoutSpec.LIST_MARKER_RESERVE_PT.dp), contentAlignment = Alignment.TopStart) {
                        Text(
                            text = formatListMarker(numberIndex, block.numberingStyle),
                            style = textStyle.copy(color = primary, fontWeight = FontWeight.Medium),
                            maxLines = 1,
                        )
                    }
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
            if (block.dropCap && block.text.isNotEmpty() && block.listType == ListType.NONE) {
                Text(
                    text = block.text.first().uppercase(),
                    fontFamily = baseFont,
                    fontSize = (baseSize * 2.2f).sp,
                    fontWeight = FontWeight.Bold,
                    color = primary,
                    lineHeight = (baseSize * 2.0f).sp,
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
        } else if (block.listType != ListType.NONE) {
            Spacer(Modifier.width(PageLayoutSpec.LIST_MARKER_RESERVE_PT.dp))
        }

        BasicTextField(
            value = tfv,
            onValueChange = { updated ->
                val textChanged = updated.text != tfv.text
                if (textChanged) {
                    lastLocalSliceText = updated.text
                    tfv = updated
                    onSliceTextChange(updated.text, updated.selection)
                } else {
                    tfv = tfv.copy(selection = updated.selection, composition = updated.composition)
                    onFocused(TextRange(safeStart + updated.selection.start, safeStart + updated.selection.end))
                }
            },
            textStyle = textStyle,
            readOnly = block.locked,
            cursorBrush = SolidColor(if (block.locked) Color.Transparent else primary.copy(alpha = caretAlpha)),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onFocusChanged { fs ->
                    if (fs.isFocused) {
                        onFocused(TextRange(safeStart + tfv.selection.start, safeStart + tfv.selection.end))
                    }
                }
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown &&
                        ev.key == Key.Backspace &&
                        tfv.selection.start == 0 &&
                        tfv.selection.end == 0 &&
                        slice.isFirstSlice &&
                        (!isFirstBlock || block.listType != ListType.NONE)
                    ) {
                        onMergeWithPrevious()
                        true
                    } else false
                },
            decorationBox = { inner ->
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (slice.isFirstSlice && block.text.isEmpty() && isFirstBlock && block.kind == ParagraphKind.NORMAL) {
                        Text(
                            text = "Type here…",
                            style = textStyle.copy(color = mutedInkColor.copy(alpha = 0.48f)),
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
    onDuplicateRow: () -> Unit,
    onAddCol: () -> Unit,
    onRemoveRow: () -> Unit,
    onRemoveCol: () -> Unit,
    onSortCol: (col: Int, asc: Boolean) -> Unit,
    onAddAutoSum: () -> Unit,
    onCycleStyle: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    onCycleBorderStyle: () -> Unit = {},
    onSetCellAlign: (row: Int, col: Int, align: DocAlign) -> Unit = { _, _, _ -> },
    onCycleCellTint: (row: Int, col: Int) -> Unit = { _, _ -> },
) {
    val primary = MaterialTheme.colorScheme.primary
    val borderColor = MaterialTheme.colorScheme.outline
    val colCount = block.rows.maxOfOrNull { it.size } ?: 1
    val cellWidth = (118f * zoomScale).coerceIn(92f, 175f).dp
    var focusedCell by remember(block.id) { mutableStateOf<Pair<Int, Int>?>(null) }
    var sortAsc by remember(block.id) { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .noRippleClickable(onClick = onSelect),
    ) {
        if (isActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
                    .horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onAddRow) { Icon(Icons.Outlined.Add, "Add row", modifier = Modifier.size(18.dp)) }
                IconButton(onClick = onRemoveRow) { Icon(Icons.Outlined.Remove, "Remove row", modifier = Modifier.size(18.dp)) }
                Text("R", style = MaterialTheme.typography.labelSmall, color = inkColor.copy(alpha = 0.7f))
                IconButton(onClick = onAddCol) { Icon(Icons.Outlined.Add, "Add col", modifier = Modifier.size(18.dp)) }
                IconButton(onClick = onRemoveCol) { Icon(Icons.Outlined.Remove, "Remove col", modifier = Modifier.size(18.dp)) }
                Text("C", style = MaterialTheme.typography.labelSmall, color = inkColor.copy(alpha = 0.7f))
                IconButton(onClick = onDuplicateRow) { Icon(Icons.Outlined.ContentCopy, "Duplicate row", modifier = Modifier.size(17.dp)) }
                IconButton(onClick = onAddAutoSum) { Icon(Icons.Outlined.Functions, "Auto sum", modifier = Modifier.size(18.dp)) }
                IconButton(onClick = { onSortCol(focusedCell?.second ?: 0, sortAsc); sortAsc = !sortAsc }) {
                    Icon(Icons.Outlined.SortByAlpha, "Sort column", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onCycleStyle) { Icon(Icons.Outlined.Palette, "Style", modifier = Modifier.size(18.dp)) }
                IconButton(onClick = onCycleBorderStyle) { Icon(Icons.Outlined.BorderOuter, "Border style", modifier = Modifier.size(18.dp)) }
                focusedCell?.let { (fr, fc) ->
                    IconButton(onClick = { onSetCellAlign(fr, fc, DocAlign.LEFT) }) { Icon(Icons.AutoMirrored.Outlined.FormatAlignLeft, "Cell left", modifier = Modifier.size(16.dp)) }
                    IconButton(onClick = { onSetCellAlign(fr, fc, DocAlign.CENTER) }) { Icon(Icons.Outlined.FormatAlignCenter, "Cell center", modifier = Modifier.size(16.dp)) }
                    IconButton(onClick = { onSetCellAlign(fr, fc, DocAlign.RIGHT) }) { Icon(Icons.AutoMirrored.Outlined.FormatAlignRight, "Cell right", modifier = Modifier.size(16.dp)) }
                    FilterChip(
                        selected = false,
                        onClick = { onCycleCellTint(fr, fc) },
                        label = { Text("Fill", fontSize = 10.sp) },
                    )
                }
                IconButton(onClick = onMoveUp) { Icon(Icons.Outlined.ArrowUpward, "Move up", modifier = Modifier.size(16.dp)) }
                IconButton(onClick = onMoveDown) { Icon(Icons.Outlined.ArrowDownward, "Move down", modifier = Modifier.size(16.dp)) }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, "Delete table", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
            }
        }

        val tblTheme = remember(block.stylePreset) { com.example.data.util.TableStylePalette.of(block.stylePreset) }
        val effBorder = remember(block.stylePreset, block.borderStyle) { com.example.data.util.TableStylePalette.effectiveBorderStyle(block) }
        val outerBorderColor = when {
            isActive -> primary
            effBorder == TableBorderStyle.NONE -> Color.Transparent
            effBorder == TableBorderStyle.OUTER_BOX -> Color(0xFF374151)
            effBorder == TableBorderStyle.HORIZONTAL || effBorder == TableBorderStyle.MINIMAL || effBorder == TableBorderStyle.BOOKTABS -> Color.Transparent
            else -> Color(tblTheme.borderArgb)
        }
        val outerBorderWidth = if (isActive) 1.1.dp else if (effBorder == TableBorderStyle.OUTER_BOX) block.borderWidthPt.coerceIn(0.6f, 3.0f).dp else 0.75.dp
        val ruleColor = if (effBorder == TableBorderStyle.OUTER_BOX) Color(0xFF374151) else Color(tblTheme.borderArgb)
        val collapsedBorderWidth = block.borderWidthPt.coerceIn(0.4f, 2.5f).dp
        val heavyRuleWidth = (block.borderWidthPt * 1.85f).coerceIn(1.2f, 3.4f).dp
        val tableShape = remember { RoundedCornerShape(4.dp) }
        val isLastRowIdx = block.rows.lastIndex

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .border(outerBorderWidth, outerBorderColor, tableShape)
                .clip(tableShape),
        ) {
            block.rows.forEachIndexed { rIdx, row ->
                val isHdr = block.hasHeaderRow && rIdx == 0
                val isTotal = block.hasTotalRow && rIdx == isLastRowIdx && rIdx > 0
                val isDarkHdr = isHdr && tblTheme.isDarkHeader
                val rowBaseTextColor = if (isDarkHdr) Color.White else inkColor

                Row {
                    for (cIdx in 0 until colCount) {
                        val cell = row.getOrNull(cIdx) ?: continue
                        val cellBgArgb = com.example.data.util.TableStylePalette.cellBackgroundArgb(block, rIdx, cIdx)
                        val cellBg = if (cellBgArgb != null) Color(cellBgArgb) else Color.Transparent
                        val isCellFocused = focusedCell == (rIdx to cIdx)
                        val startsFormula = cell.text.trim().startsWith("=")
                        val displayText = if (!isCellFocused && startsFormula) {
                            TableFormulaEngine.evaluateCell(block, rIdx, cIdx)
                        } else cell.text
                        val effectiveCellInk = cell.textColorArgb?.let { Color(it) } ?: rowBaseTextColor
                        val cellAlign = when (cell.align) {
                            DocAlign.CENTER -> TextAlign.Center
                            DocAlign.RIGHT -> TextAlign.End
                            else -> TextAlign.Start
                        }
                        val useBold = cell.bold || isHdr || isTotal || (block.highlightFirstCol && cIdx == 0) || startsFormula
                        val cellW = if (cell.colSpan > 1) cellWidth * cell.colSpan else cellWidth

                        Box(
                            modifier = Modifier
                                .width(cellW)
                                .let { if (block.rowHeightDp > 0f) it.height(block.rowHeightDp.dp) else it }
                                .background(cellBg)
                                .drawBehind {
                                    // Single collapsed shared gridlines — never double-thick gutters that clip text
                                    val sw = collapsedBorderWidth.toPx()
                                    val hw = heavyRuleWidth.toPx()
                                    when (effBorder) {
                                        TableBorderStyle.FULL_GRID -> {
                                            if (cIdx > 0) drawLine(ruleColor, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = sw)
                                            if (rIdx > 0) drawLine(ruleColor, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = sw)
                                        }
                                        TableBorderStyle.HORIZONTAL -> {
                                            if (rIdx > 0) drawLine(ruleColor, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = sw)
                                            if (rIdx == isLastRowIdx) drawLine(ruleColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = sw)
                                        }
                                        TableBorderStyle.MINIMAL -> {
                                            if (isHdr) drawLine(ruleColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = sw)
                                            else if (rIdx > 0) drawLine(ruleColor.copy(alpha = 0.25f), Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 0.5.dp.toPx())
                                        }
                                        TableBorderStyle.BOOKTABS -> {
                                            if (rIdx == 0) drawLine(ruleColor, Offset(0f, hw / 2f), Offset(size.width, hw / 2f), strokeWidth = hw)
                                            if (isHdr) drawLine(ruleColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = sw)
                                            if (rIdx == isLastRowIdx) drawLine(ruleColor, Offset(0f, size.height - hw / 2f), Offset(size.width, size.height - hw / 2f), strokeWidth = hw)
                                        }
                                        TableBorderStyle.OUTER_BOX, TableBorderStyle.NONE -> Unit
                                    }
                                    if (isTotal && effBorder != TableBorderStyle.NONE) {
                                        drawLine(ruleColor, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = hw)
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                        ) {
                            BasicTextField(
                                value = displayText,
                                onValueChange = { onCellChange(rIdx, cIdx, it) },
                                textStyle = TextStyle(
                                    fontSize = (12.5f * zoomScale).sp,
                                    color = if (!isCellFocused && startsFormula) (if (isDarkHdr) Color.White else primary) else effectiveCellInk,
                                    fontWeight = if (useBold) FontWeight.SemiBold else FontWeight.Normal,
                                    textAlign = cellAlign,
                                ),
                                cursorBrush = SolidColor(effectiveCellInk),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { fs ->
                                        if (fs.isFocused) {
                                            focusedCell = rIdx to cIdx
                                            onSelect()
                                        } else if (focusedCell == (rIdx to cIdx)) {
                                            focusedCell = null
                                        }
                                    },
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
    figureNumber: Int = 1,
    maxHeightDp: Dp = 380.dp,
    onTransform: (offsetXDp: Float, offsetYDp: Float, widthFraction: Float) -> Unit = { _, _, _ -> },
) {
    val context = LocalContext.current
    var rawBitmap by remember(block.fileName) { mutableStateOf<Bitmap?>(null) }
    var displayBitmap by remember(block.fileName, block.filterMode, block.rotationDeg) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(block.fileName) {
        rawBitmap = ImageHelper.loadBitmap(context, block.fileName, 1080)
    }
    LaunchedEffect(rawBitmap, block.filterMode, block.rotationDeg) {
        val r = rawBitmap ?: return@LaunchedEffect
        displayBitmap = withContext(Dispatchers.Default) {
            ScanFilterHelper.applyFilterAndRotation(r, block.filterMode, block.rotationDeg)
        }
    }

    val align = when (block.align) {
        DocAlign.LEFT -> Alignment.Start
        DocAlign.RIGHT -> Alignment.End
        else -> Alignment.CenterHorizontally
    }
    val primary = MaterialTheme.colorScheme.primary
    val imgCorner = overlayMaskToShape(block.maskShape, if (block.frameStyle == ImageFrameStyle.ROUNDED) 14f else 4f)
        ?: RoundedCornerShape(if (block.frameStyle == ImageFrameStyle.ROUNDED) 14.dp else 4.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = align,
    ) {
        val bmp = displayBitmap ?: rawBitmap
        val displayCaption = buildString {
            if (block.autoFigureNumber) append("Figure $figureNumber")
            if (block.autoFigureNumber && block.caption.isNotBlank()) append(": ")
            append(block.caption)
        }
        if (bmp != null) {
            val aspect = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1)).coerceIn(0.2f, 5f)
            val contentAlign = when (block.align) {
                DocAlign.LEFT -> Alignment.CenterStart
                DocAlign.RIGHT -> Alignment.CenterEnd
                else -> Alignment.Center
            }
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = contentAlign,
            ) {
                val safeWFrac = block.widthFraction.coerceIn(0.18f, 1.0f)
                val targetW = maxWidth * safeWFrac
                val finalH = (targetW / aspect).coerceAtMost(maxHeightDp)
                val finalW = (finalH * aspect).coerceAtLeast(24.dp)

                val frameMod = Modifier
                    .noRippleClickable(onClick = onSelect)
                    .let { mod ->
                        when (block.frameStyle) {
                            ImageFrameStyle.POLAROID -> mod
                                .background(Color.White, RoundedCornerShape(4.dp))
                                .border(0.8.dp, Color(0xFFE2E8F0), RoundedCornerShape(4.dp))
                                .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 18.dp)
                            ImageFrameStyle.DOUBLE_FRAME -> mod
                                .border(1.5.dp, primary, RoundedCornerShape(2.dp))
                                .padding(3.dp)
                                .border(0.8.dp, primary, RoundedCornerShape(2.dp))
                            ImageFrameStyle.NEWSPAPER -> mod
                                .border(2.dp, Color(0xFF1F2937))
                                .padding(3.dp)
                            ImageFrameStyle.SHADOW -> mod
                                .background(Color.Black.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                                .padding(end = 3.dp, bottom = 4.dp)
                            else -> mod
                        }
                    }

                InlineMovableResizableWrapper(
                    isActive = isActive,
                    offsetXDp = block.offsetXDp,
                    offsetYDp = block.offsetYDp,
                    scaleValue = safeWFrac,
                    scaleMin = 0.18f,
                    scaleMax = 1.0f,
                    onMoveChange = { ox, oy -> onTransform(ox, oy, safeWFrac) },
                    onScaleChange = { wf -> onTransform(block.offsetXDp, block.offsetYDp, wf) },
                    onResetTransform = { onTransform(0f, 0f, block.widthFraction) },
                ) {
                    Box(modifier = frameMod) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = block.caption.ifBlank { "Embedded image" },
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(finalW, finalH)
                                .clip(imgCorner)
                                .let {
                                    when {
                                        isActive -> it.border(2.dp, primary, imgCorner)
                                        block.hasBorder && block.frameStyle == ImageFrameStyle.NONE -> it.border(1.dp, mutedInkColor.copy(alpha = 0.55f), imgCorner)
                                        else -> it
                                    }
                                },
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(100.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .let { if (isActive) it.border(2.dp, primary, RoundedCornerShape(8.dp)) else it }
                    .noRippleClickable(onClick = onSelect),
                contentAlignment = Alignment.Center,
            ) {
                Text("Image", style = MaterialTheme.typography.bodySmall, color = mutedInkColor)
            }
        }

        if (displayCaption.isNotBlank()) {
            Text(
                text = displayCaption,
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
        modifier = Modifier.fillMaxWidth().noRippleClickable(onClick = onSelect).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (block.style == DividerStyle.DASHED) {
            Canvas(modifier = Modifier.weight(1f).height(2.dp)) {
                drawLine(mutedInkColor.copy(alpha = 0.6f), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f))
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
                Icon(Icons.Outlined.DeleteOutline, "Delete divider", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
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
        modifier = Modifier.fillMaxWidth().noRippleClickable(onClick = onSelect).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(modifier = Modifier.weight(1f).height(1.dp)) {
            drawLine(mutedInkColor.copy(alpha = 0.5f), Offset(0f, 0f), Offset(size.width, 0f), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f))
        }
        Text("PAGE BREAK", style = MaterialTheme.typography.labelSmall, color = mutedInkColor, modifier = Modifier.padding(horizontal = 8.dp))
        Canvas(modifier = Modifier.weight(1f).height(1.dp)) {
            drawLine(mutedInkColor.copy(alpha = 0.5f), Offset(0f, 0f), Offset(size.width, 0f), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f))
        }
        if (isActive) {
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.DeleteOutline, "Delete page break", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun rememberSmoothCaretAlpha(enabled: Boolean): Float = 1f

@Composable
internal fun Modifier.noRippleClickable(onClick: () -> Unit): Modifier =
    this.clickable(
        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
        indication = null,
        onClick = onClick,
    )
