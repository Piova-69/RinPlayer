package com.rinplayer.app.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "playback_positions")
data class PlaybackPositionEntity(
    @PrimaryKey val uri: String,
    val positionMs: Long,
    val updatedAt: Long = System.currentTimeMillis()
)