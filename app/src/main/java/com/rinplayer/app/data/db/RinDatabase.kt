package com.rinplayer.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.rinplayer.app.data.db.dao.AudioFileDao
import com.rinplayer.app.data.db.dao.FavoriteDao
import com.rinplayer.app.data.db.dao.FolderDao
import com.rinplayer.app.data.db.dao.PlaybackPositionDao
import com.rinplayer.app.data.db.dao.PlaylistDao
import com.rinplayer.app.data.db.dao.PlaylistSongDao
import com.rinplayer.app.data.db.dao.RecentDao
import com.rinplayer.app.data.db.entity.AudioFileEntity
import com.rinplayer.app.data.db.entity.FavoriteEntity
import com.rinplayer.app.data.db.entity.FolderEntity
import com.rinplayer.app.data.db.entity.PlaybackPositionEntity
import com.rinplayer.app.data.db.entity.PlaylistEntity
import com.rinplayer.app.data.db.entity.PlaylistSongEntity
import com.rinplayer.app.data.db.entity.RecentEntity

@Database(
    entities = [
        FolderEntity::class,
        AudioFileEntity::class,
        PlaylistEntity::class,
        PlaylistSongEntity::class,
        FavoriteEntity::class,
        RecentEntity::class,
        PlaybackPositionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class RinDatabase : RoomDatabase() {
    abstract fun folderDao(): FolderDao
    abstract fun audioFileDao(): AudioFileDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun playlistSongDao(): PlaylistSongDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun recentDao(): RecentDao
    abstract fun playbackPositionDao(): PlaybackPositionDao

    companion object {
        @Volatile
        private var instance: RinDatabase? = null

        fun get(context: Context): RinDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RinDatabase::class.java,
                    "rinplayer.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}