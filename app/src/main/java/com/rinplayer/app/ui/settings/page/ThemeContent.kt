package com.rinplayer.app.ui.settings.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsDialog
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsSectionCard
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsSwitch
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsTextButton
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsTextField
import kotlinx.coroutines.launch

/** 主题设置内容 */
fun LazyListScope.themeSettingsContent() {
    item(key = "theme_dark_mode") {
        ThemeDarkModeSection()
    }
    item(key = "theme_color") {
        ThemeColorSection()
    }
}

@Composable
private fun ThemeDarkModeSection() {
    val scope = rememberCoroutineScope()
    val settings = AppContainer.settingsRepository
    val followSystemDark by settings.followSystemDarkFlow.collectAsState(initial = true)
    val forceDark by settings.forceDarkFlow.collectAsState(initial = false)

    MiuixSettingsSectionCard {
        SettingsListItem(
            title = stringResource(R.string.setting_follow_system_dark),
            subtitle = stringResource(R.string.setting_follow_system_dark_desc),
            trailingContent = {
                MiuixSettingsSwitch(
                    checked = followSystemDark,
                    onCheckedChange = { scope.launch { settings.setFollowSystemDark(it) } }
                )
            }
        )
        SettingsListItem(
            title = stringResource(R.string.setting_force_dark),
            subtitle = stringResource(R.string.setting_force_dark_desc),
            trailingContent = {
                MiuixSettingsSwitch(
                    checked = forceDark,
                    onCheckedChange = { scope.launch { settings.setForceDark(it) } }
                )
            }
        )
    }
}

@Composable
private fun ThemeColorSection() {
    val scope = rememberCoroutineScope()
    val settings = AppContainer.settingsRepository
    val dynamicColor by settings.dynamicColorFlow.collectAsState(initial = true)
    val seedColor by settings.seedColorFlow.collectAsState(initial = "1B5E20")

    var showSeedDialog by remember { mutableStateOf(false) }
    var seedInput by remember { mutableStateOf(seedColor) }

    MiuixSettingsSectionCard {
        SettingsListItem(
            title = stringResource(R.string.setting_dynamic_color),
            subtitle = stringResource(R.string.setting_dynamic_color_desc),
            trailingContent = {
                MiuixSettingsSwitch(
                    checked = dynamicColor,
                    onCheckedChange = { scope.launch { settings.setDynamicColor(it) } }
                )
            }
        )
        SettingsListItem(
            title = stringResource(R.string.setting_seed_color),
            subtitle = stringResource(R.string.setting_seed_color_desc),
            onClick = {
                seedInput = seedColor
                showSeedDialog = true
            },
            leadingContent = {
                Icon(
                    imageVector = Icons.Outlined.ColorLens,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            },
            trailingContent = {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(("#$seedColor").toColorInt()))
                )
            }
        )
    }

    if (showSeedDialog) {
        MiuixSettingsDialog(
            onDismissRequest = { showSeedDialog = false },
            confirmButton = {
                MiuixSettingsTextButton(
                    onClick = {
                        val cleaned = seedInput.removePrefix("#").trim()
                        if (cleaned.matches(Regex("^[0-9a-fA-F]{6}$"))) {
                            scope.launch { settings.setSeedColor(cleaned) }
                            showSeedDialog = false
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            title = { Text(stringResource(R.string.setting_seed_color)) },
            text = {
                MiuixSettingsTextField(
                    value = seedInput,
                    onValueChange = { seedInput = it },
                    placeholder = { Text(stringResource(R.string.setting_seed_color_hint)) },
                    singleLine = true
                )
            }
        )
    }
}