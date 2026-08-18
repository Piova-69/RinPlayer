package com.rinplayer.app.subtitle

import com.rinplayer.app.subtitle.model.SubtitleFormat
import com.rinplayer.app.subtitle.model.SubtitleFormats
import com.rinplayer.app.subtitle.model.SubtitleLine
import java.io.InputStream

/** 解析后的字幕内容。TXT 模式下 lines 可能无时间戳，待 assignTimestamps。 */
sealed class SubtitleContent {
    data class Timed(val lines: List<SubtitleLine>) : SubtitleContent()
    data class PendingTimestamps(val rawLines: List<String>) : SubtitleContent()
}

enum class TxtTimingMode { UNIFORM, FIXED_SECONDS }

interface SubtitleParser {
    fun format(): SubtitleFormat
    fun parse(text: String): SubtitleContent
}

class SubtitleParserException(message: String, cause: Throwable? = null) : Exception(message, cause)

object SubtitleParserFactory {
    fun forFormat(format: SubtitleFormat): SubtitleParser? = when (format) {
        SubtitleFormat.LRC -> LrcParser
        SubtitleFormat.VTT -> VttParser
        SubtitleFormat.TXT -> TxtParser
        SubtitleFormat.UNKNOWN -> null
    }

    fun forFileName(fileName: String): SubtitleParser? =
        forFormat(SubtitleFormats.fromFileName(fileName))

    /** 流式解析大文件。 */
    fun parseStream(
        format: SubtitleFormat,
        stream: InputStream
    ): SubtitleContent {
        val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val parser = forFormat(format) ?: throw SubtitleParserException("Unsupported format: $format")
        return parser.parse(text)
    }
}

/** 时间偏移工具。 */
object SubtitleTimeUtils {
    const val MAX_OFFSET_MS = 10_000L
    const val OFFSET_STEP_MS = 100L

    fun clampOffset(offsetMs: Long): Long = offsetMs.coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS)

    fun applyOffset(lines: List<SubtitleLine>, offsetMs: Long): List<SubtitleLine> {
        if (offsetMs == 0L) return lines
        return lines.map {
            it.copy(startMs = (it.startMs + offsetMs).coerceAtLeast(0L), endMs = (it.endMs + offsetMs).coerceAtLeast(0L))
        }
    }
}