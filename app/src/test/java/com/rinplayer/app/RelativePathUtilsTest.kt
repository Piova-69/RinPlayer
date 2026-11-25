package com.rinplayer.app

import com.rinplayer.app.util.RelativePathUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class RelativePathUtilsTest {

    @Test
    fun `root file has empty parent directory`() {
        assertEquals("", RelativePathUtils.parentDirOf("track.mp3"))
    }

    @Test
    fun `one level nested file`() {
        assertEquals("Album", RelativePathUtils.parentDirOf("Album/track.mp3"))
    }

    @Test
    fun `multiple level nested file`() {
        assertEquals(
            "Album/disc1/cd 2",
            RelativePathUtils.parentDirOf("Album/disc1/cd 2/track.mp3")
        )
    }

    @Test
    fun `backslashes are normalized`() {
        assertEquals("Album/disc1", RelativePathUtils.parentDirOf("Album\\disc1\\track.mp3"))
    }

    @Test
    fun `leading slash does not produce a bogus directory`() {
        assertEquals("", RelativePathUtils.parentDirOf("/track.mp3"))
    }
}
