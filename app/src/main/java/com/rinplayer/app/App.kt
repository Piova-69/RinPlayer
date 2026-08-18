package com.rinplayer.app

import android.app.Application

class App : Application() {

    override fun onCreate() {
        super.onCreate()
        AppContainer.initialize(this)
    }
}