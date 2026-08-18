package com.rinplayer.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rinplayer.app.data.db.entity.PlaybackPositionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaybackPositionDao {
    @Query("SELECT * FROM playback_positions WHERE uri = :uri LIMIT 1")
    fun observeByUri(uri: String): Flow<PlaybackPositionEntity?>

    @Query("SELECT * FROM playback_positions WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): PlaybackPositionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(position: PlaybackPositionEntity)

    @Query("DELETE FROM playback_positions WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)
}