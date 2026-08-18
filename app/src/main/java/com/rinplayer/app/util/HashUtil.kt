package com.rinplayer.app.util

import java.io.InputStream
import java.security.MessageDigest

object HashUtil {

    fun sha256Hex(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().toHex()
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(bytes)
        return digest.digest().toHex()
    }

    private fun ByteArray.toHex(): String {
        val sb = StringBuilder(size * 2)
        for (b in this) {
            sb.append("0123456789abcdef"[(b.toInt() shr 4) and 0x0F])
            sb.append("0123456789abcdef"[b.toInt() and 0x0F])
        }
        return sb.toString()
    }
}