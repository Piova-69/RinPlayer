package com.rinplayer.app.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "audio_files",
    indices = [
        Index(value = ["folderId", "fileName"]),
        Index(value = ["folderId", "relativePath"])
    ]
)
data class AudioFileEntity(
    @PrimaryKey val uri: String,
    val folderId: Long,
    val relativePath: String,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val fileName: String,
    val fileHash: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val format: String,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val mtime: Long,
    val scannedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val hasEmbeddedCover: Boolean = false
)
