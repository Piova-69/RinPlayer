package com.rinplayer.app.util

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.rinplayer.app.core.player.PlayerManager
import com.rinplayer.app.domain.model.AudioFile
import com.rinplayer.app.service.PlaybackService

/** 启动播放：确保后台服务运行后交给 PlayerManager。 */
object PlaybackLauncher {

    fun startService(context: Context) {
        val intent = Intent(context, PlaybackService::class.java)
        ContextCompat.startForegroundService(context, intent)
    }

    fun play(context: Context, songs: List<AudioFile>, startIndex: Int = 0) {
        startService(context)
        PlayerManager.playQueue(songs, startIndex)
    }
}