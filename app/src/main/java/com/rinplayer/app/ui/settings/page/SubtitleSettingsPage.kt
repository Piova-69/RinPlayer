package com.rinplayer.app.ui.settings.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Reorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.ui.settings.components.SettingChoiceDialog
import com.rinplayer.app.ui.settings.components.SettingRow
import com.rinplayer.app.ui.settings.components.SettingSlider
import com.rinplayer.app.ui.settings.components.SettingSwitch
import kotlinx.coroutines.launch

@Composable
fun SubtitleSettingsPage(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val settings = AppContainer.settingsRepository

    val enabled by settings.subtitleEnabledFlow.collectAsState(initial = true)
    val fontScale by settings.subtitleFontScaleFlow.collectAsState(initial = 1f)
    val bgAlpha by settings.subtitleBgAlphaFlow.collectAsState(initial = 0f)
    val position by settings.subtitlePositionFlow.collectAsState(initial = "bottom")
    val patterns by settings.subtitleScanPatternsFlow.collectAsState(initial = emptySet())
    val offsetMs by settings.subtitleDefaultOffsetMsFlow.collectAsState(initial = 0L)
    val txtMode by settings.subtitleTxtModeFlow.collectAsState(initial = "uniform")
    val txtFixedSeconds by settings.subtitleTxtFixedSecondsFlow.collectAsState(initial = 5f)

    var showPositionDialog by remember { mutableStateOf(false) }
    var showTxtModeDialog by remember { mutableStateOf(false) }
    var showOffsetDialog by remember { mutableStateOf(false) }
    // -1 表示新增，>=0 表示编辑对应索引
    var editingIndex by remember { mutableStateOf(-1) }
    var showPatternDialog by remember { mutableStateOf(false) }
    var patternInput by remember { mutableStateOf("") }
    var patternList by remember(patterns) { mutableStateOf(patterns.sorted()) }

    SettingsPageScaffold(title = stringResource(R.string.settings_subtitle), onBack = onBack) { modifier ->
        LazyColumn(modifier = modifier.fillMaxSize()) {
            item {
                SettingSwitch(
                    title = stringResource(R.string.setting_subtitle_enabled),
                    checked = enabled,
                    onCheckedChange = { scope.launch { settings.setSubtitleEnabled(it) } }
                )
            }
            item {
                SettingSlider(
                    title = stringResource(R.string.setting_subtitle_font_size),
                    value = fontScale,
                    onValueChange = { scope.launch { settings.setSubtitleFontScale(it) } },
                    valueRange = 0.7f..2f,
                    steps = 12,
                    valueDisplay = "%.0f%%".format(fontScale * 100)
                )
            }
            item {
                SettingSlider(
                    title = stringResource(R.string.setting_subtitle_bg_alpha),
                    value = bgAlpha,
                    onValueChange = { scope.launch { settings.setSubtitleBgAlpha(it) } },
                    valueRange = 0f..0.8f,
                    steps = 7,
                    valueDisplay = "%.0f%%".format(bgAlpha * 100)
                )
            }
            item {
                SettingRow(
                    title = stringResource(R.string.setting_subtitle_position),
                    subtitle = positionLabel(position),
                    onClick = { showPositionDialog = true }
                )
            }
            item {
                SettingRow(
                    title = stringResource(R.string.setting_subtitle_default_offset),
                    subtitle = stringResource(R.string.setting_subtitle_offset_range),
                    onClick = { showOffsetDialog = true },
                    trailing = {
                        Text(
                            text = if (offsetMs == 0L) "0s" else "%.1fs".format(offsetMs / 1000.0),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                )
            }
            item {
                SettingRow(
                    title = stringResource(R.string.setting_subtitle_txt_mode),
                    subtitle = if (txtMode == "fixed") {
                        stringResource(R.string.setting_subtitle_txt_fixed)
                    } else {
                        stringResource(R.string.setting_subtitle_txt_uniform)
                    },
                    onClick = { showTxtModeDialog = true }
                )
            }
            if (txtMode == "fixed") {
                item {
                    SettingSlider(
                        title = stringResource(R.string.setting_subtitle_txt_fixed_seconds),
                        value = txtFixedSeconds,
                        onValueChange = { scope.launch { settings.setSubtitleTxtFixedSeconds(it) } },
                        valueRange = 1f..30f,
                        steps = 28,
                        valueDisplay = "${txtFixedSeconds.toInt()}s"
                    )
                }
            }
            item {
                Text(
                    text = stringResource(R.string.setting_subtitle_scan_patterns),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(16.dp)
                )
                Text(
                    text = stringResource(R.string.setting_subtitle_scan_patterns_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 0.dp)
                )
            }
            itemsIndexed(patternList) { index, pattern ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = pattern,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        patternInput = pattern
                        editingIndex = index
                        showPatternDialog = true
                    }) {
                        Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.action_edit))
                    }
                    IconButton(onClick = {
                        val updated = patternList - pattern
                        patternList = updated
                        scope.launch { settings.setSubtitleScanPatterns(updated.toSet()) }
                    }) {
                        Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.action_delete))
                    }
                }
            }
            item {
                TextButton(
                    onClick = {
                        patternInput = ""
                        editingIndex = -1
                        showPatternDialog = true
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Text("+ " + stringResource(R.string.action_add))
                }
            }
            item { androidx.compose.foundation.layout.Spacer(Modifier.padding(24.dp)) }
        }
    }

    if (showPositionDialog) {
        SettingChoiceDialog(
            title = stringResource(R.string.setting_subtitle_position),
            options = listOf(
                "bottom" to stringResource(R.string.subtitle_position_bottom),
                "top" to stringResource(R.string.subtitle_position_top),
                "center" to stringResource(R.string.subtitle_position_center)
            ),
            selected = position,
            onSelect = { scope.launch { settings.setSubtitlePosition(it) }; showPositionDialog = false },
            onDismiss = { showPositionDialog = false }
        )
    }

    if (showTxtModeDialog) {
        SettingChoiceDialog(
            title = stringResource(R.string.setting_subtitle_txt_mode),
            options = listOf(
                "uniform" to stringResource(R.string.setting_subtitle_txt_uniform),
                "fixed" to stringResource(R.string.setting_subtitle_txt_fixed)
            ),
            selected = txtMode,
            onSelect = { scope.launch { settings.setSubtitleTxtMode(it) }; showTxtModeDialog = false },
            onDismiss = { showTxtModeDialog = false }
        )
    }

    if (showOffsetDialog) {
        AlertDialog(
            onDismissRequest = { showOffsetDialog = false },
            title = { Text(stringResource(R.string.setting_subtitle_default_offset)) },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.setting_subtitle_offset_range),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    androidx.compose.foundation.layout.Spacer(Modifier.padding(8.dp))
                    SettingSlider(
                        title = stringResource(R.string.setting_subtitle_default_offset),
                        value = (offsetMs / 1000f).coerceIn(-10f, 10f),
                        onValueChange = { sec ->
                            scope.launch { settings.setSubtitleDefaultOffsetMs((sec * 1000).toLong()) }
                        },
                        valueRange = -10f..10f,
                        steps = 199,
                        valueDisplay = "%.1fs".format(offsetMs / 1000.0)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showOffsetDialog = false }) {
                    Text(stringResource(R.string.action_confirm))
                }
            }
        )
    }

    if (showPatternDialog) {
        AlertDialog(
            onDismissRequest = { showPatternDialog = false },
            title = { Text(stringResource(R.string.setting_subtitle_scan_patterns)) },
            text = {
                OutlinedTextField(
                    value = patternInput,
                    onValueChange = { patternInput = it }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val idx = editingIndex
                    val trimmed = patternInput.trim()
                    if (trimmed.isNotEmpty() && trimmed.contains("{name}")) {
                        val updated = if (idx >= 0 && idx < patternList.size) {
                            // 编辑：替换对应位置
                            patternList.toMutableList().apply { this[idx] = trimmed }
                        } else if (trimmed !in patternList) {
                            // 新增
                            patternList + trimmed
                        } else {
                            patternList
                        }
                        patternList = updated
                        scope.launch { settings.setSubtitleScanPatterns(updated.toSet()) }
                    }
                    showPatternDialog = false
                }) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPatternDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun positionLabel(position: String): String = when (position) {
    "top" -> stringResource(R.string.default_position_top)
    "center" -> stringResource(R.string.default_position_center)
    else -> stringResource(R.string.default_position_bottom)
}