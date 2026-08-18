package com.rinplayer.app.service

import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.rinplayer.app.core.player.AudioFocusManager
import com.rinplayer.app.core.player.BecomingNoisyReceiver
import com.rinplayer.app.core.player.PlayerManager

/**
 * 后台播放服务（Media3 MediaSessionService）。
 * 通知栏与锁屏控件由 Media3 默认 MediaNotification.Provider 生成。
 *
 * 注意：PlayerManager 单例与 UI 同进程共享 player 引用，因此服务销毁时
 * 不主动 release player（进程结束时系统自动回收），避免 UI/协程访问已释放
 * player 导致 IllegalStateException 崩溃。
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var audioFocusManager: AudioFocusManager? = null
    private var noisyReceiver: BecomingNoisyReceiver? = null

    override fun onCreate() {
        super.onCreate()

        // 若服务被系统多次重建，先释放旧的 session（其 player 由 PlayerManager 持有，不重复创建）
        mediaSession?.let { old ->
            old.release()
            mediaSession = null
        }

        val player = PlayerManager.getOrCreatePlayer(this)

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

        // 音频焦点
        if (audioFocusManager == null) {
            audioFocusManager = AudioFocusManager(this).also { it.requestFocus() }
        }

        if (noisyReceiver == null) {
            val noisy = BecomingNoisyReceiver(this) {
                PlayerManager.pause()
            }
            noisy.register()
            noisyReceiver = noisy
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        // 用户从最近任务划掉时不停止播放
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        // 不 release player：PlayerManager 单例与 UI 共享该引用，且同进程。
        // 进程结束时 ExoPlayer 资源由系统自动回收。
        audioFocusManager?.abandonFocus()
        noisyReceiver?.unregister()
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }
}