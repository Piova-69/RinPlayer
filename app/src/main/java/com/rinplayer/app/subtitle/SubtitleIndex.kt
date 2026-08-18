package com.rinplayer.app.subtitle

import com.rinplayer.app.subtitle.model.SubtitleLine

/** 字幕时间轴查找工具（二分，O(log n)）。 */
object SubtitleIndex {

    /** 返回当前时间所在的字幕行索引；无匹配返回 -1。 */
    fun findCurrentIndex(lines: List<SubtitleLine>, positionMs: Long, offsetMs: Long = 0L): Int {
        if (lines.isEmpty()) return -1
        val pos = positionMs + offsetMs
        if (pos < lines.first().startMs) return -1
        if (pos >= lines.last().startMs) return lines.lastIndex

        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].startMs <= pos) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    /** 返回给定行的显示进度 0..1（用于逐字/进度效果）。 */
    fun lineProgress(line: SubtitleLine, positionMs: Long, offsetMs: Long = 0L): Float {
        val pos = positionMs + offsetMs
        if (line.endMs <= line.startMs) return if (pos >= line.startMs) 1f else 0f
        return ((pos - line.startMs).toFloat() / (line.endMs - line.startMs)).coerceIn(0f, 1f)
    }
}