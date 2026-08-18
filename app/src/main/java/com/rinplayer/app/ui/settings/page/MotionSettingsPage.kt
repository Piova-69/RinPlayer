package com.rinplayer.app.ui.settings.page

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.ui.settings.components.SettingSwitch
import kotlinx.coroutines.launch

@Composable
fun MotionSettingsPage(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val settings = AppContainer.settingsRepository
    val animationsEnabled by settings.animationsEnabledFlow.collectAsState(initial = true)

    SettingsPageScaffold(title = stringResource(R.string.settings_motion), onBack = onBack) { modifier ->
        Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            SettingSwitch(
                title = stringResource(R.string.setting_animations),
                checked = animationsEnabled,
                onCheckedChange = { scope.launch { settings.setAnimationsEnabled(it) } }
            )
        }
    }
}