package com.rinplayer.app

import android.content.Context
import com.rinplayer.app.data.db.RinDatabase
import com.rinplayer.app.subtitle.SubtitleManager
import com.rinplayer.app.data.repository.FavoriteRepository
import com.rinplayer.app.data.repository.FolderRepository
import com.rinplayer.app.data.repository.PlaybackPositionRepository
import com.rinplayer.app.data.repository.PlaylistRepository
import com.rinplayer.app.data.repository.RecentRepository
import com.rinplayer.app.data.repository.SettingsRepository
import com.rinplayer.app.data.repository.SubtitleSelectionStore

/**
 * 简单服务定位器，参考参考项目 AppContainer 模式。
 */
object AppContainer {
    lateinit var context: Context
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var folderRepository: FolderRepository
        private set
    lateinit var playlistRepository: PlaylistRepository
        private set
    lateinit var favoriteRepository: FavoriteRepository
        private set
    lateinit var recentRepository: RecentRepository
        private set
    lateinit var playbackPositionRepository: PlaybackPositionRepository
        private set
    lateinit var subtitleSelectionStore: SubtitleSelectionStore
        private set

    lateinit var subtitleManager: SubtitleManager
        private set

    fun initialize(appContext: Context) {
        context = appContext.applicationContext
        settingsRepository = SettingsRepository(context)
        folderRepository = FolderRepository(context)
        playlistRepository = PlaylistRepository(context)
        favoriteRepository = FavoriteRepository(context)
        recentRepository = RecentRepository(context)
        playbackPositionRepository = PlaybackPositionRepository(context)
        subtitleSelectionStore = SubtitleSelectionStore(context)
        subtitleManager = SubtitleManager(context, settingsRepository, subtitleSelectionStore, folderRepository)
    }

    fun database(): RinDatabase = RinDatabase.get(context)
}
