package com.rinplayer.app.ui.player

import android.net.Uri
import androidx.lifecycle.ViewModel
import com.rinplayer.app.AppContainer
import com.rinplayer.app.subtitle.SubtitleUiState
import kotlinx.coroutines.flow.StateFlow

/**
 * 播放页字幕 ViewModel：薄代理，状态与加载逻辑统一由进程级 [AppContainer.subtitleManager] 管理，
 * 这样悬浮字幕窗（Service）也能读取同一份字幕状态。
 */
class PlayerViewModel : ViewModel() {

    val subtitleState: StateFlow<SubtitleUiState> = AppContainer.subtitleManager.subtitleState

    fun loadManual(uri: Uri) = AppContainer.subtitleManager.loadManual(uri)

    fun clearManualSelection() = AppContainer.subtitleManager.clearManualSelection()
}
