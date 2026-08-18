package com.rinplayer.app

import com.rinplayer.app.subtitle.SubtitleContent
import com.rinplayer.app.subtitle.VttParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VttParserTest {

    @Test
    fun `parses basic vtt with header`() {
        val content = """
            WEBVTT

            00:00.000 --> 00:02.000
            Hello world

            00:02.000 --> 00:04.500
            Second line
        """.trimIndent()

        val result = VttParser.parse(content) as SubtitleContent.Timed
        assertEquals(2, result.lines.size)
        assertEquals("Hello world", result.lines[0].text)
        assertEquals(0L, result.lines[0].startMs)
        assertEquals(2000L, result.lines[0].endMs)
        assertEquals(4500L, result.lines[1].endMs)
    }

    @Test
    fun `parses hh mm ss mmm timestamps`() {
        val content = "01:02:03.500 --> 01:02:06.250\ntext"
        val result = VttParser.parse(content) as SubtitleContent.Timed
        assertEquals(1, result.lines.size)
        assertEquals((3600 + 120 + 3) * 1000L + 500L, result.lines[0].startMs)
        assertEquals((3600 + 120 + 6) * 1000L + 250L, result.lines[0].endMs)
    }

    @Test
    fun `multiline blocks are joined`() {
        val content = """
            00:00.000 --> 00:03.000
            line one
            line two
        """.trimIndent()
        val result = VttParser.parse(content) as SubtitleContent.Timed
        assertEquals("line one\nline two", result.lines[0].text)
    }

    @Test
    fun `style tags are stripped`() {
        val content = "00:00.000 --> 00:02.000\n<c.yellow>highlighted</c> <i>italic</i>"
        val result = VttParser.parse(content) as SubtitleContent.Timed
        assertEquals("highlighted italic", result.lines[0].text)
    }

    @Test
    fun `cue numbers are skipped`() {
        val content = """
            WEBVTT

            1
            00:00.000 --> 00:01.000
            first

            2
            00:01.000 --> 00:02.000
            second
        """.trimIndent()
        val result = VttParser.parse(content) as SubtitleContent.Timed
        assertEquals(2, result.lines.size)
    }

    @Test
    fun `comma decimal separator works`() {
        val content = "00:01,500 --> 00:03,250\ntext"
        val result = VttParser.parse(content) as SubtitleContent.Timed
        assertEquals(1500L, result.lines[0].startMs)
        assertEquals(3250L, result.lines[0].endMs)
    }

    @Test
    fun `empty file yields empty result`() {
        val result = VttParser.parse("") as SubtitleContent.Timed
        assertTrue(result.lines.isEmpty())
    }
}