package com.rinplayer.app

import com.rinplayer.app.subtitle.SubtitleIndex
import com.rinplayer.app.subtitle.SubtitleTimeUtils
import com.rinplayer.app.subtitle.model.SubtitleLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleIndexTest {

    private fun lines(): List<SubtitleLine> = listOf(
        SubtitleLine("a", 0L, 1000L),
        SubtitleLine("b", 1000L, 2000L),
        SubtitleLine("c", 2000L, 3000L),
        SubtitleLine("d", 3000L, 4000L)
    )

    @Test
    fun `finds current index within range`() {
        val l = lines()
        assertEquals(0, SubtitleIndex.findCurrentIndex(l, 500L))
        assertEquals(1, SubtitleIndex.findCurrentIndex(l, 1500L))
        assertEquals(2, SubtitleIndex.findCurrentIndex(l, 2999L))
        assertEquals(3, SubtitleIndex.findCurrentIndex(l, 3500L))
    }

    @Test
    fun `before first returns -1`() {
        // 首行从 1000ms 开始，位置 0 在其之前
        val l = listOf(
            SubtitleLine("a", 1000L, 2000L),
            SubtitleLine("b", 2000L, 3000L)
        )
        assertEquals(-1, SubtitleIndex.findCurrentIndex(l, 0L))
        assertEquals(0, SubtitleIndex.findCurrentIndex(l, 1000L))
    }

    @Test
    fun `after last returns last index`() {
        assertEquals(3, SubtitleIndex.findCurrentIndex(lines(), 999999L))
    }

    @Test
    fun `empty lines returns -1`() {
        assertEquals(-1, SubtitleIndex.findCurrentIndex(emptyList(), 100L))
    }

    @Test
    fun `offset shifts lookup`() {
        // 偏移 +500ms 相当于当前位置后移
        assertEquals(1, SubtitleIndex.findCurrentIndex(lines(), 500L, offsetMs = 500L))
        assertEquals(0, SubtitleIndex.findCurrentIndex(lines(), 500L, offsetMs = -500L))
    }

    @Test
    fun `line progress clamped`() {
        val l = lines()
        assertEquals(0f, SubtitleIndex.lineProgress(l[1], 1000L))
        assertEquals(0.5f, SubtitleIndex.lineProgress(l[1], 1500L), 0.01f)
        assertEquals(1f, SubtitleIndex.lineProgress(l[1], 3000L))
    }

    @Test
    fun `offset clamped to plus minus 10 seconds`() {
        assertEquals(10_000L, SubtitleTimeUtils.clampOffset(50_000L))
        assertEquals(-10_000L, SubtitleTimeUtils.clampOffset(-50_000L))
        assertEquals(0L, SubtitleTimeUtils.clampOffset(0L))
    }

    @Test
    fun `offset applied to lines`() {
        val l = lines()
        val shifted = SubtitleTimeUtils.applyOffset(l, 1000L)
        assertEquals(1000L, shifted[0].startMs)
        assertEquals(2000L, shifted[0].endMs)
        assertTrue(shifted.all { it.startMs >= 0L && it.endMs >= 0L })
    }
}