package com.rinplayer.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rinplayer.app.data.db.entity.RecentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentDao {
    @Query("SELECT * FROM recents ORDER BY playedAt DESC LIMIT 50")
    fun observeAll(): Flow<List<RecentEntity>>

    @Query("SELECT * FROM recents ORDER BY playedAt DESC LIMIT :limit")
    suspend fun getRecent(limit: Int): List<RecentEntity>

    @Query("SELECT COUNT(*) FROM recents")
    suspend fun count(): Int

    @Query("DELETE FROM recents WHERE uri NOT IN (SELECT uri FROM recents ORDER BY playedAt DESC LIMIT :keep)")
    suspend fun trim(keep: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(recent: RecentEntity)
}