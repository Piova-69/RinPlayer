package com.rinplayer.app.core.player

import android.content.Context
import android.content.IntentFilter
import android.media.AudioManager
import android.content.BroadcastReceiver
import android.content.Intent
import android.os.Build

/**
 * 耳机插拔处理：拔掉耳机（AUDIO_BECOMING_NOISY）时暂停。
 */
class BecomingNoisyReceiver(
    private val context: Context,
    private val onNoisy: () -> Unit
) {
    private var receiver: BroadcastReceiver? = null

    fun register() {
        if (receiver != null) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                    onNoisy()
                }
            }
        }
        receiver = r
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(r, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(r, filter)
        }
    }

    fun unregister() {
        receiver?.let { runCatching { context.unregisterReceiver(it) } }
        receiver = null
    }
}