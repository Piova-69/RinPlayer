package com.rinplayer.app.subtitle

import android.content.Intent
import android.net.Uri
import com.rinplayer.app.AppContainer
import com.rinplayer.app.core.player.PlayerManager
import com.rinplayer.app.data.repository.SubtitleSelection
import com.rinplayer.app.data.repository.SubtitleSelectionStore
import com.rinplayer.app.domain.model.AudioFile
import com.rinplayer.app.subtitle.model.SubtitleLine
import com.rinplayer.app.util.DiagLog
import com.rinplayer.app.util.RelativePathUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class SubtitleUiState(
    val loading: Boolean = false,
    val lines: List<SubtitleLine> = emptyList(),
    val pendingTxtLines: List<String>? = null,
    val loadedFileName: String? = null,
    val error: String? = null,
    /** 当前曲目是否配置了手动指定的字幕（即使本次加载失败回退到自动匹配）。 */
    val isManual: Boolean = false
)

/**
 * 字幕状态进程级单例：把字幕加载逻辑从 PlayerViewModel 提升到全局，
 * 使播放页 UI 与悬浮字幕窗（Service）共享同一份字幕状态。
 *
 * 加载优先级：手动绑定（持久化）> 同名自动匹配（音频所在子目录）。
 */
object SubtitleManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _subtitleState = MutableStateFlow(SubtitleUiState())
    val subtitleState: StateFlow<SubtitleUiState> = _subtitleState.asStateFlow()

    private val resolver: SubtitleResolver by lazy { SubtitleResolver(AppContainer.context) }
    private val selectionStore: SubtitleSelectionStore
        get() = AppContainer.subtitleSelectionStore

    private var currentSongKey: String? = null

    /** 每次加载请求递增；用于丢弃被新请求（如手动选择）取代的旧结果。 */
    private var loadToken = 0

    /** 当前曲目变化时自动加载匹配字幕（手动绑定优先）。由 PlayerScreen 调用。 */
    fun onSongChanged() {
        val song = PlayerManager.currentSong.value ?: return
        val key = song.uri
        if (key == currentSongKey) return
        currentSongKey = key
        val token = ++loadToken
        _subtitleState.value = SubtitleUiState(loading = true)

        scope.launch {
            val saved = readSavedSelection(song)
            if (!isActive(key, token)) return@launch
            if (saved == null) {
                loadAutoInternal(song, key, keepManual = false, token = token)
            } else {
                loadRestoredManual(song, saved, key, token)
            }
        }
    }

    /** 已记住的手动字幕：加载失败时回退自动匹配，并保留绑定。 */
    private suspend fun loadRestoredManual(
        song: AudioFile,
        saved: SubtitleSelection,
        songKey: String,
        token: Int
    ) {
        val uri = Uri.parse(saved.subtitleUri)
        _subtitleState.value = SubtitleUiState(loading = true, isManual = true)
        try {
            val result = resolver.loadSelected(uri).toLoadResult()
            if (!isActive(songKey, token)) return
            _subtitleState.value = stateFromResult(
                result = result,
                fileName = saved.subtitleFileName ?: subtitleFileNameOf(uri),
                isManual = true
            )
            DiagLog.d("Subtitle", "restored manual subtitle uri=$uri")
        } catch (e: Exception) {
            DiagLog.w("Subtitle", "restored manual subtitle failed, fallback to auto: ${e.message}")
            if (!isActive(songKey, token)) return
            _subtitleState.value = SubtitleUiState(loading = true, isManual = true)
            loadAutoInternal(song, songKey, keepManual = true, token = token)
        }
    }

    private suspend fun loadAutoInternal(
        song: AudioFile,
        songKey: String,
        keepManual: Boolean,
        token: Int
    ) {
        try {
            val folder = AppContainer.folderRepository.getFolders()
                .firstOrNull { it.id == song.folderId }
            if (folder == null) {
                updateStateIfActive(songKey, token, SubtitleUiState(isManual = keepManual))
                return
            }
            val patterns = AppContainer.settingsRepository.subtitleScanPatternsFlow
                .first()
                .toList()
            val uris = resolver.findMatchingSubtitleUris(
                audioDirUri = Uri.parse(folder.rootUri),
                relativeDirPath = RelativePathUtils.parentDirOf(song.relativePath),
                audioFileName = song.fileName,
                patterns = patterns
            )
            if (!isActive(songKey, token)) return
            if (uris.isEmpty()) {
                DiagLog.d(
                    "Subtitle",
                    "no matched subtitle for ${song.fileName} (relativePath=${song.relativePath})"
                )
                updateStateIfActive(songKey, token, SubtitleUiState(isManual = keepManual))
                return
            }
            val uri = uris.first()
            val result = resolver.loadSelected(uri).toLoadResult()
            if (!isActive(songKey, token)) return
            _subtitleState.value = stateFromResult(
                result = result,
                fileName = subtitleFileNameOf(uri),
                isManual = keepManual
            )
        } catch (e: Exception) {
            DiagLog.e("Subtitle", "auto subtitle load failed: ${e.message}", e)
            updateStateIfActive(
                songKey,
                token,
                SubtitleUiState(loading = false, error = e.message, isManual = keepManual)
            )
        }
    }

    private fun stateFromResult(
        result: SubtitleLoadResult,
        fileName: String?,
        isManual: Boolean
    ): SubtitleUiState = when (result) {
        is SubtitleLoadResult.Ready -> SubtitleUiState(
            loading = false,
            lines = result.lines,
            loadedFileName = fileName,
            isManual = isManual
        )
        is SubtitleLoadResult.PendingDuration -> SubtitleUiState(
            loading = false,
            pendingTxtLines = result.rawLines,
            loadedFileName = fileName,
            isManual = isManual
        )
    }

    private suspend fun readSavedSelection(song: AudioFile): SubtitleSelection? =
        runCatching {
            selectionStore.find(song.uri, song.folderId, song.relativePath)
        }.onFailure {
            DiagLog.e("Subtitle", "read manual selection failed", it)
        }.getOrNull()

    /** 手动选择字幕：持久化读取权限，解析成功后记住该绑定。 */
    fun loadManual(uri: Uri) {
        val song = PlayerManager.currentSong.value ?: return
        val key = song.uri
        if (key != currentSongKey) currentSongKey = key
        val token = ++loadToken
        val hadManual = _subtitleState.value.isManual
        persistReadPermission(uri)
        _subtitleState.value = SubtitleUiState(loading = true, isManual = true)

        scope.launch {
            val fileName = subtitleFileNameOf(uri)
            try {
                val result = resolver.loadSelected(uri).toLoadResult()
                // 即使期间切换了歌曲，也把选择记忆下来（针对手动选择时的曲目）
                persistSelection(song, uri, fileName)
                if (!isActive(key, token)) return@launch
                _subtitleState.value = stateFromResult(result, fileName, isManual = true)
                DiagLog.d("Subtitle", "manual subtitle saved uri=$uri")
            } catch (e: Exception) {
                DiagLog.e("Subtitle", "manual subtitle load failed: ${e.message}", e)
                if (!isActive(key, token)) return@launch
                _subtitleState.value = SubtitleUiState(
                    loading = false,
                    error = e.message,
                    isManual = hadManual
                )
            }
        }
    }

    private fun persistReadPermission(uri: Uri) {
        runCatching {
            AppContainer.context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }.onFailure {
            DiagLog.w("Subtitle", "takePersistableUriPermission failed: ${it.message}")
        }
    }

    private suspend fun persistSelection(song: AudioFile, subtitleUri: Uri, fileName: String?) {
        runCatching {
            selectionStore.save(
                SubtitleSelection(
                    audioUri = song.uri,
                    folderId = song.folderId,
                    relativePath = song.relativePath,
                    audioFileName = song.fileName,
                    subtitleUri = subtitleUri.toString(),
                    subtitleFileName = fileName,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }.onFailure {
            DiagLog.w("Subtitle", "save manual subtitle failed: ${it.message}")
        }
    }

    /** 清除当前曲目的手动字幕，恢复自动匹配。 */
    fun clearManualSelection() {
        val song = PlayerManager.currentSong.value ?: return
        val key = song.uri
        val token = ++loadToken
        scope.launch {
            runCatching { selectionStore.remove(song.uri) }
                .onFailure { DiagLog.w("Subtitle", "remove manual subtitle failed: ${it.message}") }
            if (!isActive(key, token)) return@launch
            DiagLog.d("Subtitle", "manual subtitle cleared, back to auto")
            _subtitleState.value = SubtitleUiState(loading = true)
            loadAutoInternal(song, key, keepManual = false, token = token)
        }
    }

    /** 音频时长就绪后为 TXT 分配时间戳。 */
    fun assignTxtTimestampsIfNeeded(durationMs: Long) {
        val pending = _subtitleState.value.pendingTxtLines ?: return
        val key = currentSongKey ?: return
        if (durationMs <= 0) return
        scope.launch {
            val mode = when (AppContainer.settingsRepository.subtitleTxtModeFlow.first()) {
                "fixed" -> TxtTimingMode.FIXED_SECONDS
                else -> TxtTimingMode.UNIFORM
            }
            val fixedSeconds = AppContainer.settingsRepository.subtitleTxtFixedSecondsFlow.first()
            val assigned = resolver.assignTxtTimestamps(pending, durationMs, mode, fixedSeconds)
            if (currentSongKey != key) return@launch
            _subtitleState.value = _subtitleState.value.copy(
                pendingTxtLines = null,
                lines = assigned
            )
        }
    }

    fun clear() {
        currentSongKey = null
        _subtitleState.value = SubtitleUiState()
    }

    /** 计算当前播放位置应显示的字幕文本；无匹配返回 null。 */
    fun currentLineText(positionMs: Long, offsetMs: Long = 0L): String? {
        val lines = _subtitleState.value.lines
        if (lines.isEmpty()) return null
        val idx = SubtitleIndex.findCurrentIndex(lines, positionMs, offsetMs)
        if (idx !in lines.indices) return null
        return lines[idx].text
    }

    private fun isActive(key: String, token: Int): Boolean =
        currentSongKey == key && loadToken == token

    private fun updateStateIfActive(key: String, token: Int, state: SubtitleUiState) {
        if (isActive(key, token)) _subtitleState.value = state
    }

    private fun subtitleFileNameOf(uri: Uri): String? =
        uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
}
