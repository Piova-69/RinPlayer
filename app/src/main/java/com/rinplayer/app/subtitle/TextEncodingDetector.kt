package com.rinplayer.app.subtitle

import org.mozilla.universalchardet.UniversalDetector
import java.nio.charset.Charset

/**
 * 字幕编码检测。
 * 优先级：juniversalchardet → BOM → UTF-8 → GB18030 → GBK；全部失败默认 UTF-8。
 */
object TextEncodingDetector {

    private val UTF8 = Charset.forName("UTF-8")
    private val UTF16BE = Charset.forName("UTF-16BE")
    private val UTF16LE = Charset.forName("UTF-16LE")
    private val GB18030: Charset? = runCatching { Charset.forName("GB18030") }.getOrNull()
    private val GBK: Charset? = runCatching { Charset.forName("GBK") }.getOrNull()

    data class Detection(val charsetName: String, val charset: Charset)

    fun detect(bytes: ByteArray): Detection {
        // 1. BOM
        detectBom(bytes)?.let { return it }

        // 2. juniversalchardet（优先）。对含高位字节却被判为西文单字节编码的短文本，
        //    视为不可信并继续回退，避免中文歌词被按 ASCII/CP125x 解码产生乱码。
        universalDetect(bytes)?.let { detection ->
            val highBytesPresent = bytes.any { (it.toInt() and 0xFF) > 0x7F }
            if (!highBytesPresent || !isWesternSingleByte(detection.charsetName)) {
                return detection
            }
        }

        // 3. 严格 UTF-8
        if (isStrictUtf8(bytes)) return Detection("UTF-8", UTF8)

        // 4. GB18030
        GB18030?.let { charset ->
            if (canDecode(bytes, charset)) return Detection("GB18030", charset)
        }

        // 5. GBK
        GBK?.let { charset ->
            if (canDecode(bytes, charset)) return Detection("GBK", charset)
        }

        // 6. 默认 UTF-8
        return Detection("UTF-8", UTF8)
    }

    fun decode(bytes: ByteArray): String =
        detect(bytes).charset.decode(java.nio.ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")

    private fun detectBom(bytes: ByteArray): Detection? {
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) {
            return Detection("UTF-8-BOM", UTF8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return Detection("UTF-16BE", UTF16BE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return Detection("UTF-16LE", UTF16LE)
        }
        return null
    }

    private fun universalDetect(bytes: ByteArray): Detection? {
        return try {
            val detector = UniversalDetector(null)
            detector.handleData(bytes, 0, bytes.size)
            detector.dataEnd()
            val encoding = detector.detectedCharset
            detector.reset()
            if (encoding.isNullOrBlank()) {
                null
            } else {
                val charset = runCatching { Charset.forName(encoding) }.getOrNull()
                charset?.let { Detection(encoding, it) }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun isWesternSingleByte(charsetName: String): Boolean {
        val upper = charsetName.uppercase()
        return upper == "ASCII" ||
            upper == "US-ASCII" ||
            upper.startsWith("ISO-8859") ||
            upper.startsWith("WINDOWS-125") ||
            upper.startsWith("CP125") ||
            upper.startsWith("IBM437") ||
            upper.startsWith("MAC") ||
            upper == "X-MAC-ROMAN"
    }

    private fun isStrictUtf8(bytes: ByteArray): Boolean {
        return try {
            UTF8.newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                .decode(java.nio.ByteBuffer.wrap(bytes))
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun canDecode(bytes: ByteArray, charset: Charset): Boolean {
        return try {
            charset.newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                .decode(java.nio.ByteBuffer.wrap(bytes))
            true
        } catch (_: Exception) {
            false
        }
    }

    /** 读取字节（大文件可用首 1MB 采样做检测，实际解码用同一编码）。 */
    fun readBytesWithDetection(input: java.io.InputStream): Pair<String, ByteArray> {
        val bytes = input.use { it.readBytes() }
        return detect(bytes).charsetName to bytes
    }

    fun decodeStream(input: java.io.InputStream): String {
        val bytes = input.use { it.readBytes() }
        return decode(bytes)
    }
}
