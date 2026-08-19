package com.rinplayer.app.ui.playlist

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.domain.model.AudioFile
import com.rinplayer.app.domain.model.PlaylistSong
import com.rinplayer.app.ui.components.AudioFileRow
import com.rinplayer.app.util.PlaybackLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlistId: Long,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playlistName = remember(playlistId) {
        AppContainer.playlistRepository.observePlaylists()
    }
    val name by playlistName.collectAsState(initial = emptyList())
    val currentName = name.firstOrNull { it.id == playlistId }?.name ?: ""

    val songsRaw by AppContainer.playlistRepository.observePlaylistSongs(playlistId)
        .collectAsState(initial = emptyList())
    var songs by remember { mutableStateOf<List<AudioFile>>(emptyList()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(songsRaw) {
        songs = withContext(Dispatchers.IO) {
            songsRaw.map { it.toAudioFile() }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            TopAppBar(
                title = { Text(currentName) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.list_delete_playlist))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            if (songs.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.list_playlist_empty),
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                items(songs, key = { it.uri }) { song ->
                    AudioFileRow(
                        song = song,
                        onClick = {
                            PlaybackLauncher.play(context, songs, songs.indexOfFirst { it.uri == song.uri })
                            onOpenPlayer()
                        },
                        trailing = {
                            IconButton(onClick = {
                                scope.launch {
                                    AppContainer.playlistRepository.removeSongFromPlaylist(playlistId, song.uri)
                                }
                            }) {
                                Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.list_remove_from_playlist))
                            }
                        }
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.list_delete_playlist)) },
            text = { Text(stringResource(R.string.list_delete_playlist_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        AppContainer.playlistRepository.deletePlaylist(playlistId)
                    }
                    showDeleteConfirm = false
                    onBack()
                }) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

private fun PlaylistSong.toAudioFile(): AudioFile = AudioFile(
    uri = uri,
    folderId = folderId,
    relativePath = relativePath,
    fileName = fileName,
    fileHash = fileHash,
    title = fileName.substringBeforeLast('.'),
    artist = "",
    durationMs = 0,
    sizeBytes = 0,
    format = fileName.substringAfterLast('.', ""),
    bitrateKbps = 0,
    sampleRateHz = 0,
    mtime = 0L
)