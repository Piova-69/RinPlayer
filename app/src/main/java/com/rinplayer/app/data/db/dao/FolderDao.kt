package com.rinplayer.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rinplayer.app.data.db.entity.FolderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY grantedAt DESC")
    fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders ORDER BY grantedAt DESC")
    suspend fun getAll(): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE id = :folderId LIMIT 1")
    suspend fun getById(folderId: Long): FolderEntity?

    @Query("SELECT * FROM folders WHERE rootUri = :rootUri LIMIT 1")
    suspend fun getByRootUri(rootUri: String): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(folder: FolderEntity): Long

    @Query("UPDATE folders SET hasSubtitleIndex = :ready WHERE id = :folderId AND hasSubtitleIndex != :ready")
    suspend fun markSubtitleIndex(folderId: Long, ready: Boolean)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM folders WHERE rootUri = :rootUri")
    suspend fun deleteByRootUri(rootUri: String)

    @Query("SELECT COUNT(*) FROM folders")
    suspend fun count(): Int
}
