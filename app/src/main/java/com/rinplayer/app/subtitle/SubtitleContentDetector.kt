package com.rinplayer.app.subtitle

import com.rinplayer.app.subtitle.model.SubtitleFormat

/**
 * 根据内容嗅探字幕格式，用于扩展名不可靠的场景（如 .txt 文件内含 LRC 时间戳）。
 * 优先级：LRC 时间戳 > VTT 时间轴 > 纯文本。
 */
object SubtitleContentDetector {

    private val LRC_TIMESTAMP = Regex("""\[\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?]""")
    private val VTT_TIMING = Regex(
        """(\d{1,3}):(\d{2}):(\d{2}(?:[.,]\d{1,3})?)\s*-->\s*\d{1,3}:\d{2}:\d{2}(?:[.,]\d{1,3})?|(\d{1,2}):(\d{2}(?:[.,]\d{1,3})?)\s*-->\s*\d{1,2}:\d{2}(?:[.,]\d{1,3})?"""
    )

    /**
     * 根据内容判断格式。若无法判断，返回 fallback。
     */
    fun detect(text: String, fallback: SubtitleFormat): SubtitleFormat {
        // LRC 通常有行首时间戳 [mm:ss]
        val lrcScore = text.lineSequence()
            .take(200)
            .count { LRC_TIMESTAMP.containsMatchIn(it.trim()) }
        if (lrcScore >= 1) return SubtitleFormat.LRC

        // VTT 有 --> 时间轴
        val vttScore = text.lineSequence()
            .take(200)
            .count { VTT_TIMING.containsMatchIn(it) }
        if (vttScore >= 1) return SubtitleFormat.VTT

        return fallback
    }
}