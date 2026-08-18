package com.rinplayer.app

import com.rinplayer.app.subtitle.SubtitleContent
import com.rinplayer.app.subtitle.VttParser
import com.rinplayer.app.subtitle.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleSubtitleTest {

    private val sampleVtt = "WEBVTT\r\n\r\n" +
        "00:00:02.600 --> 00:00:05.966\r\n" +
        "青春×恋物\r\n\r\n" +
        "00:00:09.833 --> 00:00:15.000\r\n" +
        "纯爱小视频\r\n"

    private val sampleTxtAsLrc = "[ti:]\r\n[ar:]\r\n[al:]\r\n[by:linglin]\r\n" +
        "[00:00.00]\u00A0\u00A0\r\n" +
        "[00:11.82]缓缓地...啊，等你睡着了\r\n" +
        "[00:14.15]真高..."

    @Test
    fun `vtt sample parses`() {
        val result = VttParser.parse(sampleVtt) as SubtitleContent.Timed
        assertTrue(result.lines.isNotEmpty())
        assertEquals("青春×恋物", result.lines[0].text)
        assertEquals(2600L, result.lines[0].startMs)
    }

    @Test
    fun `txt containing lrc timestamps parses as lrc`() {
        val result = LrcParser.parse(sampleTxtAsLrc) as SubtitleContent.Timed
        assertTrue(result.lines.isNotEmpty())
        // 至少有一行带时间戳
        assertEquals(11820L, result.lines.first { it.startMs == 11820L }.startMs)
    }
}