package com.rinplayer.app

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.rinplayer.app.core.player.PlayerManager
import com.rinplayer.app.core.player.RepeatMode
import com.rinplayer.app.domain.model.AudioFile
import java.lang.reflect.Proxy

/** 同步转发 Media3 事件，不需要音频解码器。另有真实 ExoPlayer 跳转测试。 */
internal class PlaybackFixture(var duration: Long = 60_000L) {
    val tracks = listOf("a", "b", "c").map {
        AudioFile("content://test/$it", 1L, "$it.wav", "$it.wav", "", it, "",
            duration, 1L, "wav", 1, 1, 1L)
    }
    var position = 0L
    var index = 0
    var pauses = 0
    var repeat = Player.REPEAT_MODE_ALL
    var shuffle = false
    var pauseAtEnd = false
    lateinit var listener: Player.Listener

    private val player = Proxy.newProxyInstance(
        ExoPlayer::class.java.classLoader, arrayOf(ExoPlayer::class.java)
    ) { _, method, args ->
        when (method.name) {
            "addListener" -> { listener = args!![0] as Player.Listener; null }
            "getCurrentMediaItemIndex" -> index
            "getDuration" -> duration
            "getCurrentPosition" -> position
            "getMediaItemCount" -> tracks.size
            "getPlaybackState" -> Player.STATE_READY
            "pause" -> pauses++
            "seekTo" -> { position = args!!.last() as Long; null }
            "setRepeatMode" -> { repeat = args!![0] as Int; null }
            "getRepeatMode" -> repeat
            "setShuffleModeEnabled" -> { shuffle = args!![0] as Boolean; null }
            "getShuffleModeEnabled" -> shuffle
            "setPauseAtEndOfMediaItems" -> { pauseAtEnd = args!![0] as Boolean; null }
            "getPauseAtEndOfMediaItems" -> pauseAtEnd
            "getPlayWhenReady", "isPlaying" -> false
            "hasNextMediaItem" -> index < tracks.lastIndex
            "hasPreviousMediaItem" -> index > 0
            "seekToNextMediaItem" -> transition(index + 1, Player.MEDIA_ITEM_TRANSITION_REASON_SEEK)
            "seekToPreviousMediaItem" -> transition(index - 1, Player.MEDIA_ITEM_TRANSITION_REASON_SEEK)
            "setMediaItems" -> transition(args!![1] as Int, Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)
            else -> null
        }
    } as ExoPlayer

    fun start() {
        PlayerManager.detachPlayer()
        PlayerManager.clearQueue()
        PlayerManager.setRepeatMode(RepeatMode.ALL)
        PlayerManager.setShuffle(false)
        // 验证服务晚于点击时能正确消费待播队列。
        PlayerManager.playQueue(tracks)
        PlayerManager.attachPlayer(player)
    }

    fun transition(next: Int, reason: Int = Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
        index = next
        position = 0L
        val item = MediaItem.fromUri(PlayerManager.queue.value[next].uri)
        listener.onMediaItemTransition(item, reason)
    }

    fun close() {
        PlayerManager.detachPlayer()
        PlayerManager.clearQueue()
    }
}
