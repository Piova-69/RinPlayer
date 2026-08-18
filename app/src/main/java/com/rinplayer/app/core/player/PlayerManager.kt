package com.rinplayer.app.core.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.rinplayer.app.domain.model.AudioFile
import com.rinplayer.app.data.repository.PlaybackPositionRepository
import com.rinplayer.app.data.repository.SettingsRepository
import com.rinplayer.app.util.DiagLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class RepeatMode { OFF, ALL, ONE }

/**
 * 播放核心单例。参考项目 PlayerManager 模式，对外用 StateFlow 暴露状态。
 * 由 PlaybackService 创建 ExoPlayer 后注入。
 */
object PlayerManager {

    private lateinit var appContext: Context
    private var player: ExoPlayer? = null
    private var positionRepository: PlaybackPositionRepository? = null
    private var settingsRepository: SettingsRepository? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // 队列与当前曲目
    private val _queue = MutableStateFlow<List<AudioFile>>(emptyList())
    val queue: StateFlow<List<AudioFile>> = _queue.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _currentSong = MutableStateFlow<AudioFile?>(null)
    val currentSong: StateFlow<AudioFile?> = _currentSong.asStateFlow()

    // 播放状态
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.ALL)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _error = MutableStateFlow<PlaybackException?>(null)
    val error: StateFlow<PlaybackException?> = _error.asStateFlow()

    private var positionSaveJob: Job? = null
    private var skipWatchJob: Job? = null
    private var positionPollJob: Job? = null

    private var pendingQueue: List<AudioFile>? = null
    private var pendingStartIndex: Int = 0

    private val _playerReady = MutableStateFlow(false)
    val playerReady: StateFlow<Boolean> = _playerReady.asStateFlow()

    val sleepTimerManager = SleepTimerManager(scope)

    fun initialize(context: Context) {
        appContext = context.applicationContext
        positionRepository = PlaybackPositionRepository(context)
        settingsRepository = SettingsRepository(context)
    }

    /**
     * 返回（必要时创建）ExoPlayer。供 PlaybackService 使用，保证服务多次重建时
     * 不重复创建 player，避免与 UI 共享的引用被覆盖导致崩溃。
     */
    fun getOrCreatePlayer(context: Context): ExoPlayer {
        val existing = player
        if (existing != null) {
            DiagLog.d("Player", "getOrCreatePlayer returning existing")
            return existing
        }
        DiagLog.d("Player", "getOrCreatePlayer creating new ExoPlayer")
        val newPlayer = ExoPlayer.Builder(context)
            .setAudioAttributes(
                androidx.media3.common.AudioAttributes.Builder()
                    .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                    .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        attachPlayer(newPlayer)
        return newPlayer
    }

    fun attachPlayer(exoPlayer: ExoPlayer) {
        DiagLog.d("Player", "attachPlayer player=${System.identityHashCode(exoPlayer)}")
        if (player === exoPlayer) return
        player?.removeListener(playerListener)
        player = exoPlayer
        exoPlayer.addListener(playerListener)
        _playerReady.value = true
        applyPendingPlay()
    }

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            DiagLog.d("Player", "onMediaItemTransition reason=$reason idx=${player?.currentMediaItemIndex}")
            syncCurrentFromPlayer()
            handleSkipIntro()
            sleepTimerManager.onTrackEnded()
            recordPlayback()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _isBuffering.value = playbackState == Player.STATE_BUFFERING
            when (playbackState) {
                Player.STATE_BUFFERING -> DiagLog.d("Player", "state=BUFFERING")
                Player.STATE_READY -> DiagLog.d("Player", "state=READY pos=${player?.currentPosition} dur=${player?.duration}")
                Player.STATE_ENDED -> {
                    DiagLog.d("Player", "state=ENDED")
                    _isPlaying.value = false
                }
                Player.STATE_IDLE -> DiagLog.d("Player", "state=IDLE")
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            DiagLog.d("Player", "isPlaying=$isPlaying")
            _isPlaying.value = isPlaying
            if (isPlaying) {
                recordPlayback()
                startPositionSaving()
                startPositionPolling()
            } else {
                stopPositionSaving()
                stopPositionPolling()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            DiagLog.e("Player", "onPlayerError code=${error.errorCode} msg=${error.message}", error)
            _error.value = error
            _isPlaying.value = false
        }
    }

    // ---- 队列操作 ----
    fun playQueue(songs: List<AudioFile>, startIndex: Int = 0) {
        DiagLog.d("Player", "playQueue size=${songs.size} start=$startIndex playerReady=$_playerReady")
        val exo = player
        if (songs.isEmpty()) return
        applyPlaybackDefaults()
        if (exo == null) {
            pendingQueue = songs
            pendingStartIndex = startIndex
            _queue.value = songs
            _currentIndex.value = startIndex
            _currentSong.value = songs.getOrNull(startIndex)
            return
        }
        val items = songs.map { toMediaItem(it) }
        exo.setMediaItems(items, startIndex, 0L)
        _queue.value = songs
        _currentIndex.value = startIndex
        _currentSong.value = songs.getOrNull(startIndex)
        exo.prepare()
        exo.play()
        schedulePositionRestore(startIndex)
    }

    private fun applyPendingPlay() {
        val exo = player ?: return
        applyPlaybackDefaults()
        val pending = pendingQueue ?: return
        pendingQueue = null
        val items = pending.map { toMediaItem(it) }
        exo.setMediaItems(items, pendingStartIndex, 0L)
        _queue.value = pending
        exo.prepare()
        exo.play()
        schedulePositionRestore(pendingStartIndex)
    }

    fun playSong(song: AudioFile, queue: List<AudioFile>? = null) {
        val effectiveQueue = queue ?: _queue.value.ifEmpty { listOf(song) }
        val index = effectiveQueue.indexOfFirst { it.uri == song.uri }.let { if (it < 0) 0 else it }
        playQueue(effectiveQueue, index)
    }

    fun appendToQueue(songs: List<AudioFile>) {
        val exo = player ?: return
        val currentCount = exo.mediaItemCount
        exo.addMediaItems(songs.map { toMediaItem(it) })
        _queue.value = _queue.value + songs
        exo.prepare()
    }

    fun clearQueue() {
        player?.let {
            it.clearMediaItems()
            it.stop()
        }
        _queue.value = emptyList()
        _currentIndex.value = -1
        _currentSong.value = null
        _positionMs.value = 0L
        _durationMs.value = 0L
    }

    // ---- 控制 ----
    fun play() { player?.play() }
    fun pause() { player?.pause() }
    fun togglePlayPause() {
        val exo = player ?: return
        if (exo.isPlaying) exo.pause() else exo.play()
    }

    fun next() {
        val exo = player ?: return
        val queue = _queue.value
        if (queue.isEmpty()) return
        val currentIdx = _currentIndex.value
        if (_shuffleEnabled.value) {
            val idx = randomNextIndex(currentIdx)
            if (idx >= 0) {
                exo.seekTo(idx, 0L)
                exo.play()
            }
            return
        }
        var target = currentIdx + 1
        if (target >= queue.size) {
            // 到队尾：按重复模式处理
            when (_repeatMode.value) {
                RepeatMode.ONE, RepeatMode.ALL -> target = 0
                RepeatMode.OFF -> return
            }
        }
        exo.seekTo(target, 0L)
        exo.play()
    }

    fun previous() {
        val exo = player ?: return
        val queue = _queue.value
        if (queue.isEmpty()) return
        val currentIdx = _currentIndex.value
        // 播放超过 3 秒则回到开头，否则切上一首
        if (exo.currentPosition > 3000L) {
            exo.seekTo(0L)
            return
        }
        var target = currentIdx - 1
        if (target < 0) {
            when (_repeatMode.value) {
                RepeatMode.ONE, RepeatMode.ALL -> target = queue.lastIndex
                RepeatMode.OFF -> return
            }
        }
        exo.seekTo(target, 0L)
        exo.play()
    }

    fun seekTo(positionMs: Long) {
        player?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun seekForward(seconds: Int) {
        val exo = player ?: return
        exo.seekTo((exo.currentPosition + seconds * 1000L).coerceAtMost(exo.duration))
    }

    fun seekBackward(seconds: Int) {
        val exo = player ?: return
        exo.seekTo((exo.currentPosition - seconds * 1000L).coerceAtLeast(0L))
    }

    fun setRepeatMode(mode: RepeatMode) {
        _repeatMode.value = mode
        player?.repeatMode = when (mode) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
    }

    fun cycleRepeatMode() {
        setRepeatMode(
            when (_repeatMode.value) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
        )
    }

    fun setShuffle(enabled: Boolean) {
        _shuffleEnabled.value = enabled
        player?.shuffleModeEnabled = enabled
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _playbackSpeed.value = clamped
        player?.setPlaybackSpeed(clamped)
    }

    fun setVolume(volume: Float) {
        player?.volume = volume.coerceIn(0f, 1f)
    }

    // ---- 内部 ----
    private fun schedulePositionRestore(index: Int) {
        scope.launch {
            // 等媒体就绪后恢复位置
            kotlinx.coroutines.delay(300)
            restorePositionIfNeeded()
        }
    }

    private fun applyPlaybackDefaults() {        val settings = settingsRepository ?: return
        scope.launch {
            val mode = settings.defaultRepeatModeFlow.first()
            val speed = settings.defaultPlaybackSpeedFlow.first()
            setRepeatMode(
                when (mode) {
                    "repeat_off" -> RepeatMode.OFF
                    "repeat_one" -> RepeatMode.ONE
                    else -> RepeatMode.ALL
                }
            )
            setPlaybackSpeed(speed)
        }
    }

    private fun toMediaItem(song: AudioFile): MediaItem {        return MediaItem.Builder()
            .setUri(Uri.parse(song.uri))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(song.title)
                    .setArtist(song.artist.ifBlank { null })
                    .build()
            )
            .build()
    }

    private fun syncCurrentFromPlayer() {
        val exo = player ?: return
        val idx = exo.currentMediaItemIndex
        _currentIndex.value = idx
        _currentSong.value = _queue.value.getOrNull(idx)
        _durationMs.value = exo.duration
    }

    private fun randomNextIndex(current: Int): Int {
        val size = _queue.value.size
        if (size <= 1) return -1
        var idx = current
        while (idx == current) {
            idx = (0 until size).random()
        }
        return idx
    }

    private fun startPositionSaving() {
        stopPositionSaving()
        positionSaveJob = scope.launch {
            while (true) {
                delay(5000)
                saveCurrentPosition()
            }
        }
        startSkipWatch()
    }

    private fun stopPositionSaving() {
        positionSaveJob?.cancel()
        positionSaveJob = null
        stopSkipWatch()
    }

    private fun startPositionPolling() {
        stopPositionPolling()
        positionPollJob = scope.launch {
            while (true) {
                try {
                    val exo = player ?: break
                    _positionMs.value = exo.currentPosition
                    _durationMs.value = exo.duration
                } catch (e: Exception) {
                    DiagLog.e("Player", "positionPolling error", e)
                    break
                }
                delay(500)
            }
        }
    }

    private fun stopPositionPolling() {
        positionPollJob?.cancel()
        positionPollJob = null
    }

    /** 跳过片头片尾：在播放位置到达片头时长时跳到片头之后；接近片尾时自动跳下一首。 */
    private fun startSkipWatch() {
        stopSkipWatch()
        val settings = settingsRepository ?: return
        skipWatchJob = scope.launch {
            // 读取一次片头/片尾设置（避免每次循环读取 DataStore）
            val skipIntroMs = try { settings.skipIntroMsFlow.first() } catch (e: Exception) { DiagLog.e("Player", "read skipIntro", e); 0L }
            val skipOutroMs = try { settings.skipOutroMsFlow.first() } catch (e: Exception) { DiagLog.e("Player", "read skipOutro", e); 0L }
            while (true) {
                delay(1000)
                try {
                    val exo = player ?: continue
                    if (!exo.isPlaying) continue
                    val duration = exo.duration
                    if (duration <= 0) continue
                    val pos = exo.currentPosition
                    if (skipIntroMs > 0 && pos < skipIntroMs && pos > 0) {
                        exo.seekTo(skipIntroMs)
                        continue
                    }
                    if (skipOutroMs > 0 && pos >= duration - skipOutroMs) {
                        next()
                        continue
                    }
                } catch (e: Exception) {
                    DiagLog.e("Player", "skipWatch error", e)
                }
            }
        }
    }

    private fun stopSkipWatch() {
        skipWatchJob?.cancel()
        skipWatchJob = null
    }

    private fun handleSkipIntro() {
        val settings = settingsRepository ?: return
        scope.launch {
            val skipIntroMs = settings.skipIntroMsFlow.first()
            if (skipIntroMs > 0) {
                player?.seekTo(skipIntroMs)
            }
        }
    }

    private fun saveCurrentPosition() {
        val song = _currentSong.value ?: return
        val pos = player?.currentPosition ?: return
        if (pos <= 0L) return
        scope.launch(Dispatchers.IO) {
            try {
                positionRepository?.savePosition(song.uri, pos)
            } catch (_: Exception) {
            }
        }
    }

    fun savePositionNow() {
        saveCurrentPosition()
    }

    /** 恢复上次播放位置（仅当开启了记忆位置）。 */
    suspend fun restorePositionIfNeeded(): Long? {
        val song = _currentSong.value ?: return null
        val repo = positionRepository ?: return null
        val settings = settingsRepository ?: return null
        val remember = settings.rememberPositionFlow.first()
        if (!remember) return null
        val saved = repo.getPosition(song.uri) ?: return null
        val duration = _durationMs.value
        if (duration > 0 && saved >= duration) return null
        player?.seekTo(saved)
        return saved
    }

    fun clearPosition(songUri: String) {
        scope.launch(Dispatchers.IO) {
            positionRepository?.clearPosition(songUri)
        }
    }

    fun hasItems(): Boolean = _queue.value.isNotEmpty()

    /** 记录最近播放与"继续播放"信息。 */
    fun recordPlayback() {
        val song = _currentSong.value ?: return
        val exo = player ?: return
        val pos = exo.currentPosition
        val duration = exo.duration
        scope.launch(Dispatchers.IO) {
            runCatching {
                com.rinplayer.app.AppContainer.recentRepository.addRecent(
                    com.rinplayer.app.domain.model.RecentSong(
                        uri = song.uri,
                        folderId = song.folderId,
                        relativePath = song.relativePath,
                        fileName = song.fileName,
                        fileHash = song.fileHash,
                        playedAt = System.currentTimeMillis()
                    )
                )
                com.rinplayer.app.AppContainer.settingsRepository.setLastPlayed(song.uri, pos, duration)
            }
        }
    }
}