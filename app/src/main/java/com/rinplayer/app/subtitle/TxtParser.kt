package com.rinplayer.app.subtitle

import com.rinplayer.app.subtitle.model.SubtitleFormat
import com.rinplayer.app.subtitle.model.SubtitleLine

/**
 * 纯文本字幕（两阶段时序，指令 #2）。
 * 阶段一 parse()：只按行分割文本，不分配时间戳。
 * 阶段二 assignTimestamps(duration)：待 ExoPlayer 获取音频时长后回填。
 */
object TxtParser : SubtitleParser {

    override fun format(): SubtitleFormat = SubtitleFormat.TXT

    override fun parse(text: String): SubtitleContent {
        val lines = text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        return SubtitleContent.PendingTimestamps(lines)
    }

    /**
     * 为原始行分配时间戳。
     * @param durationMs 音频总时长；UNIFORM 模式需要
     * @param mode UNIFORM=按总时长均分；FIXED_SECONDS=每行固定秒数
     * @param fixedSeconds FIXED_SECONDS 模式下每行秒数
     */
    fun assignTimestamps(
        rawLines: List<String>,
        durationMs: Long,
        mode: TxtTimingMode,
        fixedSeconds: Float = 5f
    ): List<SubtitleLine> {
        if (rawLines.isEmpty()) return emptyList()
        return when (mode) {
            TxtTimingMode.UNIFORM -> assignUniform(rawLines, durationMs)
            TxtTimingMode.FIXED_SECONDS -> assignFixed(rawLines, fixedSeconds)
        }
    }

    private fun assignUniform(rawLines: List<String>, durationMs: Long): List<SubtitleLine> {
        val n = rawLines.size
        if (durationMs <= 0L) return assignFixed(rawLines, 5f)
        val step = durationMs / n
        return rawLines.mapIndexed { index, line ->
            val start = step * index
            val end = if (index + 1 < n) step * (index + 1) else durationMs
            SubtitleLine(text = line, startMs = start, endMs = end)
        }
    }

    private fun assignFixed(rawLines: List<String>, seconds: Float): List<SubtitleLine> {
        val perLineMs = (seconds * 1000).toLong().coerceAtLeast(500L)
        return rawLines.mapIndexed { index, line ->
            SubtitleLine(
                text = line,
                startMs = perLineMs * index,
                endMs = perLineMs * (index + 1)
            )
        }
    }
}