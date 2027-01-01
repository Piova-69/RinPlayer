package com.rinplayer.app.core.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Timeline
import com.rinplayer.app.AppContainer
import com.rinplayer.app.domain.model.RecentSong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

    private val historyLock = Mutex()
    private var startPositionJob: Job? = null
    private var defaultsJob: Job? = null
    private var positionPollJob: Job? = null

    private var pendingQueue: List<AudioFile>? = null
    private var pendingStartIndex: Int = 0

    private val _playerReady = MutableStateFlow(false)
    val playerReady: StateFlow<Boolean> = _playerReady.asStateFlow()

    val sleepTimerManager = SleepTimerManager(scope, ::pause, ::applyTimerMode)

    fun initialize(context: Context) {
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
        if (player != null) detachPlayer()
        player = exoPlayer
        exoPlayer.addListener(playerListener)
        _playerReady.value = true
        applyTimerMode(sleepTimerManager.timerState.value.run { mode.takeIf { isActive } })
        pendingQueue?.let { songs ->
            pendingQueue = null
            startQueue(exoPlayer, songs, pendingStartIndex)
        }
    }

    internal fun detachPlayer() {
        player?.removeListener(playerListener)
        player = null
        positionPollJob?.cancel()
        startPositionJob?.cancel()
        defaultsJob?.cancel()
        _playerReady.value = false
        _isPlaying.value = false
        _isBuffering.value = false
    }

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val exo = player ?: return
            val previous = _currentSong.value
            val natural = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
            startPositionJob?.cancel()
            val index = exo.currentMediaItemIndex
            val song = if (mediaItem != null) _queue.value.getOrNull(index) else null
            selectSong(song, index)
            if (song == null) return
            publishPosition()
            if (natural) {
                previous?.let { writePosition(it, 0L) }
                sleepTimerManager.onTrackEnded(queueEnded = false)
            }
            // 替换整个列表时由 startQueue 统一处理初始位置。
            if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) {
                startAtSavedOrIntro(song, restore = false)
            }
            recordPlayback()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                startPositionJob?.cancel()
                if (newPosition.mediaItemIndex != oldPosition.mediaItemIndex) {
                    _queue.value.getOrNull(oldPosition.mediaItemIndex)?.let { writePosition(it, oldPosition.positionMs) }
                }
            }
            publishPosition()
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) = publishPosition()

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                sleepTimerManager.onTrackEnded(queueEnded = false)
            }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            _playbackSpeed.value = playbackParameters.speed
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _isBuffering.value = playbackState == Player.STATE_BUFFERING
            publishPosition()
            when (playbackState) {
                Player.STATE_IDLE, Player.STATE_BUFFERING -> Unit
                Player.STATE_READY -> _error.value = null
                Player.STATE_ENDED -> {
                    _isPlaying.value = false
                    _currentSong.value?.let { writePosition(it, 0L) }
                    sleepTimerManager.onTrackEnded(queueEnded = true)
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
            publishPosition()
            positionPollJob?.cancel()
            if (isPlaying) {
                startPositionPolling()
            } else if (player?.playbackState != Player.STATE_ENDED) {
                savePositionNow()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            DiagLog.e("Player", "onPlayerError code=${error.errorCode}", error)
            _error.value = error
            _isPlaying.value = false
        }
    }

    fun playQueue(songs: List<AudioFile>, startIndex: Int = 0) {
        val song = songs.getOrNull(startIndex) ?: return
        startPositionJob?.cancel()
        defaultsJob?.cancel()
        val exo = player
        if (exo == null) {
            pendingQueue = songs
            pendingStartIndex = startIndex
            _queue.value = songs
            selectSong(song, startIndex)
        } else {
            startQueue(exo, songs, startIndex)
        }
    }

    private fun startQueue(exo: ExoPlayer, songs: List<AudioFile>, index: Int) {
        savePositionNow()
        // setMediaItems 可以同步触发切换回调，先发布新队列以免用新下标读取旧曲目。
        _queue.value = songs
        selectSong(songs[index], index)
        applyPlaybackDefaults()
        exo.setMediaItems(songs.map(::toMediaItem), index, 0L)
        exo.prepare()
        startAtSavedOrIntro(songs[index], restore = true)
        exo.play()
    }

    private fun selectSong(song: AudioFile?, index: Int) {
        _currentIndex.value = if (song == null) -1 else index
        _positionMs.value = 0
        _durationMs.value = song?.durationMs?.coerceAtLeast(0) ?: 0
        _error.value = null
        _currentSong.value = song
    }

    fun clearQueue() {
        pendingQueue = null
        startPositionJob?.cancel()
        defaultsJob?.cancel()
        positionPollJob?.cancel()
        sleepTimerManager.cancel()
        player?.clearMediaItems()
        player?.stop()
        _queue.value = emptyList()
        selectSong(null, -1)
    }

    fun play() {
        val exo = player ?: return
        if (exo.playbackState == Player.STATE_ENDED) exo.seekToDefaultPosition()
        exo.play()
    }

    fun pause() { player?.pause() }

    fun togglePlayPause() {
        if (player?.isPlaying == true) pause() else play()
    }

    fun next() {
        val exo = player ?: return
        if (exo.hasNextMediaItem()) {
            exo.seekToNextMediaItem()
            exo.play()
        }
    }

    fun previous() {
        val exo = player ?: return
        if (exo.currentPosition > 3000L) {
            seekTo(0L)
        } else if (exo.hasPreviousMediaItem()) {
            exo.seekToPreviousMediaItem()
            exo.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val exo = player ?: return
        startPositionJob?.cancel()
        val duration = exo.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        exo.seekTo(positionMs.coerceIn(0L, duration))
        publishPosition()
        if (!exo.isPlaying || _positionMs.value == 0L) {
            _currentSong.value?.let { writePosition(it, _positionMs.value) }
        }
    }

    fun seekForward(seconds: Int) = seekTo(livePositionMs() + seconds * 1000L)
    fun seekBackward(seconds: Int) = seekTo(livePositionMs() - seconds * 1000L)

    /** 单独保留用户的循环选择。播完队列时临时关闭重复，让 Media3 按实际随机顺序走到尾端。 */
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun applyTimerMode(mode: SleepTimerMode?) {
        val exo = player ?: return
        exo.pauseAtEndOfMediaItems = mode == SleepTimerMode.FINISH_CURRENT
        exo.repeatMode = if (mode == SleepTimerMode.FINISH_PLAYLIST) Player.REPEAT_MODE_OFF
        else when (_repeatMode.value) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
    }

    fun setRepeatMode(mode: RepeatMode) {
        _repeatMode.value = mode
        val timer = sleepTimerManager.timerState.value
        applyTimerMode(timer.mode.takeIf { timer.isActive })
    }

    fun setShuffle(enabled: Boolean) {
        _shuffleEnabled.value = enabled
        player?.shuffleModeEnabled = enabled
    }

    fun cyclePlaybackMode() {
        if (_shuffleEnabled.value) {
            setShuffle(false)
            setRepeatMode(RepeatMode.OFF)
        } else when (_repeatMode.value) {
            RepeatMode.OFF -> setRepeatMode(RepeatMode.ALL)
            RepeatMode.ALL -> setRepeatMode(RepeatMode.ONE)
            RepeatMode.ONE -> {
                setRepeatMode(RepeatMode.ALL)
                setShuffle(true)
            }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _playbackSpeed.value = clamped
        player?.setPlaybackSpeed(clamped)
    }

    fun setVolume(volume: Float) {
        player?.volume = volume.coerceIn(0f, 1f)
    }

    /** 主线程读取真实进度，供字幕在两个进度条采样点之间校时。 */
    internal fun livePositionMs(): Long = player?.currentPosition?.coerceAtLeast(0L) ?: _positionMs.value

    private fun publishPosition() {
        val exo = player ?: return
        _positionMs.value = livePositionMs()
        _durationMs.value = exo.duration.takeIf { it > 0 }
            ?: _currentSong.value?.durationMs?.coerceAtLeast(0L) ?: 0L
    }

    private fun applyPlaybackDefaults() {
        val settings = settingsRepository ?: return
        defaultsJob = scope.launch {
            val mode = settings.defaultRepeatModeFlow.first()
            val speed = settings.defaultPlaybackSpeedFlow.first()
            setRepeatMode(when (mode) {
                "repeat_off" -> RepeatMode.OFF
                "repeat_one" -> RepeatMode.ONE
                else -> RepeatMode.ALL
            })
            setPlaybackSpeed(speed)
        }
    }

    private fun toMediaItem(song: AudioFile): MediaItem = MediaItem.Builder()
        .setMediaId(song.uri)
        .setUri(Uri.parse(song.uri))
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.artist.ifBlank { null })
                .build()
        )
        .build()

    private fun startPositionPolling() {
        positionPollJob = scope.launch {
            val outro = settingsRepository?.skipOutroMsFlow?.first() ?: 0L
            var ticks = 0
            while (true) {
                val exo = player ?: break
                publishPosition()
                if (++ticks % 10 == 0) savePositionNow()
                val duration = _durationMs.value
                if (outro in 1 until duration && _positionMs.value >= duration - outro) {
                    if (sleepTimerManager.onTrackEnded(queueEnded = !exo.hasNextMediaItem())) break
                    if (exo.hasNextMediaItem()) exo.seekToNextMediaItem()
                }
                delay(500)
            }
        }
    }

    /** 切歌、手动拖动会取消旧任务，不再用固定延时猜测媒体何时就绪。 */
    private fun startAtSavedOrIntro(song: AudioFile, restore: Boolean) {
        val settings = settingsRepository ?: return
        val exo = player ?: return
        startPositionJob?.cancel()
        startPositionJob = scope.launch {
            val intro = settings.skipIntroMsFlow.first()
            val saved = if (restore && settings.rememberPositionFlow.first()) {
                historyLock.withLock { positionRepository?.getPosition(song.uri) }
            } else null
            if (intro <= 0 && saved == null) return@launch
            val duration = durationMs.first { it > 0L }
            val target = saved?.takeIf { it in 1 until duration } ?: intro
            if (player === exo && _currentSong.value?.uri == song.uri && target in 1 until duration) {
                exo.seekTo(target)
                publishPosition()
            }
        }
    }

    private fun updateHistory(block: suspend () -> Unit) {
        if (positionRepository == null) return
        scope.launch {
            try {
                historyLock.withLock { block() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DiagLog.e("Player", "Playback history update failed", e)
            }
        }
    }

    private fun writePosition(song: AudioFile, position: Long) {
        updateHistory {
            if (position > 0) positionRepository?.savePosition(song.uri, position)
            else positionRepository?.clearPosition(song.uri)
        }
    }

    fun savePositionNow() {
        val song = _currentSong.value ?: return
        val exo = player ?: return
        val position = exo.currentPosition
        if (position > 0 && exo.playbackState != Player.STATE_ENDED) {
            writePosition(song, position)
        }
    }

    private fun recordPlayback() {
        val song = _currentSong.value ?: return
        val position = livePositionMs()
        val duration = _durationMs.value
        updateHistory {
            AppContainer.recentRepository.addRecent(
                RecentSong(song.uri, song.folderId, song.relativePath, song.fileName,
                    song.fileHash, System.currentTimeMillis())
            )
            AppContainer.settingsRepository.setLastPlayed(song.uri, position, duration)
        }
    }
}
