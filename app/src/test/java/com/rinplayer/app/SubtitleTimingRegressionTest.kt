package com.rinplayer.app

import com.rinplayer.app.data.repository.SettingsRepository
import com.rinplayer.app.subtitle.LrcParser
import com.rinplayer.app.subtitle.SubtitleContent
import com.rinplayer.app.subtitle.SubtitleFileNameMatcher
import com.rinplayer.app.subtitle.SubtitleIndex
import com.rinplayer.app.subtitle.TextEncodingDetector
import com.rinplayer.app.subtitle.VttParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleTimingRegressionTest {
    @Test
    fun bomDoesNotDiscardFirstTimedLine() {
        val bytes = "\uFEFF[00:00.00]first\n[00:05.00]second".toByteArray()
        val lrc = LrcParser.parse(TextEncodingDetector.decode(bytes)) as SubtitleContent.Timed
        assertEquals(listOf("first", "second"), lrc.lines.map { it.text })
        assertEquals(1, SubtitleIndex.findCurrentIndex(lrc.lines, 75_000))
    }

    @Test
    fun vttEndIsExclusiveAndShortCuesRespectSpeedAndOffset() {
        val vtt = VttParser.parse(
            "WEBVTT\n\n00:00:01.000 --> 00:00:01.100\nA\n\n00:00:05.000 --> 00:00:07.000\nB\n"
        ) as SubtitleContent.Timed
        val lines = vtt.lines
        assertEquals(-1, SubtitleIndex.findCurrentIndex(lines, 999))
        assertEquals(0, SubtitleIndex.findCurrentIndex(lines, 1000))
        assertEquals(0, SubtitleIndex.findCurrentIndex(lines, 1099))
        assertEquals(-1, SubtitleIndex.findCurrentIndex(lines, 1100))
        assertEquals(-1, SubtitleIndex.findCurrentIndex(lines, 3500))
        assertEquals(1, SubtitleIndex.findCurrentIndex(lines, 5100, -100))
        assertEquals(-1, SubtitleIndex.findCurrentIndex(lines, 7000))
        assertEquals(50L, SubtitleIndex.delayToNextChange(lines, 900, 100, 2f))
        assertEquals(100L, SubtitleIndex.delayToNextChange(lines, 1000, -50, 0.5f))
        assertEquals(1950L, SubtitleIndex.delayToNextChange(lines, 1100, 0, 2f))
        assertNull(SubtitleIndex.delayToNextChange(lines, 7000, 0, 1f))
    }

    @Test
    fun fullAudioNameIsOnlyALowerPriorityFallback() {
        val matcher = SubtitleFileNameMatcher(SettingsRepository.DEFAULT_SCAN_PATTERNS.toList())
        val primary = matcher.candidatesForAudio("track.wav")
        val all = matcher.lookupCandidates("track.wav")
        assertEquals(primary, all.take(primary.size))
        assertTrue("track.wav.vtt" in all)
        assertTrue("track.vtt" in all)
        assertEquals(all.distinct(), all)
        assertTrue(SubtitleFileNameMatcher(emptyList()).lookupCandidates("track.wav").isEmpty())
    }
}
