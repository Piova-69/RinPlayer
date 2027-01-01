package com.rinplayer.app.subtitle

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.rinplayer.app.R
import com.rinplayer.app.data.db.entity.FolderEntity
import com.rinplayer.app.data.repository.FolderRepository
import com.rinplayer.app.subtitle.model.SubtitleFormats
import com.rinplayer.app.util.SafScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SubtitleSource(val uri: Uri, val name: String)
data class LoadedSubtitle(val source: SubtitleSource, val content: SubtitleContent)

/** 优先使用扫描阶段保存的显示名和 URI。未建索引或索引失效时，仍可按实际目录查找。 */
class SubtitleResolver(private val context: Context, private val folders: FolderRepository) {
    suspend fun findMatching(
        folder: FolderEntity,
        relativeDirPath: String,
        audioFileName: String,
        patterns: List<String>,
        useIndex: Boolean = true
    ): List<SubtitleSource> = withContext(Dispatchers.IO) {
        val candidates = SubtitleFileNameMatcher(patterns).lookupCandidates(audioFileName)
        if (candidates.isEmpty()) return@withContext emptyList()
        // 完整扫描后的空结果也有效，避免每首无字幕音频都重新枚举目录。
        val available = if (useIndex && folder.hasSubtitleIndex && candidates.all(SafScanner::indexesSubtitle)) {
            folders.indexedSubtitles(folder.id, relativeDirPath, candidates)
                .associate { it.fileName to Uri.parse(it.uri) }
        } else {
            SafScanner.filesIn(context, Uri.parse(folder.rootUri), relativeDirPath).associate { it.name to it.uri }
        }
        candidates.mapNotNull { name -> available[name]?.let { SubtitleSource(it, name) } }
    }

    suspend fun load(uri: Uri, name: String? = null): LoadedSubtitle = withContext(Dispatchers.IO) {
        val fileName = name ?: displayName(uri)
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw SubtitleParserException(context.getString(R.string.subtitle_read_error))
        val text = TextEncodingDetector.decode(bytes)
        val format = SubtitleContentDetector.detect(text, SubtitleFormats.fromFileName(fileName))
        val parser = SubtitleParserFactory.forFormat(format)
            ?: throw SubtitleParserException(context.getString(R.string.subtitle_unsupported_format))
        LoadedSubtitle(SubtitleSource(uri, fileName), parser.parse(text))
    }

    private fun displayName(uri: Uri): String {
        if (uri.scheme == "content") {
            val name = runCatching {
                context.contentResolver.query(
                    uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
                )?.use { if (it.moveToFirst()) it.getString(0) else null }
            }.getOrNull()
            if (!name.isNullOrBlank()) return name
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast('\\').orEmpty()
    }
}
