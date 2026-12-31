package com.example.ui.home

import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.data.local.AppPreferences
import com.example.data.local.FolderEntity
import com.example.data.model.AppThemeMode
import com.example.data.model.EditorViewMode
import com.example.data.model.PageSizePreset
import com.example.data.model.TemplateKind
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalUiStrings
import com.example.ui.theme.AvailableDocFonts
import com.example.ui.theme.resolveFontFamily

@Composable
fun TemplatesDialog(
    defaultPageSize: PageSizePreset = PageSizePreset.A4,
    onSelect: (TemplateKind, com.example.data.model.PageSetup) -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalUiStrings.current
    var selectedTemplate by remember { mutableStateOf(TemplateKind.BLANK) }
    var pageSize by remember { mutableStateOf(defaultPageSize) }
    var orientation by remember { mutableStateOf(com.example.data.model.PageOrientation.PORTRAIT) }
    var margins by remember { mutableStateOf(com.example.data.model.PageMarginsPreset.NORMAL) }
    var columns by remember { mutableStateOf(1) }
    var stationery by remember { mutableStateOf(com.example.data.model.StationeryStyle.BLANK) }
    val previewSetup = remember(pageSize, orientation, margins, columns, stationery) {
        com.example.data.model.PageSetup(
            pageSize = pageSize,
            orientation = orientation,
            margins = margins,
            columns = columns,
            stationery = stationery,
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(s.newDoc, modifier = Modifier.weight(1f))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        "${pageSize.label} • ${previewSetup.effWidthPt()}×${previewSetup.effHeightPt()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Live Mini Page Ratio Preview
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val ratio = previewSetup.effWidthPt().toFloat() / previewSetup.effHeightPt().coerceAtLeast(1)
                    val boxH = if (ratio > 1f) 46.dp else 64.dp
                    val boxW = (boxH.value * ratio).dp.coerceIn(36.dp, 82.dp)
                    Box(
                        modifier = Modifier
                            .size(boxW, boxH)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxWidth().height(boxH - 4.dp)) {
                            drawRect(androidx.compose.ui.graphics.Color(0xFF2B579A).copy(alpha = 0.25f), style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
                            val pad = (previewSetup.effLeftPt() / previewSetup.effWidthPt()) * size.width
                            val mRectW = (size.width - pad * 2).coerceAtLeast(6f)
                            val mRectH = (size.height - pad * 2).coerceAtLeast(6f)
                            drawRect(
                                androidx.compose.ui.graphics.Color(0xFF2B579A).copy(alpha = 0.14f),
                                topLeft = androidx.compose.ui.geometry.Offset(pad, pad),
                                size = androidx.compose.ui.geometry.Size(mRectW, mRectH),
                            )
                            if (columns > 1) {
                                val step = mRectW / columns
                                for (c in 1 until columns) {
                                    drawLine(
                                        androidx.compose.ui.graphics.Color(0xFF2B579A).copy(alpha = 0.45f),
                                        androidx.compose.ui.geometry.Offset(pad + c * step, pad),
                                        androidx.compose.ui.geometry.Offset(pad + c * step, pad + mRectH),
                                        1.2f,
                                    )
                                }
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                        Text(selectedTemplate.title, style = MaterialTheme.typography.titleSmall)
                        Text("${orientation.label} • ${margins.label} • ${columns} Col", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(stationery.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }

                // Page Size Row
                Text(s.pageSize, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PageSizePreset.entries.forEach { sz ->
                        FilterChip(selected = pageSize == sz, onClick = { pageSize = sz }, label = { Text(sz.label) })
                    }
                }

                // Orientation & Columns
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    com.example.data.model.PageOrientation.entries.forEach { o ->
                        FilterChip(selected = orientation == o, onClick = { orientation = o }, label = { Text(o.label) })
                    }
                    listOf(1, 2, 3).forEach { c ->
                        FilterChip(selected = columns == c, onClick = { columns = c }, label = { Text("${c}C") })
                    }
                }

                // Margins & Stationery
                Text(s.margins, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    com.example.data.model.PageMarginsPreset.entries.forEach { m ->
                        FilterChip(selected = margins == m, onClick = { margins = m }, label = { Text(m.label) })
                    }
                }

                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    com.example.data.model.StationeryStyle.entries.forEach { st ->
                        FilterChip(selected = stationery == st, onClick = { stationery = st }, label = { Text(st.label) })
                    }
                }

                HorizontalDivider()

                // Template Cards
                TemplateKind.entries.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { kind ->
                            val isSel = selectedTemplate == kind
                            val icon = when (kind) {
                                TemplateKind.BLANK -> Icons.Outlined.Description
                                TemplateKind.LETTER -> Icons.Outlined.Email
                                TemplateKind.RESUME -> Icons.Outlined.WorkOutline
                                TemplateKind.MEETING_NOTES -> Icons.Outlined.Groups
                                TemplateKind.REPORT -> Icons.Outlined.Article
                                TemplateKind.INVOICE -> Icons.Outlined.ReceiptLong
                                TemplateKind.ESSAY -> Icons.Outlined.School
                                TemplateKind.CHECKLIST -> Icons.Outlined.CheckBox
                                TemplateKind.CONTRACT -> Icons.Outlined.Gavel
                                TemplateKind.LESSON_PLAN -> Icons.Outlined.MenuBook
                                TemplateKind.RESEARCH_PAPER -> Icons.Outlined.Science
                                TemplateKind.CERTIFICATE -> Icons.Outlined.WorkspacePremium
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedTemplate = kind },
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        icon,
                                        kind.title,
                                        tint = if (isSel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(kind.title, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSelect(selectedTemplate, previewSetup); onDismiss() }) {
                Text(s.add)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.close) } },
    )
}

@Composable
fun RenameDialog(
    initialName: String,
    title: String = "Rename",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalUiStrings.current
    var value by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = value, onValueChange = { value = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { Button(enabled = value.isNotBlank(), onClick = { onConfirm(value.trim()); onDismiss() }) { Text(s.save) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
    )
}

@Composable
fun MoveToFolderDialog(
    folders: List<FolderEntity>,
    currentFolderId: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalUiStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.move) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .background(if (currentFolderId == null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .clickable { onSelect(null); onDismiss() }.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Description, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("None", style = MaterialTheme.typography.bodyMedium)
                }
                folders.forEach { folder ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .background(if (currentFolderId == folder.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .clickable { onSelect(folder.id); onDismiss() }.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Folder, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(folder.name, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } },
    )
}

@Composable
fun SettingsDialog(
    prefs: AppPreferences,
    onThemeChange: (AppThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onFontChange: (String) -> Unit,
    onPageSizeChange: (PageSizePreset) -> Unit,
    onViewModeChange: (EditorViewMode) -> Unit,
    onAutoSaveChange: (Boolean) -> Unit,
    onBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalUiStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.settings) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(s.language, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(selected = prefs.language == lang, onClick = { onLanguageChange(lang) }, label = { Text(lang.label) })
                    }
                }

                Text(s.theme, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(selected = prefs.themeMode == mode, onClick = { onThemeChange(mode) }, label = { Text(mode.label) })
                    }
                }

                Text(s.font, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AvailableDocFonts.forEach { font ->
                        FilterChip(selected = prefs.defaultFont == font, onClick = { onFontChange(font) }, label = { Text(font, fontFamily = resolveFontFamily(font)) })
                    }
                }

                Text(s.pageSize, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PageSizePreset.entries.forEach { sz ->
                        FilterChip(selected = prefs.defaultPageSize == sz, onClick = { onPageSizeChange(sz) }, label = { Text(sz.label) })
                    }
                }

                Text(s.layoutMode, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(EditorViewMode.PRINT, EditorViewMode.MOBILE).forEach { m ->
                        FilterChip(selected = prefs.defaultViewMode == m, onClick = { onViewModeChange(m) }, label = { Text(m.label) })
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(s.autoSave, style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = prefs.autoSaveEnabled, onCheckedChange = onAutoSaveChange)
                }

                HorizontalDivider()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onDismiss(); onBackup() }, modifier = Modifier.weight(1f)) { Text(s.backup) }
                    OutlinedButton(onClick = { onDismiss(); onRestoreBackup() }, modifier = Modifier.weight(1f)) { Text(s.restoreBackup) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(s.done) } },
    )
}
