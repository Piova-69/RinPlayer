package com.rinplayer.app

import android.app.Application
import com.rinplayer.app.core.player.PlayerManager

class App : Application() {

    override fun onCreate() {
        super.onCreate()
        AppContainer.initialize(this)
        PlayerManager.initialize(this)
    }
}