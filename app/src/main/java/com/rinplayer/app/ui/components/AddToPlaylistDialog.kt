package com.rinplayer.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.data.db.entity.PlaylistEntity
import com.rinplayer.app.domain.model.AudioFile
import com.rinplayer.app.domain.model.PlaylistSong
import kotlinx.coroutines.launch

/**
 * "加入播放列表"对话框：展示现有播放列表，支持选择加入；无列表时可新建。
 */
@Composable
fun AddToPlaylistDialog(
    song: AudioFile,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val playlists by AppContainer.playlistRepository.observePlaylists().collectAsState(initial = emptyList())
    var newName by remember { mutableStateOf("") }

    val playlistSong = PlaylistSong(
        uri = song.uri,
        folderId = song.folderId,
        relativePath = song.relativePath,
        fileName = song.fileName,
        fileHash = song.fileHash
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.list_add_to_playlist)) },
        text = {
            Column {
                if (playlists.isEmpty()) {
                    Text(
                        text = stringResource(R.string.list_playlist_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                        items(playlists, key = { it.id }) { playlist ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        scope.launch {
                                            AppContainer.playlistRepository.addSongToPlaylist(playlist.id, playlistSong)
                                        }
                                        onDismiss()
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.QueueMusic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                androidx.compose.foundation.layout.Spacer(Modifier.padding(end = 12.dp))
                                Text(text = playlist.name, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
                androidx.compose.foundation.layout.Spacer(Modifier.padding(8.dp))
                Text(
                    text = stringResource(R.string.list_create_playlist),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                androidx.compose.material3.OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.list_playlist_name)) }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (newName.isNotBlank()) {
                    scope.launch {
                        val id = AppContainer.playlistRepository.createPlaylist(newName)
                        AppContainer.playlistRepository.addSongToPlaylist(id, playlistSong)
                    }
                }
                onDismiss()
            }) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
