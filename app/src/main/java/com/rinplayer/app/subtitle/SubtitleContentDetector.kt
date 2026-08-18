package com.rinplayer.app.subtitle

import com.rinplayer.app.subtitle.model.SubtitleFormat

/**
 * 根据内容嗅探字幕格式，用于扩展名不可靠的场景（如 .txt 文件内含 LRC/VTT 时间戳）。
 * 优先级：LRC 时间戳 > VTT 时间轴 > 纯文本。
 */
object SubtitleContentDetector {

    private val LRC_TIMESTAMP = Regex("""\[\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?]""")
    // VTT 判定：出现 "-->" 时间轴即可（格式宽松，兼容带 BOM/注释/前导空白）
    private val VTT_ARROW = Regex("""-->""")

    /**
     * 根据内容判断格式。若无法判断，返回 fallback。
     */
    fun detect(text: String, fallback: SubtitleFormat): SubtitleFormat {
        val firstLines = text.lineSequence()
            .take(300)
            .map { it.trim() }
            .toList()

        // LRC：行首有 [mm:ss.xx] 时间戳（且不是 VTT 的 --> 时间轴）
        val lrcCount = firstLines.count { LRC_TIMESTAMP.containsMatchIn(it) }
        if (lrcCount >= 1 && !firstLines.any { VTT_ARROW.containsMatchIn(it) }) {
            return SubtitleFormat.LRC
        }

        // VTT：出现 --> 时间轴
        if (firstLines.any { VTT_ARROW.containsMatchIn(it) }) {
            return SubtitleFormat.VTT
        }

        // 无任何时间信息 → 纯文本
        return fallback
    }
}