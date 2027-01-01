package com.rinplayer.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.rinplayer.app.data.db.entity.SubtitleFileEntity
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
        PlaybackPositionEntity::class,
        SubtitleFileEntity::class
    ],
    version = 2,
    exportSchema = true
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
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE folders ADD COLUMN hasSubtitleIndex INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE audio_files ADD COLUMN hasEmbeddedCover INTEGER NOT NULL DEFAULT 0")
                // 旧 mtime 是扫描时间，第一次重扫时必须重新读取提供方的修改时间。
                db.execSQL("UPDATE audio_files SET mtime = 0")
                db.execSQL("CREATE INDEX index_audio_files_folderId_fileName " +
                    "ON audio_files(folderId, fileName COLLATE NOCASE)")
                db.execSQL("CREATE INDEX index_audio_files_folderId_relativePath " +
                    "ON audio_files(folderId, relativePath)")
                db.execSQL("CREATE TABLE subtitle_files (folderId INTEGER NOT NULL, " +
                    "directory TEXT NOT NULL, fileName TEXT NOT NULL, uri TEXT NOT NULL, " +
                    "PRIMARY KEY(folderId, directory, fileName))")
            }
        }

        @Volatile
        private var instance: RinDatabase? = null

        fun get(context: Context): RinDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RinDatabase::class.java,
                    "rinplayer.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
