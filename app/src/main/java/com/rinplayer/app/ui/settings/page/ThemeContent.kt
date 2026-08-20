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
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsChoiceRow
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
    item(key = "theme_palette_style") {
        ThemePaletteStyleSection()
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
        ColorPickerDialog(
            currentHex = seedColor,
            onDismiss = { showSeedDialog = false },
            onColorSelected = { hex ->
                scope.launch { settings.setSeedColor(hex) }
            }
        )
    }
}

/** 色彩风格选择（照搬示例 ThemePaletteStyleSelector：Material Kolor 多种取色方式） */
@Composable
private fun ThemePaletteStyleSection() {
    val scope = rememberCoroutineScope()
    val settings = AppContainer.settingsRepository
    val paletteStyle by settings.paletteStyleFlow.collectAsState(initial = "TonalSpot")

    val options = listOf(
        Triple("TonalSpot", R.string.setting_palette_style_tonal_spot, R.string.setting_palette_style_tonal_spot_desc),
        Triple("Neutral", R.string.setting_palette_style_neutral, R.string.setting_palette_style_neutral_desc),
        Triple("Vibrant", R.string.setting_palette_style_vibrant, R.string.setting_palette_style_vibrant_desc),
        Triple("Expressive", R.string.setting_palette_style_expressive, R.string.setting_palette_style_expressive_desc),
        Triple("Monochrome", R.string.setting_palette_style_monochrome, R.string.setting_palette_style_monochrome_desc),
        Triple("Fidelity", R.string.setting_palette_style_fidelity, R.string.setting_palette_style_fidelity_desc)
    )

    MiuixSettingsSectionCard {
        SettingsSectionTitle(stringResource(R.string.setting_palette_style))
        SettingsListItem(
            title = stringResource(R.string.setting_palette_style_desc),
            subtitle = null
        )
        options.forEach { (value, titleRes, descRes) ->
            MiuixSettingsChoiceRow(
                title = stringResource(titleRes),
                subtitle = stringResource(descRes),
                selected = paletteStyle == value,
                onClick = { scope.launch { settings.setPaletteStyle(value) } }
            )
        }
    }
}