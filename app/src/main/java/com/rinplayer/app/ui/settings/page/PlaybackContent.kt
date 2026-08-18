package com.rinplayer.app.ui.settings.page

import androidx.compose.foundation.lazy.LazyListScope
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
import androidx.compose.ui.res.stringResource
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsSectionCard
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsSlider
import com.rinplayer.app.ui.settings.miuix.MiuixSettingsSwitch
import kotlinx.coroutines.launch

/** 播放设置内容 */
fun LazyListScope.playbackSettingsContent() {
    item(key = "playback_general") {
        PlaybackGeneralSection()
    }
    item(key = "playback_sleep") {
        PlaybackSleepSection()
    }
}

@Composable
private fun PlaybackGeneralSection() {
    val scope = rememberCoroutineScope()
    val settings = AppContainer.settingsRepository
    val seekStep by settings.seekStepSecondsFlow.collectAsState(initial = 10)
    val repeatMode by settings.defaultRepeatModeFlow.collectAsState(initial = "repeat_all")
    val speed by settings.defaultPlaybackSpeedFlow.collectAsState(initial = 1f)
    val rememberPosition by settings.rememberPositionFlow.collectAsState(initial = true)

    var showSeekStepDialog by remember { mutableStateOf(false) }
    var showRepeatDialog by remember { mutableStateOf(false) }

    MiuixSettingsSectionCard {
        SettingsListItem(
            title = stringResource(R.string.setting_seek_step),
            subtitle = if (seekStep == 10) stringResource(R.string.setting_seek_step_10s)
            else stringResource(R.string.setting_seek_step_30s),
            onClick = { showSeekStepDialog = true },
            trailingContent = {
                Text(
                    text = "${seekStep}s",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        )
        SettingsListItem(
            title = stringResource(R.string.setting_default_repeat),
            subtitle = repeatLabel(repeatMode),
            onClick = { showRepeatDialog = true }
        )
        SettingsListItem(
            title = stringResource(R.string.setting_default_speed),
            subtitle = stringResource(R.string.setting_default_speed_desc),
            supportingContent = {
                MiuixSettingsSlider(
                    value = speed,
                    onValueChange = { scope.launch { settings.setDefaultPlaybackSpeed(it) } },
                    valueRange = 0.5f..2f,
                    steps = 14
                )
            },
            trailingContent = {
                Text(
                    text = "${speed}x",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        )
        SettingsListItem(
            title = stringResource(R.string.setting_remember_position),
            subtitle = stringResource(R.string.setting_remember_position_desc),
            trailingContent = {
                MiuixSettingsSwitch(
                    checked = rememberPosition,
                    onCheckedChange = { scope.launch { settings.setRememberPosition(it) } }
                )
            }
        )
    }

    if (showSeekStepDialog) {
        ChoiceRowDialog(
            title = stringResource(R.string.setting_seek_step),
            options = listOf(
                "10" to stringResource(R.string.setting_seek_step_10s),
                "30" to stringResource(R.string.setting_seek_step_30s)
            ),
            selected = seekStep.toString(),
            onSelect = { scope.launch { settings.setSeekStepSeconds(it.toInt()) } },
            onDismiss = { showSeekStepDialog = false }
        )
    }

    if (showRepeatDialog) {
        ChoiceRowDialog(
            title = stringResource(R.string.setting_default_repeat),
            options = listOf(
                "repeat_off" to stringResource(R.string.setting_repeat_off),
                "repeat_all" to stringResource(R.string.setting_repeat_all),
                "repeat_one" to stringResource(R.string.setting_repeat_one)
            ),
            selected = repeatMode,
            onSelect = { scope.launch { settings.setDefaultRepeatMode(it) } },
            onDismiss = { showRepeatDialog = false }
        )
    }
}

@Composable
private fun PlaybackSleepSection() {
    val scope = rememberCoroutineScope()
    val settings = AppContainer.settingsRepository
    val sleepTimer by settings.sleepTimerMinutesFlow.collectAsState(initial = 0)
    val skipIntroMs by settings.skipIntroMsFlow.collectAsState(initial = 0L)
    val skipOutroMs by settings.skipOutroMsFlow.collectAsState(initial = 0L)

    var showSleepTimerDialog by remember { mutableStateOf(false) }

    MiuixSettingsSectionCard {
        SettingsListItem(
            title = stringResource(R.string.setting_sleep_timer),
            subtitle = if (sleepTimer <= 0) stringResource(R.string.setting_sleep_timer_off)
            else stringResource(R.string.sleep_timer_minutes, sleepTimer),
            onClick = { showSleepTimerDialog = true },
            trailingContent = {
                Text(
                    text = if (sleepTimer <= 0) stringResource(R.string.setting_sleep_timer_off)
                    else "${sleepTimer}min",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        )
        SettingsListItem(
            title = stringResource(R.string.setting_skip_intro),
            subtitle = stringResource(R.string.setting_skip_intro_desc),
            supportingContent = {
                MiuixSettingsSlider(
                    value = (skipIntroMs / 1000).toFloat(),
                    onValueChange = { scope.launch { settings.setSkipIntroMs((it * 1000).toLong()) } },
                    valueRange = 0f..120f,
                    steps = 47
                )
            },
            trailingContent = {
                Text(
                    text = "${skipIntroMs / 1000}s",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        )
        SettingsListItem(
            title = stringResource(R.string.setting_skip_outro),
            subtitle = stringResource(R.string.setting_skip_outro_desc),
            supportingContent = {
                MiuixSettingsSlider(
                    value = (skipOutroMs / 1000).toFloat(),
                    onValueChange = { scope.launch { settings.setSkipOutroMs((it * 1000).toLong()) } },
                    valueRange = 0f..120f,
                    steps = 47
                )
            },
            trailingContent = {
                Text(
                    text = "${skipOutroMs / 1000}s",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        )
    }

    if (showSleepTimerDialog) {
        ChoiceRowDialog(
            title = stringResource(R.string.setting_sleep_timer),
            options = listOf(
                "0" to stringResource(R.string.setting_sleep_timer_off),
                "15" to stringResource(R.string.sleep_timer_minutes, 15),
                "30" to stringResource(R.string.sleep_timer_minutes, 30),
                "45" to stringResource(R.string.sleep_timer_minutes, 45),
                "60" to stringResource(R.string.sleep_timer_minutes, 60),
                "90" to stringResource(R.string.sleep_timer_minutes, 90),
                "120" to stringResource(R.string.sleep_timer_minutes, 120)
            ),
            selected = sleepTimer.toString(),
            onSelect = { scope.launch { settings.setSleepTimerMinutes(it.toInt()) } },
            onDismiss = { showSleepTimerDialog = false }
        )
    }
}

@Composable
private fun repeatLabel(mode: String): String = when (mode) {
    "repeat_off" -> stringResource(R.string.default_repeat_off_label)
    "repeat_one" -> stringResource(R.string.default_repeat_one_label)
    else -> stringResource(R.string.default_repeat_all_label)
}