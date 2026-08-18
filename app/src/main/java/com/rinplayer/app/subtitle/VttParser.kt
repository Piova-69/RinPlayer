package com.rinplayer.app.subtitle

import com.rinplayer.app.subtitle.model.SubtitleFormat
import com.rinplayer.app.subtitle.model.SubtitleLine

/**
 * WebVTT 解析。支持：
 * - WEBVTT 头
 * - 时间轴：HH:MM:SS.mmm --> HH:MM:SS.mmm 或 MM:SS.mmm
 * - 多行块文本
 * - 样式标签剥离（<c>、<i>、<b>、<v> 等）
 */
object VttParser : SubtitleParser {

    private val TIMING_REGEX = Regex(
        """(\d{1,3}):(\d{2}):(\d{2}(?:[.,]\d{1,3})?)\s*-->\s*(\d{1,3}):(\d{2}):(\d{2}(?:[.,]\d{1,3})?)|(\d{1,2}):(\d{2}(?:[.,]\d{1,3})?)\s*-->\s*(\d{1,2}):(\d{2}(?:[.,]\d{1,3})?)"""
    )

    override fun format(): SubtitleFormat = SubtitleFormat.VTT

    override fun parse(text: String): SubtitleContent {
        val lines = text.lineSequence().toList()
        val out = mutableListOf<SubtitleLine>()

        var index = 0
        // 跳过 WEBVTT 头及注释
        while (index < lines.size) {
            val line = lines[index].trim()
            if (line.isEmpty() || line.startsWith("WEBVTT") || line.startsWith("NOTE") ||
                line.startsWith("STYLE") || line.startsWith("REGION") || line.startsWith("X-TIMESTAMP")
            ) {
                index++
                continue
            }
            break
        }

        while (index < lines.size) {
            val line = lines[index].trim()
            if (line.isEmpty()) { index++; continue }
            // 跳过序号行（纯数字或数字+点）
            if (line.matches(Regex("""\d+\.?"""))) { index++; continue }

            val timingMatch = TIMING_REGEX.find(line)
            if (timingMatch == null) {
                index++
                continue
            }
            val startMs = parseTimestamp(timingMatch, isStart = true)
            val endMs = parseTimestamp(timingMatch, isStart = false)
            index++

            // 收集文本块
            val block = mutableListOf<String>()
            while (index < lines.size) {
                val contentLine = lines[index].trim()
                if (contentLine.isEmpty()) break
                if (TIMING_REGEX.containsMatchIn(contentLine)) break
                block.add(contentLine)
                index++
            }
            val textContent = block.joinToString("\n").trim().stripVttTags()
            if (textContent.isNotEmpty()) {
                out.add(SubtitleLine(text = textContent, startMs = startMs, endMs = endMs))
            }
        }

        out.sortBy { it.startMs }
        return SubtitleContent.Timed(out)
    }

    private fun parseTimestamp(match: MatchResult, isStart: Boolean): Long {
        val g = match.groupValues
        if (g[1].isNotEmpty()) {
            // 格式1: HH:MM:SS.mmm
            val hour = if (isStart) g[1] else g[4]
            val minute = if (isStart) g[2] else g[5]
            val sec = if (isStart) g[3] else g[6]
            return hour.toLong() * 3600_000L + minute.toLong() * 60_000L + parseSeconds(sec)
        }
        // 格式2: MM:SS.mmm
        val minute = if (isStart) g[7] else g[9]
        val sec = if (isStart) g[8] else g[10]
        return minute.toLong() * 60_000L + parseSeconds(sec)
    }

    private fun parseSeconds(value: String): Long {
        val normalized = value.replace(',', '.')
        val parts = normalized.split('.')
        val whole = parts[0].toLong()
        val frac = if (parts.size > 1) parts[1] else ""
        val fracMs = when {
            frac.isEmpty() -> 0L
            else -> {
                val padded = frac.padEnd(3, '0').take(3)
                padded.toLong()
            }
        }
        return whole * 1000L + fracMs
    }

    private fun String.stripVttTags(): String {
        return this
            .replace(Regex("""<[^>]+>"""), "")
            .replace(Regex("""\{[^}]*\}"""), "")
            .trim()
    }
}