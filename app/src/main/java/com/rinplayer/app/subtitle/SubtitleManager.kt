package com.rinplayer.app.subtitle

import android.net.Uri
import com.rinplayer.app.AppContainer
import com.rinplayer.app.core.player.PlayerManager
import com.rinplayer.app.subtitle.model.SubtitleLine
import com.rinplayer.app.util.DiagLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SubtitleUiState(
    val loading: Boolean = false,
    val lines: List<SubtitleLine> = emptyList(),
    val pendingTxtLines: List<String>? = null,
    val loadedFileName: String? = null,
    val error: String? = null
)

/**
 * 字幕状态进程级单例：把字幕加载逻辑从 PlayerViewModel 提升到全局，
 * 使播放页 UI 与悬浮字幕窗（Service）共享同一份字幕状态。
 */
object SubtitleManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _subtitleState = MutableStateFlow(SubtitleUiState())
    val subtitleState: StateFlow<SubtitleUiState> = _subtitleState.asStateFlow()

    private val resolver: SubtitleResolver by lazy { SubtitleResolver(AppContainer.context) }

    private var currentSongKey: String? = null
    private var manualUri: Uri? = null

    /** 当前曲目变化时自动加载匹配字幕。由 PlayerScreen 调用。 */
    fun onSongChanged() {
        val song = PlayerManager.currentSong.value ?: return
        val key = song.uri
        if (key == currentSongKey) return
        currentSongKey = key
        manualUri = null
        _subtitleState.value = SubtitleUiState(loading = true)
        loadAuto(song)
    }

    private fun loadAuto(song: com.rinplayer.app.domain.model.AudioFile) {
        scope.launch(Dispatchers.IO) {
            val folder = AppContainer.folderRepository.getFolders().firstOrNull { it.id == song.folderId }
            if (folder == null) {
                _subtitleState.value = SubtitleUiState()
                return@launch
            }
            val patterns = AppContainer.settingsRepository.subtitleScanPatternsFlow
                .first()
                .toList()
            val uris = resolver.findMatchingSubtitleUris(
                audioDirUri = Uri.parse(folder.rootUri),
                audioFileName = song.fileName,
                patterns = patterns
            )
            if (uris.isEmpty()) {
                _subtitleState.value = SubtitleUiState()
                return@launch
            }
            loadUri(uris.first(), song.fileName)
        }
    }

    private fun loadUri(uri: Uri, fileName: String? = null) {
        DiagLog.d("Subtitle", "loadUri uri=$uri fileName=$fileName")
        scope.launch(Dispatchers.IO) {
            try {
                val result = resolver.loadSelected(uri).toLoadResult()
                DiagLog.d("Subtitle", "loadSelected ok: ${result.javaClass.simpleName}")
                when (result) {
                    is SubtitleLoadResult.Ready -> {
                        DiagLog.d("Subtitle", "Ready lines=${result.lines.size}")
                        _subtitleState.value = SubtitleUiState(
                            loading = false,
                            lines = result.lines,
                            loadedFileName = fileName ?: uri.lastPathSegment?.substringAfterLast('/')
                        )
                    }
                    is SubtitleLoadResult.PendingDuration -> {
                        DiagLog.d("Subtitle", "PendingDuration rawLines=${result.rawLines.size}")
                        _subtitleState.value = SubtitleUiState(
                            loading = false,
                            pendingTxtLines = result.rawLines,
                            loadedFileName = fileName ?: uri.lastPathSegment?.substringAfterLast('/')
                        )
                    }
                }
            } catch (e: Exception) {
                DiagLog.e("Subtitle", "loadSelected failed: ${e.message}", e)
                _subtitleState.value = SubtitleUiState(
                    loading = false,
                    error = e.message
                )
            }
        }
    }

    /** 手动选择字幕。 */
    fun loadManual(uri: Uri) {
        manualUri = uri
        _subtitleState.value = SubtitleUiState(loading = true)
        loadUri(uri, uri.lastPathSegment?.substringAfterLast('/'))
    }

    /** 音频时长就绪后为 TXT 分配时间戳。 */
    fun assignTxtTimestampsIfNeeded(durationMs: Long) {
        val pending = _subtitleState.value.pendingTxtLines ?: return
        if (durationMs <= 0) return
        scope.launch {
            val mode = when (AppContainer.settingsRepository.subtitleTxtModeFlow.first()) {
                "fixed" -> TxtTimingMode.FIXED_SECONDS
                else -> TxtTimingMode.UNIFORM
            }
            val fixedSeconds = AppContainer.settingsRepository.subtitleTxtFixedSecondsFlow.first()
            val assigned = resolver.assignTxtTimestamps(pending, durationMs, mode, fixedSeconds)
            _subtitleState.value = _subtitleState.value.copy(
                pendingTxtLines = null,
                lines = assigned
            )
        }
    }

    fun clear() {
        currentSongKey = null
        manualUri = null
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
}