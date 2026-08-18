package com.rinplayer.app

import com.rinplayer.app.subtitle.TextEncodingDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset

class TextEncodingDetectorTest {

    @Test
    fun `detects utf8 bom`() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            "hello".toByteArray(Charsets.UTF_8)
        val detection = TextEncodingDetector.detect(bytes)
        assertEquals("UTF-8-BOM", detection.charsetName)
    }

    @Test
    fun `detects utf16 le bom`() {
        val bytes = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) +
            "hi".toByteArray(Charsets.UTF_16LE)
        val detection = TextEncodingDetector.detect(bytes)
        assertEquals("UTF-16LE", detection.charsetName)
    }

    @Test
    fun `plain ascii falls through to utf8 or ascii`() {
        val bytes = "plain ascii text".toByteArray(Charsets.US_ASCII)
        val detection = TextEncodingDetector.detect(bytes)
        // juniversalchardet 可能返回 US-ASCII（同为有效检测），此处接受两者
        assertTrue(
            "unexpected charset: ${detection.charsetName}",
            detection.charsetName == "UTF-8" || detection.charsetName == "US-ASCII" || detection.charsetName == "ASCII"
        )
    }

    @Test
    fun `utf8 text detected`() {
        val bytes = "你好世界".toByteArray(Charsets.UTF_8)
        val detection = TextEncodingDetector.detect(bytes)
        assertEquals("UTF-8", detection.charsetName)
    }

    @Test
    fun `gbk bytes decoded without mojibake`() {
        // 用足够长的中文文本，降低短文本被误判为西文单字节的概率
        val text = "深夜的ASMR放松音频，雨声溪水声与耳语，陪你安然入睡。"
        val gbkBytes = runCatching { text.toByteArray(Charset.forName("GBK")) }.getOrNull() ?: return
        val decoded = TextEncodingDetector.decode(gbkBytes)
        assertEquals(text, decoded)
    }

    @Test
    fun `decode empty input`() {
        val decoded = TextEncodingDetector.decode(ByteArray(0))
        assertEquals("", decoded)
    }
}