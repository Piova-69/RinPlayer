package com.rinplayer.app

import com.rinplayer.app.util.AudioFormats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioFormatsTest {

    @Test
    fun `common audio extensions recognized`() {
        listOf("song.mp3", "a.wav", "b.FLAC", "c.m4a", "d.ogg", "e.aac", "f.opus").forEach {
            assertTrue(it, AudioFormats.isAudioExtension(it))
        }
    }

    @Test
    fun `non audio extensions rejected`() {
        listOf("song.txt", "a.jpg", "b.png", "c.lrc", "d.vtt").forEach {
            assertFalse(it, AudioFormats.isAudioExtension(it))
        }
    }

    @Test
    fun `audio mime types recognized`() {
        listOf("audio/mpeg", "audio/flac", "audio/ogg", "audio/mp4", "audio/x-wav", "audio/m4a").forEach {
            assertTrue(it, AudioFormats.isAudioMimeType(it))
        }
    }

    @Test
    fun `extension extraction`() {
        assertEquals("mp3", AudioFormats.extensionOf("song.mp3"))
        assertEquals("flac", AudioFormats.extensionOf("a.FLAC"))
        assertEquals("", AudioFormats.extensionOf("noext"))
    }
}