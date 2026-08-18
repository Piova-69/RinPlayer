package com.rinplayer.app.data.repository

import android.content.Context
import com.rinplayer.app.data.db.RinDatabase
import com.rinplayer.app.data.db.entity.FavoriteEntity
import com.rinplayer.app.data.db.entity.PlaybackPositionEntity
import com.rinplayer.app.data.db.entity.PlaylistEntity
import com.rinplayer.app.data.db.entity.PlaylistSongEntity
import com.rinplayer.app.data.db.entity.RecentEntity
import com.rinplayer.app.domain.model.FavoriteSong
import com.rinplayer.app.domain.model.PlaylistSong
import com.rinplayer.app.domain.model.RecentSong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class PlaylistRepository(private val context: Context) {

    private val db = RinDatabase.get(context)
    private val playlistDao = db.playlistDao()
    private val playlistSongDao = db.playlistSongDao()

    fun observePlaylists(): Flow<List<PlaylistEntity>> = playlistDao.observeAll()

    suspend fun createPlaylist(name: String): Long = withContext(Dispatchers.IO) {
        val defaultName = com.rinplayer.app.AppContainer.context.getString(com.rinplayer.app.R.string.default_playlist_name)
        val safeName = name.ifBlank { defaultName }
        val base = safeName
        var finalName = base
        var counter = 2
        while (playlistDao.countByName(finalName) > 0) {
            finalName = "$base $counter"
            counter++
        }
        playlistDao.insert(PlaylistEntity(name = finalName))
    }

    suspend fun renamePlaylist(id: Long, name: String) = withContext(Dispatchers.IO) {
        playlistDao.rename(id, name)
    }

    suspend fun deletePlaylist(id: Long) = withContext(Dispatchers.IO) {
        playlistDao.deleteCascade(id)
    }

    fun observePlaylistSongs(playlistId: Long): Flow<List<PlaylistSong>> =
        playlistSongDao.observeByPlaylist(playlistId).map { list -> list.map { PlaylistSong.fromEntity(it) } }

    suspend fun addSongToPlaylist(playlistId: Long, song: PlaylistSong) = withContext(Dispatchers.IO) {
        val exists = playlistSongDao.getByPlaylistAndUri(playlistId, song.uri)
        if (exists == null) {
            val maxPos = playlistSongDao.maxPosition(playlistId) ?: -1
            playlistSongDao.insert(
                PlaylistSongEntity(
                    playlistId = playlistId,
                    position = maxPos + 1,
                    uri = song.uri,
                    folderId = song.folderId,
                    relativePath = song.relativePath,
                    fileName = song.fileName,
                    fileHash = song.fileHash
                )
            )
        }
    }

    suspend fun addSongsToPlaylist(playlistId: Long, songs: List<PlaylistSong>) = withContext(Dispatchers.IO) {
        var pos = (playlistSongDao.maxPosition(playlistId) ?: -1) + 1
        songs.forEach { song ->
            if (playlistSongDao.getByPlaylistAndUri(playlistId, song.uri) == null) {
                playlistSongDao.insert(
                    PlaylistSongEntity(
                        playlistId = playlistId,
                        position = pos++,
                        uri = song.uri,
                        folderId = song.folderId,
                        relativePath = song.relativePath,
                        fileName = song.fileName,
                        fileHash = song.fileHash
                    )
                )
            }
        }
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, uri: String) = withContext(Dispatchers.IO) {
        playlistSongDao.getByPlaylist(playlistId)
            .filter { it.uri == uri }
            .forEach { playlistSongDao.deleteById(it.id) }
        renumber(playlistId)
    }

    suspend fun moveSong(playlistId: Long, fromIndex: Int, toIndex: Int) = withContext(Dispatchers.IO) {
        val songs = playlistSongDao.getByPlaylist(playlistId).toMutableList()
        if (fromIndex !in songs.indices || toIndex !in songs.indices) return@withContext
        val moved = songs.removeAt(fromIndex)
        songs.add(toIndex, moved)
        songs.forEachIndexed { index, song ->
            playlistSongDao.updatePosition(song.id, index)
        }
    }

    suspend fun reorderSongs(playlistId: Long, orderedIds: List<Long>) = withContext(Dispatchers.IO) {
        orderedIds.forEachIndexed { index, id ->
            playlistSongDao.updatePosition(id, index)
        }
    }

    private suspend fun renumber(playlistId: Long) {
        playlistSongDao.getByPlaylist(playlistId).forEachIndexed { index, song ->
            playlistSongDao.updatePosition(song.id, index)
        }
    }
}

class FavoriteRepository(private val context: Context) {

    private val db = RinDatabase.get(context)
    private val favoriteDao = db.favoriteDao()

    fun observeFavorites(): Flow<List<FavoriteSong>> =
        favoriteDao.observeAll().map { list -> list.map { FavoriteSong.fromEntity(it) } }

    suspend fun isFavorite(uri: String): Boolean = favoriteDao.exists(uri) > 0

    suspend fun addFavorite(song: FavoriteSong) = withContext(Dispatchers.IO) {
        if (favoriteDao.exists(song.uri) == 0) {
            favoriteDao.insert(
                FavoriteEntity(
                    uri = song.uri,
                    folderId = song.folderId,
                    relativePath = song.relativePath,
                    fileName = song.fileName,
                    fileHash = song.fileHash
                )
            )
        }
    }

    suspend fun removeFavorite(uri: String) = withContext(Dispatchers.IO) {
        favoriteDao.deleteByUri(uri)
    }
}

class RecentRepository(private val context: Context) {

    companion object {
        private const val MAX_RECENT = 50
    }

    private val db = RinDatabase.get(context)
    private val recentDao = db.recentDao()

    fun observeRecent(): Flow<List<RecentSong>> =
        recentDao.observeAll().map { list -> list.map { RecentSong.fromEntity(it) } }

    suspend fun addRecent(song: RecentSong) = withContext(Dispatchers.IO) {
        recentDao.insert(
            RecentEntity(
                uri = song.uri,
                folderId = song.folderId,
                relativePath = song.relativePath,
                fileName = song.fileName,
                fileHash = song.fileHash,
                playedAt = System.currentTimeMillis()
            )
        )
        recentDao.trim(MAX_RECENT)
    }
}

class PlaybackPositionRepository(private val context: Context) {

    private val db = RinDatabase.get(context)
    private val positionDao = db.playbackPositionDao()

    fun observePosition(uri: String): Flow<Long?> =
        positionDao.observeByUri(uri).map { it?.positionMs }

    suspend fun getPosition(uri: String): Long? = positionDao.getByUri(uri)?.positionMs

    suspend fun savePosition(uri: String, positionMs: Long) = withContext(Dispatchers.IO) {
        positionDao.upsert(
            PlaybackPositionEntity(uri = uri, positionMs = positionMs)
        )
    }

    suspend fun clearPosition(uri: String) = withContext(Dispatchers.IO) {
        positionDao.deleteByUri(uri)
    }
}