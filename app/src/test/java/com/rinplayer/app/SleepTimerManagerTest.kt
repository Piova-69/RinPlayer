package com.rinplayer.app

import com.rinplayer.app.core.player.SleepTimerManager
import com.rinplayer.app.core.player.SleepTimerMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SleepTimerManagerTest {
    @Test
    fun countdownFinishesExactlyOnceAtDeadline() = runTest {
        var pauses = 0
        var applied: SleepTimerMode? = null
        val manager = SleepTimerManager(this, { pauses++ }, { applied = it }) { testScheduler.currentTime }
        manager.startCountdown(1)
        assertEquals("1:00", manager.timerState.value.formatRemaining())
        assertEquals(SleepTimerMode.COUNTDOWN, applied)
        advanceTimeBy(59_999)
        assertEquals(0, pauses)
        assertEquals("0:01", manager.timerState.value.formatRemaining())
        advanceTimeBy(1)
        runCurrent()
        assertEquals(1, pauses)
        assertFalse(manager.timerState.value.isActive)
        assertNull(applied)
        assertFalse(manager.onTrackEnded(queueEnded = true))
        assertEquals(1, pauses)
    }

    @Test
    fun switchingModesAndCancellingDisarmEarlierDeadlines() = runTest {
        var pauses = 0
        val manager = SleepTimerManager(this, { pauses++ }, {}) { testScheduler.currentTime }
        manager.startCountdown(1)
        advanceTimeBy(10_000)
        manager.startFinishPlaylist()
        advanceTimeBy(60_000)
        assertFalse(manager.onTrackEnded(queueEnded = false))
        assertTrue(manager.onTrackEnded(queueEnded = true))
        assertEquals(1, pauses)
        manager.startFinishCurrent()
        assertTrue(manager.onTrackEnded(queueEnded = false))
        manager.startCountdown(1)
        manager.cancel()
        advanceTimeBy(61_000)
        assertEquals(2, pauses)
        assertFalse(manager.timerState.value.isActive)
    }
}
