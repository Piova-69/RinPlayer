package com.rinplayer.app.subtitle

import com.rinplayer.app.subtitle.model.SubtitleLine

/** 字幕时间轴查找工具（二分，O(log n)）。 */
object SubtitleIndex {

    /** 返回第一个尚未开始的行号。相同时间戳选最后一行。 */
    private fun nextStart(lines: List<SubtitleLine>, position: Long): Int {
        var lo = 0
        var hi = lines.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].startMs <= position) lo = mid + 1 else hi = mid
        }
        return lo
    }

    fun findCurrentIndex(lines: List<SubtitleLine>, positionMs: Long, offsetMs: Long = 0L): Int {
        val pos = positionMs + offsetMs
        val index = nextStart(lines, pos) - 1
        val line = lines.getOrNull(index) ?: return -1
        return if (line.expiresAtEnd && pos >= line.endMs) -1 else index
    }

    /** 距离下一次显示变化的实际等待时间。VTT 处理句间空白，歌词保持到下一句。 */
    fun delayToNextChange(lines: List<SubtitleLine>, positionMs: Long, offsetMs: Long, speed: Float): Long? {
        val pos = positionMs + offsetMs
        val next = nextStart(lines, pos)
        val start = lines.getOrNull(next)?.startMs
        val end = lines.getOrNull(next - 1)?.takeIf { it.expiresAtEnd && it.endMs > pos }?.endMs
        val boundary = when {
            start == null -> end ?: return null
            end == null -> start
            else -> minOf(start, end)
        }
        return kotlin.math.ceil((boundary - pos) / speed.coerceAtLeast(0.01f).toDouble()).toLong()
    }

    /** 返回给定行的显示进度 0..1（用于逐字/进度效果）。 */
    fun lineProgress(line: SubtitleLine, positionMs: Long, offsetMs: Long = 0L): Float {
        val pos = positionMs + offsetMs
        if (line.endMs <= line.startMs) return if (pos >= line.startMs) 1f else 0f
        return ((pos - line.startMs).toFloat() / (line.endMs - line.startMs)).coerceIn(0f, 1f)
    }
}
