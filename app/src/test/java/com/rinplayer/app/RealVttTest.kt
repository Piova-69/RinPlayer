package com.rinplayer.app

import com.rinplayer.app.subtitle.SubtitleContent
import com.rinplayer.app.subtitle.SubtitleContentDetector
import com.rinplayer.app.subtitle.SubtitleParserFactory
import com.rinplayer.app.subtitle.VttParser
import com.rinplayer.app.subtitle.model.SubtitleFormat
import com.rinplayer.app.subtitle.model.SubtitleFormats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RealVttTest {

    // 模拟用户提供的 "Dtrack0_读标题.wav.vtt"（UTF-8 WebVTT）
    private val realVtt = """
        WEBVTT

        00:00:02.600 --> 00:00:05.966
        青春×恋物

        00:00:09.833 --> 00:00:15.000
        纯爱小视频
    """.trimIndent()

    @Test
    fun `detector identifies real vtt`() {
        val detected = SubtitleContentDetector.detect(realVtt, SubtitleFormat.VTT)
        assertEquals(SubtitleFormat.VTT, detected)
    }

    @Test
    fun `vtt parses real content`() {
        val result = VttParser.parse(realVtt) as SubtitleContent.Timed
        assertEquals(2, result.lines.size)
        assertEquals("青春×恋物", result.lines[0].text)
        assertTrue(result.lines[0].startMs == 2600L)
    }

    @Test
    fun `format from name vtt`() {
        assertEquals(SubtitleFormat.VTT, SubtitleFormats.fromFileName("Dtrack0_读标题.wav.vtt"))
    }

    @Test
    fun `factory produces vtt parser`() {
        val parser = SubtitleParserFactory.forFormat(SubtitleFormat.VTT)
        assertTrue(parser is VttParser)
    }

    // 完整 VTT（140 行，含多段时间轴）
    private val fullVtt = buildString {
        appendLine("WEBVTT")
        appendLine()
        appendLine("00:00:02.600 --> 00:00:05.966")
        appendLine("青春×恋物")
        appendLine()
        appendLine("00:00:09.833 --> 00:00:15.000")
        appendLine("纯爱小视频")
        appendLine()
        appendLine("00:01:29.133 --> 00:01:36.700")
        appendLine("闭上眼，深呼吸")
        appendLine()
        appendLine("00:01:36.700 --> 00:01:41.000")
        appendLine("放松身体")
    }

    @Test
    fun `vtt parses full content multiple cues`() {
        val result = VttParser.parse(fullVtt) as SubtitleContent.Timed
        assertEquals(4, result.lines.size)
        assertEquals(2600L, result.lines[0].startMs)
        assertEquals("闭上眼，深呼吸", result.lines[2].text)
    }

    @Test
    fun `vtt strips brace tags without regex crash`() {
        // 含 {voice 注释} 和 <c> 标签的行，应被清理且不抛 PatternSyntaxException
        val content = "WEBVTT\n\n00:00:01.000 --> 00:00:03.000\n<c>hello</c> {voice:girl} world"
        val result = runCatching { VttParser.parse(content) }
        assertTrue("parse must not crash", result.isSuccess)
        val timed = result.getOrNull() as? SubtitleContent.Timed
        assertEquals(1, timed?.lines?.size)
        assertEquals("hello  world", timed?.lines?.get(0)?.text?.trim())
    }
}