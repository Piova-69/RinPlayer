package com.rinplayer.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.provider.Settings
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.rinplayer.app.AppContainer
import com.rinplayer.app.AppForeground
import com.rinplayer.app.R
import com.rinplayer.app.core.player.BecomingNoisyReceiver
import com.rinplayer.app.core.player.PlayerManager
import com.rinplayer.app.subtitle.SubtitleManager
import com.rinplayer.app.util.DiagLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * 后台播放服务（Media3 MediaSessionService）。
 *
 * 关键：Android 8+ 要求 `startForegroundService` 启动的服务必须在 5 秒内调用
 * `startForeground()`，否则抛 `ForegroundServiceDidNotStartInTimeException`（即此前
 * 的长播闪退根因）。Media3 会自动管理前台，但为绝对可靠，我们在 onCreate 里
 * 立即 startForeground 一个占位通知，Media3 随后会用真实媒体通知覆盖它。
 *
 * 同时承载悬浮字幕窗：仅在「设置开启悬浮字幕 + 应用在后台 + 当前有字幕」时显示。
 */
class PlaybackService : MediaSessionService() {

    companion object {
        private const val CHANNEL_ID = "rinplayer_playback"
        private const val NOTIFICATION_ID = 1
    }

    private var mediaSession: MediaSession? = null
    private var noisyReceiver: BecomingNoisyReceiver? = null
    private var foregroundStarted = false

    private val overlayScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var floatingOverlay: FloatingSubtitleOverlay? = null

    override fun onCreate() {
        DiagLog.d("Service", "onCreate")
        super.onCreate()

        createChannel()
        // 立即进入前台，满足 startForegroundService 的 5 秒约束
        startForegroundIfNeeded()

        // 若服务被系统多次重建，先释放旧的 session（其 player 由 PlayerManager 持有，不重复创建）
        mediaSession?.let { old ->
            old.release()
            mediaSession = null
        }

        val player = PlayerManager.getOrCreatePlayer(this)

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, com.rinplayer.app.MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()

        if (noisyReceiver == null) {
            val noisy = BecomingNoisyReceiver(this) {
                PlayerManager.pause()
            }
            noisy.register()
            noisyReceiver = noisy
        }

        observeFloatingSubtitle()
    }

    /** 悬浮字幕窗：开启 + 后台 + 有字幕 → 显示当前句；否则隐藏。 */
    private fun observeFloatingSubtitle() {
        overlayScope.launch {
            val settingsRepo = AppContainer.settingsRepository
            combine(
                settingsRepo.floatingSubtitleEnabledFlow,
                AppForeground.inForeground,
                settingsRepo.subtitleDefaultOffsetMsFlow,
                PlayerManager.positionMs,
                SubtitleManager.subtitleState
            ) { enabled, foreground, offsetMs, positionMs, _ ->
                val show = enabled && !foreground && hasOverlayPermission()
                val text = if (show) SubtitleManager.currentLineText(positionMs, offsetMs) else null
                show to text
            }.distinctUntilChanged().collect { (show, text) ->
                if (show && text != null) {
                    if (floatingOverlay == null) {
                        floatingOverlay = FloatingSubtitleOverlay(this@PlaybackService).also { it.show(text) }
                    } else {
                        floatingOverlay?.updateText(text)
                    }
                } else {
                    hideOverlay()
                }
            }
        }
    }

    private fun hasOverlayPermission(): Boolean =
        Settings.canDrawOverlays(this)

    private fun hideOverlay() {
        floatingOverlay?.dismiss()
        floatingOverlay = null
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.app_name),
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }
    }

    private fun startForegroundIfNeeded() {
        if (foregroundStarted) return
        foregroundStarted = true
        val notification = buildPlaceholderNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            @Suppress("DEPRECATION")
            startForeground(NOTIFICATION_ID, notification)
        }
        DiagLog.d("Service", "startForeground called (placeholder)")
    }

    private fun buildPlaceholderNotification(): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, com.rinplayer.app.MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.player_now_playing))
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        // 用户从最近任务划掉时不停止播放
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        DiagLog.d("Service", "onDestroy")
        hideOverlay()
        overlayScope.cancel()
        noisyReceiver?.unregister()
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }
}