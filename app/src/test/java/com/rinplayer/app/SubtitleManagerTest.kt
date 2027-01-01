package com.rinplayer.app

import android.app.Application
import android.net.Uri
import android.os.Looper
import androidx.media3.common.Player
import androidx.room.Room
import com.rinplayer.app.core.player.PlayerManager
import com.rinplayer.app.data.db.RinDatabase
import com.rinplayer.app.data.repository.FolderRepository
import com.rinplayer.app.data.repository.SettingsRepository
import com.rinplayer.app.data.repository.SubtitleSelectionStore
import com.rinplayer.app.subtitle.SubtitleManager
import com.rinplayer.app.subtitle.SubtitleUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SubtitleManagerTest {
    private val context = RuntimeEnvironment.getApplication()
    private val db = Room.inMemoryDatabaseBuilder(context, RinDatabase::class.java).build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val settings = SettingsRepository(InMemoryPreferencesDataStore())
    private val selections = SubtitleSelectionStore(InMemoryPreferencesDataStore())
    private val manager = SubtitleManager(context, settings, selections, FolderRepository(context, db), scope)
    private val playback = PlaybackFixture(duration = 0)
    private val state get() = manager.subtitleState.value

    @Before
    fun prepare() {
        playback.start()
        manager.start()
        await { !it.loading }
    }

    @After
    fun close() {
        scope.cancel()
        playback.close()
        shadowOf(Looper.getMainLooper()).idle()
        db.close()
    }

    // 仅泵送主线程，实际的文件读取和 Room 查询仍由工作线程完成。
    private fun await(condition: (SubtitleUiState) -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        do {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition(state)) return
            Thread.sleep(5)
        } while (System.nanoTime() < deadline)
        fail("Subtitle state did not settle: $state")
    }

    private fun load(name: String, text: String) {
        val file = File(context.cacheDir, name).apply { writeText(text) }
        manager.loadManual(Uri.fromFile(file))
    }

    private fun ready(duration: Long = 60_000) {
        playback.duration = duration
        playback.listener.onPlaybackStateChanged(Player.STATE_READY)
    }

    @Test
    fun durationBeforeFileAndSecondManualTxtBothGetTimed() {
        ready()
        load("first.txt", "A\nB")
        await { it.currentText == "A" }
        assertEquals(30_000L, state.lines[1].startMs)
        load("second.txt", "First\nSecond\nThird")
        await { it.currentText == "First" }
        assertEquals(20_000L, state.lines[1].startMs)
        assertTrue(state.isManual)
    }

    @Test
    fun fileBeforeDurationAndConsecutiveTracksWithEqualDuration() {
        load("first.txt", "A\nB")
        await { it.waitingForDuration }
        assertTrue(state.lines.isEmpty())
        ready()
        await { it.currentText == "A" }
        assertEquals(30_000L, state.lines[1].startMs)
        playback.transition(1)
        load("second.txt", "X\nY")
        await { it.currentText == "X" }
        assertEquals(30_000L, state.lines[1].startMs)
        ready(90_000)
        await { it.lines.getOrNull(1)?.startMs == 45_000L }
    }

    @Test
    fun fixedSecondsAndOffsetRecalculateWhilePausedWithoutDuration() {
        runBlocking {
            settings.setSubtitleTxtMode("fixed")
            settings.setSubtitleTxtFixedSeconds(3f)
        }
        load("words.txt", "First\nSecond")
        await { it.currentText == "First" }
        assertEquals(3000L, state.lines[1].startMs)
        runBlocking { settings.setSubtitleTxtFixedSeconds(1.5f) }
        await { it.lines.getOrNull(1)?.startMs == 1500L }
        runBlocking { settings.setSubtitleDefaultOffsetMs(1600) }
        await { it.currentText == "Second" }
        runBlocking { settings.setSubtitleDefaultOffsetMs(-1000) }
        await { it.currentIndex == -1 }
    }

    @Test
    fun noScreenNeededForBackgroundSwitchOrPausedSeek() {
        ready()
        load("song.lrc", "[00:00.00]first\n[00:05.00]second")
        await { it.currentText == "first" }
        PlayerManager.seekTo(7000)
        await { it.currentText == "second" }
        playback.transition(1)
        assertNull(state.currentText)
        await { !it.loading }
        assertTrue(state.lines.isEmpty())
        playback.transition(0, Player.MEDIA_ITEM_TRANSITION_REASON_SEEK)
        await { it.currentText == "first" }
        manager.clearManualSelection()
        await { !it.loading && it.currentText == null }
        assertFalse(state.isManual)
        playback.transition(1)
        playback.transition(0)
        await { !it.loading }
        assertNull(state.currentText)
    }

    @Test
    fun quickChangesDoNotPublishLateManualLoadForPreviousSong() {
        ready()
        load("a.lrc", "[00:00.00]only A")
        playback.transition(1)
        playback.transition(2, Player.MEDIA_ITEM_TRANSITION_REASON_SEEK)
        load("c.lrc", "[00:00.00]only C")
        await { it.currentText == "only C" }
        assertEquals("c.lrc", state.loadedFileName)
        playback.transition(0)
        await { it.currentText == "only A" }
        playback.transition(2)
        await { it.currentText == "only C" }
        PlayerManager.clearQueue()
        assertNull(state.currentText)
        assertTrue(state.lines.isEmpty())
    }
}
