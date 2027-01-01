package com.rinplayer.app.ui.settings.page

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.ui.components.subtitleColor
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsDialog
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsSectionCard
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsSlider
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsSwitch
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsTextButton
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsTextField
import kotlinx.coroutines.launch

/** 字幕设置内容 */
fun LazyListScope.subtitleSettingsContent() {
    item(key = "subtitle_display") {
        SubtitleDisplaySection()
    }
    item(key = "subtitle_sync") {
        SubtitleSyncSection()
    }
    item(key = "subtitle_rules") {
        SubtitleRulesSection()
    }
}

@Composable
private fun SubtitleDisplaySection() {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settings = AppContainer.settingsRepository
    val enabled by settings.subtitleEnabledFlow.collectAsState(initial = true)
    val floatingSubtitle by settings.floatingSubtitleEnabledFlow.collectAsState(initial = false)
    val fontScale by settings.subtitleFontScaleFlow.collectAsState(initial = 1f)
    val textColor by settings.subtitleTextColorFlow.collectAsState(initial = "#FFFFFF")
    var showColorDialog by remember { mutableStateOf(false) }
    val bgAlpha by settings.subtitleBgAlphaFlow.collectAsState(initial = 0f)
    val position by settings.subtitlePositionFlow.collectAsState(initial = "bottom")

    var showPositionDialog by remember { mutableStateOf(false) }
    val canDrawOverlays = Settings.canDrawOverlays(context)

    MiuixSettingsSectionCard {
        SettingsListItem(
            title = stringResource(R.string.setting_subtitle_enabled),
            subtitle = stringResource(R.string.setting_subtitle_enabled_desc),
            trailingContent = {
                MiuixSettingsSwitch(
                    checked = enabled,
                    onCheckedChange = { scope.launch { settings.setSubtitleEnabled(it) } }
                )
            }
        )
        SettingsListItem(
            title = stringResource(R.string.setting_floating_subtitle),
            subtitle = when {
                !canDrawOverlays -> stringResource(R.string.setting_floating_subtitle_grant_desc)
                else -> stringResource(R.string.setting_floating_subtitle_desc)
            },
            trailingContent = {
                if (canDrawOverlays) {
                    MiuixSettingsSwitch(
                        checked = floatingSubtitle,
                        onCheckedChange = { scope.launch { settings.setFloatingSubtitleEnabled(it) } }
                    )
                } else {
                    MiuixSettingsTextButton(onClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                        )
                    }) {
                        Text(stringResource(R.string.setting_floating_subtitle_grant))
                    }
                }
            }
        )
        SettingsListItem(
            title = stringResource(R.string.setting_subtitle_font_size),
            supportingContent = {
                MiuixSettingsSlider(
                    value = fontScale,
                    onValueChange = { scope.launch { settings.setSubtitleFontScale(it) } },
                    valueRange = 0.7f..2f,
                    steps = 12
                )
            },
            trailingContent = {
                Text(
                    text = "%.0f%%".format(fontScale * 100),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        )
        SettingsListItem(
            title = stringResource(R.string.setting_subtitle_text_color),
            subtitle = textColor,
            onClick = { showColorDialog = true },
            trailingContent = {
                Box(
                    Modifier.size(24.dp)
                        .background(subtitleColor(textColor), CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                )
            }
        )
        SettingsListItem(
            title = stringResource(R.string.setting_subtitle_bg_alpha),
            supportingContent = {
                MiuixSettingsSlider(
                    value = bgAlpha,
                    onValueChange = { scope.launch { settings.setSubtitleBgAlpha(it) } },
                    valueRange = 0f..0.8f,
                    steps = 7
                )
            },
            trailingContent = {
                Text(
                    text = "%.0f%%".format(bgAlpha * 100),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        )
        SettingsListItem(
            title = stringResource(R.string.setting_subtitle_position),
            subtitle = positionLabel(position),
            onClick = { showPositionDialog = true }
        )
    }

    if (showColorDialog) {
        ColorPickerDialog(
            currentHex = textColor.removePrefix("#"),
            onDismiss = { showColorDialog = false },
            onColorSelected = { hex ->
                scope.launch { settings.setSubtitleTextColor("#$hex") }
            }
        )
    }

    if (showPositionDialog) {
        ChoiceRowDialog(
            title = stringResource(R.string.setting_subtitle_position),
            options = listOf(
                "bottom" to stringResource(R.string.subtitle_position_bottom),
                "top" to stringResource(R.string.subtitle_position_top),
                "center" to stringResource(R.string.subtitle_position_center)
            ),
            selected = position,
            onSelect = { scope.launch { settings.setSubtitlePosition(it) } },
            onDismiss = { showPositionDialog = false }
        )
    }
}

@Composable
private fun SubtitleSyncSection() {
    val scope = rememberCoroutineScope()
    val settings = AppContainer.settingsRepository
    val offsetMs by settings.subtitleDefaultOffsetMsFlow.collectAsState(initial = 0L)
    val txtMode by settings.subtitleTxtModeFlow.collectAsState(initial = "uniform")
    val txtFixedSeconds by settings.subtitleTxtFixedSecondsFlow.collectAsState(initial = 5f)

    var showTxtModeDialog by remember { mutableStateOf(false) }

    MiuixSettingsSectionCard {
        SettingsListItem(
            title = stringResource(R.string.setting_subtitle_default_offset),
            subtitle = stringResource(R.string.setting_subtitle_offset_range),
            supportingContent = {
                MiuixSettingsSlider(
                    value = (offsetMs / 1000f).coerceIn(-10f, 10f),
                    onValueChange = { sec ->
                        scope.launch { settings.setSubtitleDefaultOffsetMs((sec * 1000).toLong()) }
                    },
                    valueRange = -10f..10f,
                    steps = 199
                )
            },
            trailingContent = {
                Text(
                    text = "%.1fs".format(offsetMs / 1000.0),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        )
        SettingsListItem(
            title = stringResource(R.string.setting_subtitle_txt_mode),
            subtitle = if (txtMode == "fixed") {
                stringResource(R.string.setting_subtitle_txt_fixed)
            } else {
                stringResource(R.string.setting_subtitle_txt_uniform)
            },
            onClick = { showTxtModeDialog = true }
        )
        if (txtMode == "fixed") {
            SettingsListItem(
                title = stringResource(R.string.setting_subtitle_txt_fixed_seconds),
                supportingContent = {
                    MiuixSettingsSlider(
                        value = txtFixedSeconds,
                        onValueChange = { scope.launch { settings.setSubtitleTxtFixedSeconds(it) } },
                        valueRange = 1f..30f,
                        steps = 28
                    )
                },
                trailingContent = {
                    Text(
                        text = "${txtFixedSeconds.toInt()}s",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            )
        }
    }

    if (showTxtModeDialog) {
        ChoiceRowDialog(
            title = stringResource(R.string.setting_subtitle_txt_mode),
            options = listOf(
                "uniform" to stringResource(R.string.setting_subtitle_txt_uniform),
                "fixed" to stringResource(R.string.setting_subtitle_txt_fixed)
            ),
            selected = txtMode,
            onSelect = { scope.launch { settings.setSubtitleTxtMode(it) } },
            onDismiss = { showTxtModeDialog = false }
        )
    }
}

@Composable
private fun SubtitleRulesSection() {
    val scope = rememberCoroutineScope()
    val settings = AppContainer.settingsRepository
    val patterns by settings.subtitleScanPatternsFlow.collectAsState(initial = emptySet())
    val patternList = remember(patterns) { patterns.sorted() }

    var editingIndex by remember { mutableStateOf(-1) }
    var showPatternDialog by remember { mutableStateOf(false) }
    var patternInput by remember { mutableStateOf("") }

    MiuixSettingsSectionCard {
        SettingsSectionTitle(stringResource(R.string.setting_subtitle_scan_patterns))
        Text(
            text = stringResource(R.string.setting_subtitle_scan_patterns_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        patternList.forEachIndexed { index, pattern ->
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
                    scope.launch { settings.setSubtitleScanPatterns(updated.toSet()) }
                }) {
                    Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.action_delete))
                }
            }
        }
        MiuixSettingsTextButton(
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

    if (showPatternDialog) {
        MiuixSettingsDialog(
            onDismissRequest = { showPatternDialog = false },
            confirmButton = {
                MiuixSettingsTextButton(
                    onClick = {
                        val idx = editingIndex
                        val trimmed = patternInput.trim()
                        if (trimmed.isNotEmpty() && trimmed.contains("{name}")) {
                            val updated = if (idx >= 0 && idx < patternList.size) {
                                patternList.toMutableList().apply { this[idx] = trimmed }
                            } else if (trimmed !in patternList) {
                                patternList + trimmed
                            } else {
                                patternList
                            }
                            scope.launch { settings.setSubtitleScanPatterns(updated.toSet()) }
                        }
                        showPatternDialog = false
                    }
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            title = { Text(stringResource(R.string.setting_subtitle_scan_patterns)) },
            text = {
                MiuixSettingsTextField(
                    value = patternInput,
                    onValueChange = { patternInput = it },
                    singleLine = true
                )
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
