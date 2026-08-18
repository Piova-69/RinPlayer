package com.rinplayer.app.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "audio_files")
data class AudioFileEntity(
    @PrimaryKey val uri: String,
    val folderId: Long,
    val relativePath: String,
    val fileName: String,
    val fileHash: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val format: String,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val mtime: Long,
    val scannedAt: Long = System.currentTimeMillis()
)