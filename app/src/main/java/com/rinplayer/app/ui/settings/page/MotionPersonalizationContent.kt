package com.rinplayer.app.ui.settings.page

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsSectionCard
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsSwitch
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

/** 个性化设置内容 */
fun LazyListScope.personalizationSettingsContent() {
    item(key = "personalization") {
        PersonalizationSettingsSection()
    }
}

@Composable
private fun PersonalizationSettingsSection() {
    val scope = rememberCoroutineScope()
    val settings = AppContainer.settingsRepository
    val showCoverArt by settings.showCoverArtFlow.collectAsState(initial = true)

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
    }
}