package com.rinplayer.app.core.player

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SleepTimerMode { COUNTDOWN, FINISH_CURRENT, FINISH_PLAYLIST }

data class SleepTimerState(
    val isActive: Boolean = false,
    val mode: SleepTimerMode = SleepTimerMode.COUNTDOWN,
    val minutes: Int = 0,
    val remainingMs: Long = 0L
) {
    fun formatRemaining(): String {
        val seconds = (remainingMs + 999) / 1000
        return "%d:%02d".format(seconds / 60, seconds % 60)
    }
}

/** 设置页和播放页共用同一份一次性定时状态。时长按经过的时间计算，不随系统校时跳变。 */
class SleepTimerManager(
    private val scope: CoroutineScope,
    private val pause: () -> Unit,
    private val applyMode: (SleepTimerMode?) -> Unit,
    private val elapsedMs: () -> Long = SystemClock::elapsedRealtime
) {
    private val state = MutableStateFlow(SleepTimerState())
    val timerState = state.asStateFlow()
    private var countdownJob: Job? = null

    fun startCountdown(minutes: Int) {
        if (minutes <= 0) return cancel()
        val duration = minutes * 60_000L
        val end = elapsedMs() + duration
        set(SleepTimerState(isActive = true, minutes = minutes, remainingMs = duration))
        countdownJob = scope.launch {
            while (true) {
                val remaining = end - elapsedMs()
                if (remaining <= 0) {
                    stop()
                    break
                }
                state.value = state.value.copy(remainingMs = remaining)
                delay(minOf(remaining, 1000L))
            }
        }
    }

    fun startFinishCurrent() = set(SleepTimerState(true, SleepTimerMode.FINISH_CURRENT))
    fun startFinishPlaylist() = set(SleepTimerState(true, SleepTimerMode.FINISH_PLAYLIST))
    fun cancel() = set(SleepTimerState())

    /** 只接受自然结束或按设置跳过片尾的事件，手动切换、替换列表不会消费定时器。 */
    fun onTrackEnded(queueEnded: Boolean): Boolean {
        val timer = state.value
        if (!timer.isActive || timer.mode == SleepTimerMode.COUNTDOWN) return false
        if (timer.mode == SleepTimerMode.FINISH_PLAYLIST && !queueEnded) return false
        stop()
        return true
    }

    private fun set(value: SleepTimerState) {
        countdownJob?.cancel()
        countdownJob = null
        state.value = value
        applyMode(value.mode.takeIf { value.isActive })
    }

    private fun stop() {
        pause()
        cancel()
    }
}
