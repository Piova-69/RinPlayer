package com.rinplayer.app

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.rinplayer.app.core.player.PlayerManager
import com.rinplayer.app.util.CrashLogExporter
import com.rinplayer.app.util.DiagLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 应用是否处于前台（用于悬浮字幕仅在后台显示）。 */
object AppForeground {
    private val _inForeground = MutableStateFlow(true)
    val inForeground: StateFlow<Boolean> = _inForeground.asStateFlow()

    internal fun setForeground(value: Boolean) {
        _inForeground.value = value
    }
}

/** 当前主题主色（ARGB）。由 RinApp 随主题更新，供悬浮字幕窗等非 Compose 场景取用。 */
object AppTheme {
    private val _primaryArgb = MutableStateFlow(0xFF1B5E20.toInt())
    val primaryArgb: StateFlow<Int> = _primaryArgb.asStateFlow()

    fun setPrimary(argb: Int) {
        _primaryArgb.value = argb
    }
}

class App : Application() {

    override fun onCreate() {
        super.onCreate()
        DiagLog.init(this)
        CrashLogExporter.init(this)
        DiagLog.d("App", "onCreate start")
        registerForegroundTracker()
        runCatching {
            AppContainer.initialize(this)
            PlayerManager.initialize(this)
            AppContainer.subtitleManager.start()
        }.onFailure {
            DiagLog.e("App", "init failed", it)
        }
        DiagLog.d("App", "onCreate done")
    }

    private fun registerForegroundTracker() {
        registerActivityLifecycleCallbacks(object : android.app.Application.ActivityLifecycleCallbacks {
            private var started = 0
            override fun onActivityStarted(activity: Activity) {
                started++
                AppForeground.setForeground(true)
            }

            override fun onActivityStopped(activity: Activity) {
                started--
                if (started <= 0) {
                    started = 0
                    AppForeground.setForeground(false)
                }
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }
}
