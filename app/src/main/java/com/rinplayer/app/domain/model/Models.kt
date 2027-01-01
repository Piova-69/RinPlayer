package com.rinplayer.app.domain.model

import com.rinplayer.app.data.db.entity.AudioFileEntity
import com.rinplayer.app.data.db.entity.FavoriteEntity
import com.rinplayer.app.data.db.entity.PlaylistSongEntity
import com.rinplayer.app.data.db.entity.RecentEntity

data class AudioFile(
    val uri: String,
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
    val mtime: Long
) {
    companion object {
        fun fromEntity(entity: AudioFileEntity): AudioFile = AudioFile(
            uri = entity.uri,
            folderId = entity.folderId,
            relativePath = entity.relativePath,
            fileName = entity.fileName,
            fileHash = entity.fileHash,
            title = entity.title,
            artist = entity.artist,
            durationMs = entity.durationMs,
            sizeBytes = entity.sizeBytes,
            format = entity.format,
            bitrateKbps = entity.bitrateKbps,
            sampleRateHz = entity.sampleRateHz,
            mtime = entity.mtime
        )
    }
}

data class Folder(
    val id: Long,
    val rootUri: String,
    val displayName: String,
    val grantedAt: Long,
    val audioCount: Int = 0,
    val customName: String? = null,
    val coverUri: String? = null
) {
    /** 显示用名称：自定义名优先，否则原始文件夹名 */
    val displayTitle: String get() = customName?.takeIf { it.isNotBlank() } ?: displayName
}

interface AudioReference {
    val uri: String
    val folderId: Long
    val relativePath: String
    val fileName: String
    val fileHash: String
}

data class PlaylistSong(
    override val uri: String,
    override val folderId: Long,
    override val relativePath: String,
    override val fileName: String,
    override val fileHash: String,
    val id: Long = 0
) : AudioReference {
    companion object {
        fun fromEntity(entity: PlaylistSongEntity): PlaylistSong = PlaylistSong(
            id = entity.id,
            uri = entity.uri,
            folderId = entity.folderId,
            relativePath = entity.relativePath,
            fileName = entity.fileName,
            fileHash = entity.fileHash
        )
    }
}

data class FavoriteSong(
    override val uri: String,
    override val folderId: Long,
    override val relativePath: String,
    override val fileName: String,
    override val fileHash: String
) : AudioReference {
    companion object {
        fun fromEntity(entity: FavoriteEntity): FavoriteSong = FavoriteSong(
            uri = entity.uri,
            folderId = entity.folderId,
            relativePath = entity.relativePath,
            fileName = entity.fileName,
            fileHash = entity.fileHash
        )
    }
}

data class RecentSong(
    override val uri: String,
    override val folderId: Long,
    override val relativePath: String,
    override val fileName: String,
    override val fileHash: String,
    val playedAt: Long
) : AudioReference {
    companion object {
        fun fromEntity(entity: RecentEntity): RecentSong = RecentSong(
            uri = entity.uri,
            folderId = entity.folderId,
            relativePath = entity.relativePath,
            fileName = entity.fileName,
            fileHash = entity.fileHash,
            playedAt = entity.playedAt
        )
    }
}
