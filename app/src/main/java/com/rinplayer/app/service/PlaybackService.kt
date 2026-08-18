package com.rinplayer.app.service

import android.content.Intent
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.rinplayer.app.core.player.AudioFocusManager
import com.rinplayer.app.core.player.BecomingNoisyReceiver
import com.rinplayer.app.core.player.PlayerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * 后台播放服务（Media3 MediaSessionService）。
 * 通知栏与锁屏控件由 Media3 默认 MediaNotification.Provider 生成。
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var audioFocusManager: AudioFocusManager? = null
    private var noisyReceiver: BecomingNoisyReceiver? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ false
            )
            .setHandleAudioBecomingNoisy(false)
            .build()

        PlayerManager.initialize(this)
        PlayerManager.attachPlayer(player)

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(
                android.app.PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, com.rinplayer.app.MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
                    },
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()

        // 音频焦点：ExoPlayer 不自动处理，由我们接管
        val focusManager = AudioFocusManager(this)
        audioFocusManager = focusManager
        if (focusManager.requestFocus()) {
            player.playWhenReady = true
        }

        val noisy = BecomingNoisyReceiver(this) {
            PlayerManager.pause()
        }
        noisy.register()
        noisyReceiver = noisy
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        // 用户从最近任务划掉时不停止播放
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        PlayerManager.savePositionNow()
        audioFocusManager?.abandonFocus()
        noisyReceiver?.unregister()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}