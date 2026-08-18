package com.rinplayer.app

import com.rinplayer.app.subtitle.SubtitleContent
import com.rinplayer.app.subtitle.TxtParser
import com.rinplayer.app.subtitle.TxtTimingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TxtParserTest {

    @Test
    fun `parse produces pending timestamps`() {
        val content = "line1\nline2\n\nline3"
        val result = TxtParser.parse(content) as SubtitleContent.PendingTimestamps
        assertEquals(listOf("line1", "line2", "line3"), result.rawLines)
    }

    @Test
    fun `uniform mode divides duration evenly`() {
        val lines = TxtParser.assignTimestamps(
            rawLines = listOf("a", "b", "c"),
            durationMs = 30000L,
            mode = TxtTimingMode.UNIFORM
        )
        assertEquals(3, lines.size)
        assertEquals(0L, lines[0].startMs)
        assertEquals(10000L, lines[0].endMs)
        assertEquals(10000L, lines[1].startMs)
        assertEquals(20000L, lines[1].endMs)
        assertEquals(20000L, lines[2].startMs)
        assertEquals(30000L, lines[2].endMs)
    }

    @Test
    fun `uniform mode last line ends at duration`() {
        val lines = TxtParser.assignTimestamps(
            rawLines = listOf("a", "b"),
            durationMs = 15000L,
            mode = TxtTimingMode.UNIFORM
        )
        assertEquals(15000L, lines.last().endMs)
    }

    @Test
    fun `fixed seconds mode uses per-line duration`() {
        val lines = TxtParser.assignTimestamps(
            rawLines = listOf("a", "b", "c"),
            durationMs = 0L,
            mode = TxtTimingMode.FIXED_SECONDS,
            fixedSeconds = 5f
        )
        assertEquals(0L, lines[0].startMs)
        assertEquals(5000L, lines[0].endMs)
        assertEquals(5000L, lines[1].startMs)
        assertEquals(10000L, lines[1].endMs)
        assertEquals(10000L, lines[2].startMs)
        assertEquals(15000L, lines[2].endMs)
    }

    @Test
    fun `fixed seconds enforces minimum`() {
        val lines = TxtParser.assignTimestamps(
            rawLines = listOf("a"),
            durationMs = 0L,
            mode = TxtTimingMode.FIXED_SECONDS,
            fixedSeconds = 0.1f
        )
        assertEquals(500L, lines[0].endMs)
    }

    @Test
    fun `uniform falls back to fixed when duration unknown`() {
        val lines = TxtParser.assignTimestamps(
            rawLines = listOf("a", "b"),
            durationMs = 0L,
            mode = TxtTimingMode.UNIFORM
        )
        assertTrue(lines[0].endMs > lines[0].startMs)
    }

    @Test
    fun `empty input yields empty result`() {
        val lines = TxtParser.assignTimestamps(emptyList(), 10000L, TxtTimingMode.UNIFORM)
        assertTrue(lines.isEmpty())
    }
}