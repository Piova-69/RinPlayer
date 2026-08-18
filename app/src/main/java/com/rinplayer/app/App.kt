package com.rinplayer.app

import android.app.Application
import com.rinplayer.app.core.player.PlayerManager
import com.rinplayer.app.util.CrashLogExporter
import com.rinplayer.app.util.DiagLog

class App : Application() {

    override fun onCreate() {
        super.onCreate()
        DiagLog.init(this)
        CrashLogExporter.init(this)
        DiagLog.d("App", "onCreate start")
        runCatching {
            AppContainer.initialize(this)
            PlayerManager.initialize(this)
        }.onFailure {
            DiagLog.e("App", "init failed", it)
        }
        DiagLog.d("App", "onCreate done")
    }
}