package com.rinplayer.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rinplayer.app.R
import com.rinplayer.app.core.player.PlayerManager
import com.rinplayer.app.core.player.SleepTimerMode
import com.rinplayer.app.core.player.SleepTimerState

@Composable
internal fun SleepTimerState.label(): String = when {
    !isActive -> stringResource(R.string.setting_sleep_timer_off)
    mode == SleepTimerMode.FINISH_CURRENT -> stringResource(R.string.sleep_timer_finish_current)
    mode == SleepTimerMode.FINISH_PLAYLIST -> stringResource(R.string.sleep_timer_finish_playlist)
    else -> stringResource(R.string.sleep_timer_remaining, formatRemaining())
}

/** 设置页与播放页都直接操作正在运行的定时器，避免展示过期的偏好值。 */
@Composable
internal fun SleepTimerDialog(onDismiss: () -> Unit) {
    val manager = PlayerManager.sleepTimerManager
    val timer by manager.timerState.collectAsState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sleep_timer_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (timer.isActive) {
                    Text(timer.label(), color = MaterialTheme.colorScheme.primary)
                }
                @Composable
                fun option(text: String, action: () -> Unit) {
                    Text(
                        text = text,
                        modifier = Modifier.fillMaxWidth().clickable {
                            action()
                            onDismiss()
                        }.padding(vertical = 14.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                for (minutes in listOf(15, 30, 45, 60, 90, 120)) {
                    option(stringResource(R.string.sleep_timer_minutes, minutes)) { manager.startCountdown(minutes) }
                }
                option(stringResource(R.string.sleep_timer_finish_current), manager::startFinishCurrent)
                option(stringResource(R.string.sleep_timer_finish_playlist), manager::startFinishPlaylist)
            }
        },
        dismissButton = {
            if (timer.isActive) {
                TextButton(onClick = { manager.cancel(); onDismiss() }) {
                    Text(stringResource(R.string.sleep_timer_cancel), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}
