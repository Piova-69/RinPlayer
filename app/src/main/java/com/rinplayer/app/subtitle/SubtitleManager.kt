package com.rinplayer.app.subtitle

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.rinplayer.app.data.repository.FolderRepository
import com.rinplayer.app.data.repository.SettingsRepository
import com.rinplayer.app.data.repository.SubtitleSelectionStore
import com.rinplayer.app.R
import com.rinplayer.app.core.player.PlayerManager
import com.rinplayer.app.data.repository.SubtitleSelection
import com.rinplayer.app.domain.model.AudioFile
import com.rinplayer.app.subtitle.model.SubtitleLine
import com.rinplayer.app.util.DiagLog
import com.rinplayer.app.util.RelativePathUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SubtitleUiState(
    val loading: Boolean = false,
    val lines: List<SubtitleLine> = emptyList(),
    val currentIndex: Int = -1,
    val waitingForDuration: Boolean = false,
    val loadedFileName: String? = null,
    val error: String? = null,
    val isManual: Boolean = false
) {
    val currentText: String? get() = lines.getOrNull(currentIndex)?.text
}

/** 程序启动时绑定一次。全屏页和悬浮窗只消费结果，无须维持播放页的生命周期。 */
class SubtitleManager(
    private val context: Context,
    private val settings: SettingsRepository,
    private val selections: SubtitleSelectionStore,
    private val folders: FolderRepository,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
) {
    private val state = MutableStateFlow(SubtitleUiState())
    val subtitleState = state.asStateFlow()
    private val resolver = SubtitleResolver(context, folders)

    private var observers: Job? = null
    private var loadJob: Job? = null
    private var timingJob: Job? = null
    private val manualJobs = mutableMapOf<String, Job>()
    private var request = 0L

    fun start() {
        if (observers?.isActive == true) return
        observers = scope.launch {
            launch {
                PlayerManager.currentSong.collect { song ->
                    val ticket = beginRequest(SubtitleUiState(loading = song != null))
                    if (song != null) loadAutomatic(song, ticket, restoreManual = true)
                }
            }
            launch {
                combine(
                    state.map { it.lines }.distinctUntilChanged { old, new -> old === new },
                    PlayerManager.positionMs, PlayerManager.isPlaying, PlayerManager.playbackSpeed,
                    settings.subtitleDefaultOffsetMsFlow.distinctUntilChanged()
                ) { lines, _, playing, speed, offset ->
                    Clock(lines, playing, speed, offset)
                }.collectLatest { clock ->
                    // 轮询只校正进度。两次轮询之间按字幕边界、偏移和实际倍速唤醒。
                    while (state.value.lines === clock.lines && clock.lines.isNotEmpty()) {
                        val position = PlayerManager.livePositionMs()
                        val index = SubtitleIndex.findCurrentIndex(clock.lines, position, clock.offset)
                        if (state.value.currentIndex != index) state.value = state.value.copy(currentIndex = index)
                        if (!clock.playing) break
                        val wait = SubtitleIndex.delayToNextChange(clock.lines, position, clock.offset, clock.speed)
                            ?: break
                        delay(wait.coerceAtLeast(8L))
                    }
                }
            }
        }
    }

    private data class Clock(
        val lines: List<SubtitleLine>, val playing: Boolean, val speed: Float, val offset: Long
    )

    private fun beginRequest(initial: SubtitleUiState): Long {
        loadJob?.cancel()
        timingJob?.cancel()
        state.value = initial
        return ++request
    }

    private fun current(song: AudioFile, ticket: Long) =
        ticket == request && PlayerManager.currentSong.value?.uri == song.uri

    private fun loadAutomatic(song: AudioFile, ticket: Long, restoreManual: Boolean) {
        loadJob = scope.launch {
            var manual = false
            try {
                // 返回刚刚选过字幕的曲目时，等待该曲目的保存完成。
                manualJobs[song.uri]?.join()
                val saved = if (restoreManual) {
                    attempt { selections.find(song.uri, song.folderId, song.relativePath) }
                } else null
                manual = saved != null
                val loaded = saved?.let {
                    attempt { resolver.load(Uri.parse(it.subtitleUri), it.subtitleFileName) }
                } ?: autoMatch(song)
                if (!current(song, ticket)) return@launch
                if (loaded == null) state.value = SubtitleUiState(isManual = manual)
                else present(song, ticket, loaded, manual)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onFailure(song, ticket, manual, e)
            }
        }
    }

    private suspend fun autoMatch(song: AudioFile): LoadedSubtitle? {
        val folder = folders.getFolder(song.folderId) ?: return null
        val directory = RelativePathUtils.parentDirOf(song.relativePath)
        val patterns = settings.subtitleScanPatternsFlow.first().toList()
        val matches = resolver.findMatching(folder, directory, song.fileName, patterns)
        if (matches.isEmpty()) return null
        for (source in matches) {
            attempt { resolver.load(source.uri, source.name) }?.let { return it }
        }
        // 记录还在但文件无法打开，尝试重新定位已更换 URI 的同名字幕。
        if (folder.hasSubtitleIndex) {
            val fresh = resolver.findMatching(folder, directory, song.fileName, patterns, useIndex = false)
            for (source in fresh) {
                if (source !in matches) attempt { resolver.load(source.uri, source.name) }?.let { return it }
            }
        }
        throw SubtitleParserException(context.getString(R.string.subtitle_read_error))
    }

    fun onFolderScanned(folderId: Long) {
        val song = PlayerManager.currentSong.value ?: return
        if (song.folderId != folderId || state.value.isManual) return
        val ticket = beginRequest(SubtitleUiState(loading = true))
        loadAutomatic(song, ticket, restoreManual = true)
    }

    fun loadManual(uri: Uri) {
        val song = PlayerManager.currentSong.value ?: return
        val hadManual = state.value.isManual
        val ticket = beginRequest(SubtitleUiState(loading = true, isManual = true))
        manualJobs.remove(song.uri)?.cancel()
        // 用户选定的文件应随原曲目保存，切到别的歌时不得发布旧结果。
        val job = scope.launch {
            try {
                val loaded = resolver.load(uri)
                attempt {
                    context.contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                selections.save(SubtitleSelection(
                    audioUri = song.uri, folderId = song.folderId, relativePath = song.relativePath,
                    audioFileName = song.fileName, subtitleUri = uri.toString(),
                    subtitleFileName = loaded.source.name, updatedAt = System.currentTimeMillis()
                ))
                if (current(song, ticket)) present(song, ticket, loaded, manual = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onFailure(song, ticket, hadManual, e)
            }
        }
        trackWrite(song.uri, job)
    }

    fun clearManualSelection() {
        val song = PlayerManager.currentSong.value ?: return
        val ticket = beginRequest(SubtitleUiState(loading = true))
        manualJobs.remove(song.uri)?.cancel()
        val job = scope.launch {
            try {
                selections.remove(song.uri, song.folderId, song.relativePath)
                if (current(song, ticket)) loadAutomatic(song, ticket, restoreManual = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onFailure(song, ticket, true, e)
            }
        }
        trackWrite(song.uri, job)
    }

    private fun trackWrite(uri: String, job: Job) {
        manualJobs[uri] = job
        job.invokeOnCompletion { if (manualJobs[uri] === job) manualJobs.remove(uri) }
    }

    private data class Timing(val duration: Long, val mode: TxtTimingMode, val seconds: Float)

    private fun present(song: AudioFile, ticket: Long, loaded: LoadedSubtitle, manual: Boolean) {
        val base = SubtitleUiState(loadedFileName = loaded.source.name, isManual = manual)
        when (val content = loaded.content) {
            is SubtitleContent.Timed -> state.value = base.copy(lines = content.lines)
            is SubtitleContent.PendingTimestamps -> {
                // 每一份 TXT 自己观察时长和设置。两者谁先到、连续两首同长，都能分配时间戳。
                timingJob = scope.launch {
                    combine(PlayerManager.durationMs, settings.subtitleTxtModeFlow,
                        settings.subtitleTxtFixedSecondsFlow) { duration, mode, seconds ->
                        if (mode == "fixed") Timing(0, TxtTimingMode.FIXED_SECONDS, seconds)
                        else Timing(duration, TxtTimingMode.UNIFORM, 0f)
                    }.distinctUntilChanged().collectLatest { timing ->
                        if (!current(song, ticket)) return@collectLatest
                        if (timing.mode == TxtTimingMode.UNIFORM && timing.duration <= 0) {
                            state.value = base.copy(waitingForDuration = true)
                        } else {
                            val lines = withContext(Dispatchers.Default) {
                                TxtParser.assignTimestamps(content.rawLines, timing.duration, timing.mode, timing.seconds)
                            }
                            if (current(song, ticket)) state.value = base.copy(lines = lines)
                        }
                    }
                }
            }
        }
    }

    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        DiagLog.w("Subtitle", "Fallback: ${e.javaClass.simpleName}")
        null
    }

    private fun onFailure(song: AudioFile, ticket: Long, manual: Boolean, e: Exception) {
        DiagLog.e("Subtitle", "Load failed", e)
        if (current(song, ticket)) state.value = SubtitleUiState(
            isManual = manual, error = context.getString(R.string.player_subtitle_failed)
        )
    }
}
