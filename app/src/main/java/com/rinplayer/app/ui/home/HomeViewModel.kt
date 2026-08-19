package com.rinplayer.app.ui.home

import androidx.compose.foundation.lazy.LazyListState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rinplayer.app.AppContainer
import com.rinplayer.app.domain.model.Folder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 主页 ViewModel：持有文件夹列表与滚动状态。
 * 由于 ViewModel 随 NavBackStackEntry 存活，进出子页面后返回主页时
 * 文件夹数据不会重新置空、滚动位置也能保留（修复"返回主页跳顶"）。
 */
class HomeViewModel : ViewModel() {

    private val _folders = MutableStateFlow<List<Folder>>(emptyList())
    val folders: StateFlow<List<Folder>> = _folders.asStateFlow()

    val listState = LazyListState()

    init {
        viewModelScope.launch {
            AppContainer.folderRepository.observeFolders().collect { _folders.value = it }
        }
    }
}
