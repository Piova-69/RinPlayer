package com.rinplayer.app.ui.player

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rinplayer.app.subtitle.SubtitleManager
import com.rinplayer.app.subtitle.SubtitleUiState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * 播放页字幕 ViewModel：薄代理，状态与加载逻辑统一由进程级 [SubtitleManager] 管理，
 * 这样悬浮字幕窗（Service）也能读取同一份字幕状态。
 */
class PlayerViewModel : ViewModel() {

    val subtitleState: StateFlow<SubtitleUiState> = SubtitleManager.subtitleState

    fun onSongChanged() = SubtitleManager.onSongChanged()

    fun loadManual(uri: Uri) = SubtitleManager.loadManual(uri)

    fun clearManualSelection() = SubtitleManager.clearManualSelection()

    fun assignTxtTimestampsIfNeeded(durationMs: Long) =
        SubtitleManager.assignTxtTimestampsIfNeeded(durationMs)

    fun clear() = SubtitleManager.clear()
}