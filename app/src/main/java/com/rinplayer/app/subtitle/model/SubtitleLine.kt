package com.rinplayer.app.subtitle.model

/**
 * 一条字幕行。startMs/endMs 为毫秒。
 * TXT 两阶段模式下，endMs 为 -1 表示尚未分配时间戳。
 */
data class SubtitleLine(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val expiresAtEnd: Boolean = false
) {
    val isTimed: Boolean get() = endMs >= 0L
}

enum class SubtitleFormat { LRC, VTT, TXT, UNKNOWN }

object SubtitleFormats {
    fun fromFileName(name: String): SubtitleFormat = when (name.substringAfterLast('.', "").lowercase()) {
        "lrc" -> SubtitleFormat.LRC
        "vtt" -> SubtitleFormat.VTT
        "txt" -> SubtitleFormat.TXT
        else -> SubtitleFormat.UNKNOWN
    }
}
