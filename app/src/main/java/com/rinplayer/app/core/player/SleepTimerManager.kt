package com.rinplayer.app.core.player

import com.rinplayer.app.util.DiagLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SleepTimerMode { COUNTDOWN, FINISH_CURRENT, FINISH_PLAYLIST }

data class SleepTimerState(
    val isActive: Boolean = false,
    val mode: SleepTimerMode = SleepTimerMode.COUNTDOWN,
    val endAtElapsedMs: Long = 0L,
    val remainingMs: Long = 0L
)

/**
 * 睡眠定时器：倒计时停止 / 播完当前 / 播完整个队列后暂停。
 */
class SleepTimerManager(private val scope: CoroutineScope) {

    private val _timerState = MutableStateFlow(SleepTimerState())
    val timerState: StateFlow<SleepTimerState> = _timerState.asStateFlow()

    private var countdownJob: Job? = null

    /** 倒计时模式：minutes 分钟后暂停。 */
    fun startCountdown(minutes: Int) {
        cancel()
        if (minutes <= 0) return
        val endAt = System.currentTimeMillis() + minutes * 60_000L
        _timerState.value = SleepTimerState(
            isActive = true,
            mode = SleepTimerMode.COUNTDOWN,
            endAtElapsedMs = endAt,
            remainingMs = minutes * 60_000L
        )
        countdownJob = scope.launch {
            while (_timerState.value.isActive) {
                val remaining = endAt - System.currentTimeMillis()
                if (remaining <= 0) {
                    triggerStop()
                    break
                }
                _timerState.value = _timerState.value.copy(remainingMs = remaining)
                delay(1000)
            }
        }
    }

    fun startFinishCurrent() {
        cancel()
        _timerState.value = SleepTimerState(isActive = true, mode = SleepTimerMode.FINISH_CURRENT)
    }

    fun startFinishPlaylist() {
        cancel()
        _timerState.value = SleepTimerState(isActive = true, mode = SleepTimerMode.FINISH_PLAYLIST)
    }

    /** 由 PlayerManager 在曲目结束时调用，处理 FINISH_CURRENT 模式。 */
    fun onTrackEnded() {
        val state = _timerState.value
        if (!state.isActive) return
        when (state.mode) {
            SleepTimerMode.FINISH_CURRENT -> triggerStop()
            SleepTimerMode.FINISH_PLAYLIST -> {
                if (PlayerManager.currentIndex.value >= PlayerManager.queue.value.lastIndex) {
                    triggerStop()
                }
            }
            else -> Unit
        }
    }

    fun cancel() {
        countdownJob?.cancel()
        countdownJob = null
        _timerState.value = SleepTimerState()
    }

    fun formatRemaining(): String {
        val ms = _timerState.value.remainingMs
        val totalSec = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(totalSec / 60, totalSec % 60)
    }

    private fun triggerStop() {
        DiagLog.d("SleepTimer", "triggerStop")
        cancel()
        PlayerManager.pause()
    }
}