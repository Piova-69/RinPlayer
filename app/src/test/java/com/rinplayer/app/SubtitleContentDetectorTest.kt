package com.rinplayer.app

import com.rinplayer.app.subtitle.SubtitleContentDetector
import com.rinplayer.app.subtitle.model.SubtitleFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleContentDetectorTest {

    @Test
    fun `detects lrc content in txt file`() {
        val text = "[ti:test]\n[ar:x]\n[00:11.82]some line\n[00:15.00]another"
        assertEquals(SubtitleFormat.LRC, SubtitleContentDetector.detect(text, SubtitleFormat.TXT))
    }

    @Test
    fun `detects vtt content`() {
        val text = "WEBVTT\n\n00:00:02.600 --> 00:00:05.966\nhello"
        assertEquals(SubtitleFormat.VTT, SubtitleContentDetector.detect(text, SubtitleFormat.TXT))
    }

    @Test
    fun `plain text falls back to txt`() {
        val text = "line one\nline two\nline three"
        assertEquals(SubtitleFormat.TXT, SubtitleContentDetector.detect(text, SubtitleFormat.TXT))
    }

    @Test
    fun `empty falls back to txt`() {
        assertEquals(SubtitleFormat.TXT, SubtitleContentDetector.detect("", SubtitleFormat.TXT))
    }

    @Test
    fun `explicit extension wins when content ambiguous`() {
        // 无时间戳的 .lrc 内容按扩展名回退
        val text = "just plain words"
        assertEquals(SubtitleFormat.LRC, SubtitleContentDetector.detect(text, SubtitleFormat.LRC))
    }
}