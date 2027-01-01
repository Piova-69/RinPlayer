package com.rinplayer.app.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rootUri: String,
    val displayName: String,
    val grantedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val hasSubtitleIndex: Boolean = false
)
