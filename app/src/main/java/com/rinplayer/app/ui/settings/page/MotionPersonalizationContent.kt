package com.rinplayer.app.ui.settings.page

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsSectionCard
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsSlider
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsSwitch
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsTextButton
import com.rinplayer.app.util.BackgroundImageStorage
import kotlinx.coroutines.launch

/** 动效设置内容 */
fun LazyListScope.motionSettingsContent() {
    item(key = "motion") {
        MotionSettingsSection()
    }
}

@Composable
private fun MotionSettingsSection() {
    val scope = rememberCoroutineScope()
    val settings = AppContainer.settingsRepository
    val animationsEnabled by settings.animationsEnabledFlow.collectAsState(initial = true)

    MiuixSettingsSectionCard {
        SettingsListItem(
            title = stringResource(R.string.setting_animations),
            subtitle = stringResource(R.string.setting_animations_desc),
            trailingContent = {
                MiuixSettingsSwitch(
                    checked = animationsEnabled,
                    onCheckedChange = { scope.launch { settings.setAnimationsEnabled(it) } }
                )
            }
        )
    }
}

/** 个性化设置内容（含自定义背景） */
fun LazyListScope.personalizationSettingsContent() {
    item(key = "personalization") {
        PersonalizationSettingsSection()
    }
}

@Composable
private fun PersonalizationSettingsSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = AppContainer.settingsRepository
    val showCoverArt by settings.showCoverArtFlow.collectAsState(initial = true)
    val backgroundImageUri by settings.backgroundImageUriFlow.collectAsState(initial = null)
    val backgroundBlur by settings.backgroundImageBlurFlow.collectAsState(initial = 0f)
    val backgroundAlpha by settings.backgroundImageAlphaFlow.collectAsState(initial = 0.3f)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                scope.launch {
                    val importedUri = BackgroundImageStorage.importFromUri(context, uri, backgroundImageUri)
                    if (importedUri != null) {
                        settings.setBackgroundImageUri(importedUri.toString())
                    }
                }
            }
        }
    )

    MiuixSettingsSectionCard {
        SettingsListItem(
            title = stringResource(R.string.setting_show_cover),
            subtitle = stringResource(R.string.setting_show_cover_desc),
            trailingContent = {
                MiuixSettingsSwitch(
                    checked = showCoverArt,
                    onCheckedChange = { scope.launch { settings.setShowCoverArt(it) } }
                )
            }
        )
        SettingsListItem(
            title = stringResource(R.string.setting_background_image),
            subtitle = if (backgroundImageUri != null) {
                stringResource(R.string.setting_background_change)
            } else {
                stringResource(R.string.setting_background_select)
            },
            onClick = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            leadingContent = {
                Icon(
                    imageVector = Icons.Outlined.Wallpaper,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                )
            }
        )
        if (backgroundImageUri != null) {
            SettingsListItem(
                title = stringResource(R.string.setting_background_blur),
                supportingContent = {
                    MiuixSettingsSlider(
                        value = backgroundBlur,
                        onValueChange = { scope.launch { settings.setBackgroundImageBlur(it) } },
                        valueRange = 0f..25f
                    )
                },
                trailingContent = {
                    Text(
                        text = "%.0f".format(backgroundBlur),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            )
            SettingsListItem(
                title = stringResource(R.string.setting_background_alpha),
                supportingContent = {
                    MiuixSettingsSlider(
                        value = backgroundAlpha,
                        onValueChange = { scope.launch { settings.setBackgroundImageAlpha(it) } },
                        valueRange = 0.1f..1.0f
                    )
                },
                trailingContent = {
                    Text(
                        text = "%.0f%%".format(backgroundAlpha * 100),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            )
            MiuixSettingsTextButton(
                onClick = {
                    scope.launch {
                        BackgroundImageStorage.deleteManagedBackground(context, backgroundImageUri)
                        settings.setBackgroundImageUri(null)
                    }
                }
            ) {
                Text(stringResource(R.string.setting_background_clear))
            }
        }
    }
}