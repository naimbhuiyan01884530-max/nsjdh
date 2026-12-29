package com.example.ui.editor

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PageBorderStyle
import com.example.data.model.PageDesignOverride
import com.example.data.model.PageSetup
import com.example.data.model.StationeryStyle

private val PerPagePaperColors = listOf(
    null to "Default",
    0xFFFFFFFF.toInt() to "White",
    0xFFFAF5E8.toInt() to "Cream",
    0xFFF4EFE4.toInt() to "Sepia",
    0xFFEBF3FA.toInt() to "Sky",
    0xFFEEF6EE.toInt() to "Mint",
    0xFFFBEFF2.toInt() to "Rose",
    0xFF1E222A.toInt() to "Dark",
)

private val PerPageBorderColors = listOf(
    0xFF2B579A.toInt(),
    0xFF1F242D.toInt(),
    0xFF2E6B47.toInt(),
    0xFF8C3B4E.toInt(),
    0xFFB36B2A.toInt(),
    0xFF5E4E8C.toInt(),
)

/**
 * Lets the user customize the design of a specific page (paper color, stationery,
 * border style/color, gridlines, watermark) while all other pages stay synced to Page 1.
 * Includes one-tap "Apply to All Pages" and "Reset to Page 1".
 */
@Composable
fun PageDesignDialog(
    pageIndex: Int,
    baseSetup: PageSetup,
    onDismiss: () -> Unit,
    onApplyThisPage: (PageDesignOverride) -> Unit,
    onApplyAllPages: (PageSetup) -> Unit,
    onResetToDefault: () -> Unit,
) {
    val current = remember(pageIndex, baseSetup) { baseSetup.effectiveForPage(pageIndex) }
    val hasOverride = baseSetup.pageDesignOverrides.containsKey(pageIndex)

    var paperColor by remember(pageIndex) { mutableStateOf(current.pageColorArgb) }
    var stationery by remember(pageIndex) { mutableStateOf(current.stationery) }
    var borderStyle by remember(pageIndex) { mutableStateOf(current.pageBorderStyle) }
    var borderColor by remember(pageIndex) { mutableStateOf(current.pageBorderColorArgb) }
    var showGrid by remember(pageIndex) { mutableStateOf(current.showGridlines) }
    var watermark by remember(pageIndex) { mutableStateOf(current.watermarkText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Palette, null, tint = MaterialTheme.colorScheme.primary)
                Text("Page ${pageIndex + 1} Design")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("STATIONERY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StationeryStyle.entries.forEach { st ->
                        FilterChip(
                            selected = stationery == st,
                            onClick = { stationery = st },
                            label = { Text(st.label, fontSize = 11.5.sp) },
                        )
                    }
                }

                Text("PAPER COLOR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PerPagePaperColors.forEach { (argb, lbl) ->
                        val selected = paperColor == argb
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(if (argb != null) Color(argb) else MaterialTheme.colorScheme.surfaceVariant)
                                .border(
                                    if (selected) 2.5.dp else 1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    CircleShape,
                                )
                                .clickable { paperColor = argb },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (argb == null) Text("D", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Text("PAGE BORDER", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PageBorderStyle.entries.forEach { bs ->
                        FilterChip(
                            selected = borderStyle == bs,
                            onClick = { borderStyle = bs },
                            label = { Text(bs.label, fontSize = 11.5.sp) },
                        )
                    }
                }
                if (borderStyle != PageBorderStyle.NONE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        PerPageBorderColors.forEach { argb ->
                            val selected = borderColor == argb
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        if (selected) 2.5.dp else 1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        CircleShape,
                                    )
                                    .clickable { borderColor = argb },
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Gridlines", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = showGrid, onCheckedChange = { showGrid = it })
                }

                OutlinedTextField(
                    value = watermark,
                    onValueChange = { watermark = it },
                    label = { Text("Watermark (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(2.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onApplyAllPages(
                                baseSetup.copy(
                                    pageColorArgb = paperColor,
                                    stationery = stationery,
                                    pageBorderStyle = borderStyle,
                                    pageBorderColorArgb = borderColor,
                                    watermarkText = watermark.trim(),
                                    showGridlines = showGrid,
                                )
                            )
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("All Pages", fontSize = 12.sp) }
                    if (hasOverride && pageIndex > 0) {
                        TextButton(
                            onClick = { onResetToDefault(); onDismiss() },
                        ) { Text("Match P.1", fontSize = 12.sp) }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val override = PageDesignOverride(
                        pageColorArgb = paperColor,
                        stationery = stationery,
                        pageBorderStyle = borderStyle,
                        pageBorderColorArgb = borderColor,
                        watermarkText = watermark.trim(),
                        showGridlines = showGrid,
                    )
                    if (pageIndex == 0 && !hasOverride) {
                        // Editing Page 1 updates default design for Page 1 and all non-overridden pages!
                        onApplyAllPages(
                            baseSetup.copy(
                                pageColorArgb = paperColor,
                                stationery = stationery,
                                pageBorderStyle = borderStyle,
                                pageBorderColorArgb = borderColor,
                                watermarkText = watermark.trim(),
                                showGridlines = showGrid,
                            )
                        )
                    } else {
                        onApplyThisPage(override)
                    }
                    onDismiss()
                },
            ) { Text("Apply Page ${pageIndex + 1}") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
