package com.rinplayer.app.ui.settings.page

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.rinplayer.app.ui.settings.components.SettingChoiceDialog
import com.rinplayer.app.ui.settings.components.SettingRow
import com.rinplayer.app.ui.settings.components.SettingSlider
import com.rinplayer.app.ui.settings.components.SettingSwitch
import kotlinx.coroutines.launch

@Composable
fun PlaybackSettingsPage(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = AppContainer.settingsRepository

    val seekStep by settings.seekStepSecondsFlow.collectAsState(initial = 10)
    val repeatMode by settings.defaultRepeatModeFlow.collectAsState(initial = "repeat_all")
    val speed by settings.defaultPlaybackSpeedFlow.collectAsState(initial = 1f)
    val rememberPosition by settings.rememberPositionFlow.collectAsState(initial = true)
    val sleepTimer by settings.sleepTimerMinutesFlow.collectAsState(initial = 0)
    val skipIntroMs by settings.skipIntroMsFlow.collectAsState(initial = 0L)
    val skipOutroMs by settings.skipOutroMsFlow.collectAsState(initial = 0L)

    var showSeekStepDialog by remember { mutableStateOf(false) }
    var showRepeatDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }

    SettingsPageScaffold(title = stringResource(R.string.settings_playback), onBack = onBack) { modifier ->
        Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            SettingRow(
                title = stringResource(R.string.setting_seek_step),
                subtitle = if (seekStep == 10) stringResource(R.string.setting_seek_step_10s) else stringResource(R.string.setting_seek_step_30s),
                onClick = { showSeekStepDialog = true }
            )
            SettingRow(
                title = stringResource(R.string.setting_default_repeat),
                subtitle = repeatLabel(context, repeatMode),
                onClick = { showRepeatDialog = true }
            )
            SettingSlider(
                title = stringResource(R.string.setting_default_speed),
                value = speed,
                onValueChange = { scope.launch { settings.setDefaultPlaybackSpeed(it) } },
                valueRange = 0.5f..2f,
                steps = 14,
                valueDisplay = "${speed}x"
            )
            SettingSwitch(
                title = stringResource(R.string.setting_remember_position),
                checked = rememberPosition,
                onCheckedChange = { scope.launch { settings.setRememberPosition(it) } }
            )
            SettingRow(
                title = stringResource(R.string.setting_sleep_timer),
                subtitle = if (sleepTimer <= 0) stringResource(R.string.setting_sleep_timer_off) else stringResource(R.string.sleep_timer_minutes, sleepTimer),
                onClick = { showSleepTimerDialog = true }
            )
            SettingSlider(
                title = stringResource(R.string.setting_skip_intro),
                value = (skipIntroMs / 1000).toFloat(),
                onValueChange = { scope.launch { settings.setSkipIntroMs((it * 1000).toLong()) } },
                valueRange = 0f..120f,
                steps = 47,
                valueDisplay = "${skipIntroMs / 1000}s"
            )
            SettingSlider(
                title = stringResource(R.string.setting_skip_outro),
                value = (skipOutroMs / 1000).toFloat(),
                onValueChange = { scope.launch { settings.setSkipOutroMs((it * 1000).toLong()) } },
                valueRange = 0f..120f,
                steps = 47,
                valueDisplay = "${skipOutroMs / 1000}s"
            )
        }
    }

    if (showSeekStepDialog) {
        SettingChoiceDialog(
            title = stringResource(R.string.setting_seek_step),
            options = listOf(
                "10" to stringResource(R.string.setting_seek_step_10s),
                "30" to stringResource(R.string.setting_seek_step_30s)
            ),
            selected = seekStep.toString(),
            onSelect = { scope.launch { settings.setSeekStepSeconds(it.toInt()) }; showSeekStepDialog = false },
            onDismiss = { showSeekStepDialog = false }
        )
    }

    if (showRepeatDialog) {
        SettingChoiceDialog(
            title = stringResource(R.string.setting_default_repeat),
            options = listOf(
                "repeat_off" to stringResource(R.string.setting_repeat_off),
                "repeat_all" to stringResource(R.string.setting_repeat_all),
                "repeat_one" to stringResource(R.string.setting_repeat_one)
            ),
            selected = repeatMode,
            onSelect = { scope.launch { settings.setDefaultRepeatMode(it) }; showRepeatDialog = false },
            onDismiss = { showRepeatDialog = false }
        )
    }

    if (showSleepTimerDialog) {
        SettingChoiceDialog(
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
            onSelect = { scope.launch { settings.setSleepTimerMinutes(it.toInt()) }; showSleepTimerDialog = false },
            onDismiss = { showSleepTimerDialog = false }
        )
    }
}

@Composable
private fun repeatLabel(context: android.content.Context, mode: String): String = when (mode) {
    "repeat_off" -> context.getString(R.string.default_repeat_off_label)
    "repeat_one" -> context.getString(R.string.default_repeat_one_label)
    else -> context.getString(R.string.default_repeat_all_label)
}