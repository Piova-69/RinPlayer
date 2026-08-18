package com.rinplayer.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rinplayer.app.data.db.entity.AudioFileEntity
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

    @Query("SELECT COUNT(*) FROM audio_files WHERE folderId = :folderId")
    suspend fun countByFolder(folderId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(files: List<AudioFileEntity>)

    @Query("DELETE FROM audio_files WHERE folderId = :folderId")
    suspend fun deleteByFolder(folderId: Long)

    @Query("DELETE FROM audio_files WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)
}