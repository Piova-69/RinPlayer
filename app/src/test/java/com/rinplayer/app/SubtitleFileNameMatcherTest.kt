package com.rinplayer.app

import com.rinplayer.app.subtitle.SubtitleFileNameMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleFileNameMatcherTest {

    @Test
    fun `matches basic pattern`() {
        val matcher = SubtitleFileNameMatcher(listOf("{name}.lrc"))
        assertEquals("audio.lrc", matcher.matchForAudio("audio.mp3"))
    }

    @Test
    fun `matches multi segment patterns`() {
        val matcher = SubtitleFileNameMatcher(listOf("{name}.wav.lrc"))
        assertEquals("audio.wav.lrc", matcher.matchForAudio("audio.wav"))
    }

    @Test
    fun `matches zh pattern`() {
        val matcher = SubtitleFileNameMatcher(listOf("{name}.zh.lrc", "{name}.中文.txt"))
        assertEquals("audio.zh.lrc", matcher.matchForAudio("audio.mp3"))
    }

    @Test
    fun `candidates preserve priority order`() {
        val matcher = SubtitleFileNameMatcher(listOf("{name}.zh.lrc", "{name}.lrc", "{name}.txt"))
        assertEquals(
            listOf("audio.zh.lrc", "audio.lrc", "audio.txt"),
            matcher.candidatesForAudio("audio.mp3")
        )
    }

    @Test
    fun `audio with dots in name uses last dot for extension`() {
        val matcher = SubtitleFileNameMatcher(listOf("{name}.lrc"))
        assertEquals("my.song.name.lrc", matcher.matchForAudio("my.song.name.mp3"))
    }

    @Test
    fun `valid pattern requires placeholder`() {
        assertTrue(SubtitleFileNameMatcher(listOf("{name}.lrc")).isValidPattern("{name}.lrc"))
        assertFalse(SubtitleFileNameMatcher(listOf("fixed.lrc")).isValidPattern("fixed.lrc"))
    }

    @Test
    fun `disabled when empty`() {
        assertFalse(SubtitleFileNameMatcher(emptyList()).isEnabled())
    }
}