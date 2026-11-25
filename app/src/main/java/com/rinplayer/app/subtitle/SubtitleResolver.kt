package com.rinplayer.app.subtitle

import android.content.Context
import android.net.Uri
import com.rinplayer.app.subtitle.model.SubtitleFormats
import com.rinplayer.app.subtitle.model.SubtitleLine
import com.rinplayer.app.util.DiagLog
import com.rinplayer.app.util.SafScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 字幕解析与加载器。负责：
 * - 同名字幕自动查找（按规则匹配优先级）
 * - 手动选择字幕文件
 * - 编码检测后解析
 * - TXT 两阶段：先存文本，待 duration 后 assignTimestamps
 */
class SubtitleResolver(private val context: Context) {

    /**
     * 在同目录查找匹配音频的字幕文件。返回 content uri 列表（按规则顺序，已排除重复）。
     */
    suspend fun findMatchingSubtitleUris(
        audioDirUri: Uri,
        relativeDirPath: String,
        audioFileName: String,
        patterns: List<String>
    ): List<Uri> = withContext(Dispatchers.IO) {
        val matcher = SubtitleFileNameMatcher(patterns)
        val candidates = matcher.candidatesForAudio(audioFileName)
        // 嵌套目录：定位到音频所在的子目录后再列文件；空路径即授权根目录
        val doc = SafScanner.resolveDirectory(context, audioDirUri, relativeDirPath)
        if (doc == null) {
            DiagLog.w(
                "Subtitle",
                "resolveDirectory failed root=$audioDirUri relativeDir=$relativeDirPath"
            )
            return@withContext emptyList()
        }
        val available = doc.listFiles()
            .filter { it.isFile }
            .mapNotNull { it.uri }
            .associateBy { it.lastPathSegment?.substringAfterLast('/') ?: "" }

        candidates.mapNotNull { candidate -> available[candidate] }.distinct()
    }

    /**
     * 从 content uri 加载并解析字幕。必须在 IO 线程。
     * 返回：已计时字幕（LRC/VTT）或待计时 TXT。
     */
    suspend fun loadSubtitle(uri: Uri): SubtitleContent = withContext(Dispatchers.IO) {
        val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "unknown"
        val extFormat = SubtitleFormats.fromFileName(fileName)
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw SubtitleParserException("Cannot read subtitle file: $fileName")
        val text = TextEncodingDetector.decode(bytes)
        // 按内容嗅探格式，避免 .txt 内含 LRC/VTT 时间戳时被当纯文本
        val format = SubtitleContentDetector.detect(text, extFormat)
        val parser = SubtitleParserFactory.forFormat(format)
            ?: throw SubtitleParserException("Unsupported subtitle format: $fileName")
        parser.parse(text)
    }

    /**
     * 手动选择字幕后的入口：给定显示名 + content uri 加载。
     */
    suspend fun loadSelected(uri: Uri): SubtitleContent = loadSubtitle(uri)

    /**
     * TXT 回填：音频时长就绪后分配时间戳。
     */
    fun assignTxtTimestamps(
        rawLines: List<String>,
        durationMs: Long,
        mode: TxtTimingMode,
        fixedSeconds: Float
    ): List<SubtitleLine> {
        return TxtParser.assignTimestamps(rawLines, durationMs, mode, fixedSeconds)
    }

    /** 时间偏移应用到字幕行。 */
    fun applyOffset(lines: List<SubtitleLine>, offsetMs: Long): List<SubtitleLine> =
        SubtitleTimeUtils.applyOffset(lines, SubtitleTimeUtils.clampOffset(offsetMs))
}

/** 加载结果：可能是待计时的 TXT。 */
sealed class SubtitleLoadResult {
    data class Ready(val lines: List<SubtitleLine>) : SubtitleLoadResult()
    data class PendingDuration(val rawLines: List<String>) : SubtitleLoadResult()
}

fun SubtitleContent.toLoadResult(): SubtitleLoadResult = when (this) {
    is SubtitleContent.Timed -> SubtitleLoadResult.Ready(lines)
    is SubtitleContent.PendingTimestamps -> SubtitleLoadResult.PendingDuration(rawLines)
}