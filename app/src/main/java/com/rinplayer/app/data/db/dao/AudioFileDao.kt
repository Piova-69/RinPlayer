package com.rinplayer.app.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rinplayer.app.data.db.entity.AudioFileEntity
import com.rinplayer.app.data.db.entity.SubtitleFileEntity
import kotlinx.coroutines.flow.Flow

data class FolderCountRow(val folderId: Long, val count: Int)

@Dao
interface AudioFileDao {
    @Query("SELECT * FROM audio_files WHERE folderId = :folderId ORDER BY fileName COLLATE NOCASE")
    fun observeByFolder(folderId: Long): Flow<List<AudioFileEntity>>

    @Query("SELECT folderId, COUNT(*) AS count FROM audio_files GROUP BY folderId")
    fun observeAllCounts(): Flow<List<FolderCountRow>>

    @Query("SELECT * FROM audio_files WHERE folderId = :folderId ORDER BY fileName COLLATE NOCASE")
    suspend fun getByFolder(folderId: Long): List<AudioFileEntity>

    @Query("SELECT * FROM audio_files WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): AudioFileEntity?

    @Query("SELECT * FROM audio_files WHERE folderId = :folderId AND relativePath = :relativePath LIMIT 1")
    suspend fun getByRelativePath(folderId: Long, relativePath: String): AudioFileEntity?

    @Query("SELECT * FROM audio_files WHERE uri IN (:uris)")
    suspend fun getByUris(uris: List<String>): List<AudioFileEntity>

    @Query("SELECT * FROM audio_files WHERE folderId = :folderId AND relativePath IN (:paths)")
    suspend fun getByPaths(folderId: Long, paths: List<String>): List<AudioFileEntity>

    @Query("DELETE FROM audio_files WHERE folderId = :folderId AND uri IN (:uris)")
    suspend fun removeMissing(folderId: Long, uris: List<String>)

    @Query("SELECT * FROM subtitle_files WHERE folderId = :folderId AND directory = :directory " +
        "AND fileName IN (:names)")
    suspend fun getSubtitles(folderId: Long, directory: String, names: List<String>): List<SubtitleFileEntity>

    @Delete
    suspend fun deleteSubtitles(files: List<SubtitleFileEntity>)

    @Query("SELECT * FROM subtitle_files WHERE folderId = :folderId")
    suspend fun getAllSubtitles(folderId: Long): List<SubtitleFileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubtitles(files: List<SubtitleFileEntity>)

    @Query("DELETE FROM subtitle_files WHERE folderId = :folderId")
    suspend fun clearSubtitles(folderId: Long)

    @Query("SELECT COUNT(*) FROM audio_files WHERE folderId = :folderId")
    suspend fun countByFolder(folderId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(files: List<AudioFileEntity>)

    @Query("DELETE FROM audio_files WHERE folderId = :folderId")
    suspend fun deleteByFolder(folderId: Long)

    @Query("DELETE FROM audio_files WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)
}
