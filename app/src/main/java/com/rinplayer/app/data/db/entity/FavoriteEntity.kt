package com.rinplayer.app.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val uri: String,
    val folderId: Long,
    val relativePath: String,
    val fileName: String,
    val fileHash: String,
    val addedAt: Long = System.currentTimeMillis()
)