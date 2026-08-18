package com.rinplayer.app

import com.rinplayer.app.subtitle.LrcParser
import com.rinplayer.app.subtitle.SubtitleContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun `parses mm ss xx timestamps`() {
        val content = """
            [ti:test]
            [ar:artist]
            [00:01.00]第一行
            [00:05.50]第二行
            [00:10.25]第三行
        """.trimIndent()

        val result = LrcParser.parse(content) as SubtitleContent.Timed
        assertEquals(3, result.lines.size)
        assertEquals(1000L, result.lines[0].startMs)
        assertEquals(5500L, result.lines[1].startMs)
        assertEquals(10250L, result.lines[2].startMs)
    }

    @Test
    fun `parses mm ss without fraction`() {
        val content = """
            [00:01]first
            [00:02]second
        """.trimIndent()

        val result = LrcParser.parse(content) as SubtitleContent.Timed
        assertEquals(2, result.lines.size)
        assertEquals(1000L, result.lines[0].startMs)
        assertEquals(2000L, result.lines[1].startMs)
    }

    @Test
    fun `multiple timestamps on one line produce multiple entries`() {
        val content = "[00:01.00][00:03.00]repeat line"
        val result = LrcParser.parse(content) as SubtitleContent.Timed
        assertEquals(2, result.lines.size)
        assertEquals(1000L, result.lines[0].startMs)
        assertEquals(3000L, result.lines[1].startMs)
        assertEquals("repeat line", result.lines[0].text)
    }

    @Test
    fun `end times assigned from next start`() {
        val content = "[00:01.00]a\n[00:04.00]b"
        val result = LrcParser.parse(content) as SubtitleContent.Timed
        assertEquals(4000L, result.lines[0].endMs)
        assertTrue(result.lines[1].endMs >= result.lines[1].startMs)
    }

    @Test
    fun `metadata lines are skipped`() {
        val content = "[ti:x]\n[ar:y]\n[al:z]\n[offset:500]\n[00:01.00]real"
        val result = LrcParser.parse(content) as SubtitleContent.Timed
        assertEquals(1, result.lines.size)
    }

    @Test
    fun `unsorted input gets sorted`() {
        val content = "[00:05.00]late\n[00:01.00]early"
        val result = LrcParser.parse(content) as SubtitleContent.Timed
        assertEquals("early", result.lines[0].text)
        assertEquals("late", result.lines[1].text)
    }
}