package com.rinplayer.app.subtitle

import com.rinplayer.app.subtitle.model.SubtitleFormat
import com.rinplayer.app.subtitle.model.SubtitleLine

/**
 * LRC 歌词解析。支持 [mm:ss.xx] 与 [mm:ss] 两种时间戳。
 * 时间戳格式：[00:12.50] 或 [00:12]；一行可有多个时间戳（重复句）。
 */
object LrcParser : SubtitleParser {

    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")

    override fun format(): SubtitleFormat = SubtitleFormat.LRC

    override fun parse(text: String): SubtitleContent {
        val out = mutableListOf<SubtitleLine>()
        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEach

            val timestamps = mutableListOf<Long>()
            var contentStart = 0
            var match = TIMESTAMP_REGEX.find(line)
            while (match != null && match.range.first == contentStart) {
                val minutes = match.groupValues[1].toLong()
                val seconds = match.groupValues[2].toLong()
                val fraction = match.groupValues[3].let { if (it.isEmpty()) "0" else it }
                val ms = minutes * 60_000L + seconds * 1000L + fraction.toFractionMs()
                timestamps.add(ms)
                contentStart = match.range.last + 1
                match = TIMESTAMP_REGEX.find(line, contentStart)
            }

            if (timestamps.isEmpty()) {
                // 元数据行如 [ti:xxx] [ar:xxx] [offset:xxx]，跳过
                return@forEach
            }
            val textContent = line.substring(contentStart).trim()
            if (textContent.isEmpty()) return@forEach

            for (ts in timestamps) {
                out.add(SubtitleLine(text = textContent, startMs = ts, endMs = -1L))
            }
        }
        out.sortBy { it.startMs }
        assignEndTimes(out)
        return SubtitleContent.Timed(out)
    }

    private fun assignEndTimes(lines: MutableList<SubtitleLine>) {
        for (i in lines.indices) {
            val end = if (i + 1 < lines.size) lines[i + 1].startMs else lines[i].startMs + 3000L
            lines[i] = lines[i].copy(endMs = end)
        }
    }

    private fun String.toFractionMs(): Long {
        // "50" -> 500ms; "5" -> 500ms; "500" -> 500ms; 三位数按 ms 直接处理
        return when (length) {
            1 -> toLong() * 100L
            2 -> toLong() * 10L
            else -> toLong().coerceAtMost(999L)
        }
    }
}