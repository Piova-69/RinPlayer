package com.rinplayer.app

import com.rinplayer.app.util.HashUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.io.ByteArrayInputStream

class HashUtilTest {

    @Test
    fun `sha256 empty input`() {
        val result = HashUtil.sha256Hex(ByteArrayInputStream(ByteArray(0)))
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            result
        )
    }

    @Test
    fun `sha256 known string`() {
        val input = "hello".toByteArray(Charsets.UTF_8)
        val result = HashUtil.sha256Hex(ByteArrayInputStream(input))
        assertEquals(
            "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
            result
        )
    }

    @Test
    fun `sha256 deterministic for same input`() {
        val a = HashUtil.sha256Hex(ByteArrayInputStream("same".toByteArray()))
        val b = HashUtil.sha256Hex(ByteArrayInputStream("same".toByteArray()))
        assertEquals(a, b)
    }

    @Test
    fun `sha256 differs for different input`() {
        val a = HashUtil.sha256Hex(ByteArrayInputStream("a".toByteArray()))
        val b = HashUtil.sha256Hex(ByteArrayInputStream("b".toByteArray()))
        assertNotEquals(a, b)
    }
}