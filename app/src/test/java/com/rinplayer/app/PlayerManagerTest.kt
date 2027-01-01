package com.rinplayer.app

import android.app.Application
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.rinplayer.app.core.player.PlayerManager
import com.rinplayer.app.core.player.RepeatMode
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PlayerManagerTest {
    private val pm = PlayerManager
    private val timer = pm.sleepTimerManager
    private val playback = PlaybackFixture()

    @Before fun start() = playback.start()
    @After fun close() = playback.close()

    @Test
    fun playbackModesCycleBackToOff() {
        pm.setRepeatMode(RepeatMode.OFF)
        val modes = (1..4).map {
            pm.cyclePlaybackMode()
            if (pm.shuffleEnabled.value) "SHUFFLE" else pm.repeatMode.value.name
        }
        assertEquals(listOf("ALL", "ONE", "SHUFFLE", "OFF"), modes)
        assertEquals(Player.REPEAT_MODE_OFF, playback.repeat)
        assertFalse(playback.shuffle)
    }

    @Test
    fun queueTimerWaitsForActualEndIncludingWhenShuffled() {
        pm.setRepeatMode(RepeatMode.ONE)
        pm.setShuffle(true)
        timer.startFinishPlaylist()
        assertEquals(Player.REPEAT_MODE_OFF, playback.repeat)
        assertTrue(playback.shuffle)
        playback.transition(2)
        playback.transition(1)
        assertEquals(0, playback.pauses)
        assertTrue(timer.timerState.value.isActive)
        playback.listener.onPlaybackStateChanged(Player.STATE_ENDED)
        assertEquals(1, playback.pauses)
        assertFalse(timer.timerState.value.isActive)
        assertEquals(Player.REPEAT_MODE_ONE, playback.repeat)
        assertTrue(playback.shuffle)
        playback.listener.onPlaybackStateChanged(Player.STATE_ENDED)
        assertEquals(1, playback.pauses)
    }

    @Test
    fun noEarlyPauseOnLastSongAndCancelRestoresLatestMode() {
        timer.startFinishPlaylist()
        playback.transition(1)
        playback.transition(2)
        assertEquals(0, playback.pauses)
        pm.setRepeatMode(RepeatMode.ONE)
        assertEquals(Player.REPEAT_MODE_OFF, playback.repeat)
        timer.cancel()
        assertEquals(Player.REPEAT_MODE_ONE, playback.repeat)
        assertFalse(playback.pauseAtEnd)
    }

    @Test
    fun manualSkipDoesNotConsumeFinishCurrentTimer() {
        timer.startFinishCurrent()
        assertTrue(playback.pauseAtEnd)
        pm.next()
        assertEquals(playback.tracks[1], pm.currentSong.value)
        assertEquals(0, playback.pauses)
        assertTrue(timer.timerState.value.isActive)
        playback.listener.onPlayWhenReadyChanged(false, Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM)
        assertEquals(1, playback.pauses)
        assertFalse(playback.pauseAtEnd)
        assertFalse(timer.timerState.value.isActive)
    }

    @Test
    fun endWithoutTransitionDisarmsCurrentTimer() {
        timer.startFinishCurrent()
        playback.listener.onPlaybackStateChanged(Player.STATE_ENDED)
        assertFalse(timer.timerState.value.isActive)
        assertEquals(1, playback.pauses)
    }

    @Test
    fun fallbackAutomaticTransitionPausesOnceAndPublishesNewSong() {
        timer.startFinishCurrent()
        playback.transition(1)
        assertEquals(1, playback.pauses)
        assertFalse(timer.timerState.value.isActive)
        playback.transition(2)
        assertEquals(1, playback.pauses)
        assertEquals(playback.tracks[2], pm.currentSong.value)
    }

    @Test
    fun replacementQueueIsVisibleBeforeSynchronousTransition() {
        timer.startFinishCurrent()
        pm.playQueue(playback.tracks.reversed(), 0)
        assertEquals(playback.tracks[2], pm.currentSong.value)
        assertEquals(0, playback.pauses)
        assertTrue(timer.timerState.value.isActive)
    }

    @Test
    fun pausedSeekAndSkipPublishImmediatelyAndClamp() {
        pm.seekTo(30_000)
        assertEquals(30_000L, playback.position)
        assertEquals(30_000L, pm.positionMs.value)
        pm.seekForward(10)
        assertEquals(40_000L, pm.positionMs.value)
        pm.seekBackward(30)
        assertEquals(10_000L, pm.positionMs.value)
        pm.seekBackward(30)
        assertEquals(0L, pm.positionMs.value)
        pm.seekForward(90)
        assertEquals(60_000L, pm.positionMs.value)
    }

    @Test
    fun pausedSeekPublishesActualMedia3Position() {
        playback.close()
        val player = pm.getOrCreatePlayer(RuntimeEnvironment.getApplication())
        try {
            player.setMediaItem(MediaItem.fromUri("file:///sample.wav"))
            player.pause()
            pm.seekTo(30_000L)
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(30_000L, player.currentPosition)
            assertEquals(30_000L, pm.positionMs.value)
        } finally {
            pm.detachPlayer()
            player.release()
        }
    }
}
