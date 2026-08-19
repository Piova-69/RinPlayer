package com.rinplayer.app.ui.playlist

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.domain.model.AudioFile
import com.rinplayer.app.ui.components.AudioFileRow
import com.rinplayer.app.util.PlaybackLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 将存储在列表中的条目解析为 AudioFile（从数据库还原元数据；若缺失则用文件名兜底）。 */
internal suspend fun resolveAudioFile(
    uri: String,
    folderId: Long,
    relativePath: String,
    fileName: String,
    fileHash: String,
    durationMs: Long = 0L
): AudioFile {
    val fromDb = AppContainer.folderRepository.getAudioFileByUri(uri)
        ?: AppContainer.folderRepository.relocateByRelativePath(folderId, relativePath)
    return fromDb ?: AudioFile(
        uri = uri,
        folderId = folderId,
        relativePath = relativePath,
        fileName = fileName,
        fileHash = fileHash,
        title = fileName.substringBeforeLast('.'),
        artist = "",
        durationMs = durationMs,
        sizeBytes = 0,
        format = fileName.substringAfterLast('.', ""),
        bitrateKbps = 0,
        sampleRateHz = 0,
        mtime = 0L
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    val context = LocalContext.current
    val favorites by AppContainer.favoriteRepository.observeFavorites().collectAsState(initial = emptyList())
    var songs by remember { mutableStateOf<List<AudioFile>>(emptyList()) }

    LaunchedEffect(favorites) {
        songs = withContext(Dispatchers.IO) {
            favorites.map { fav ->
                resolveAudioFile(
                    uri = fav.uri,
                    folderId = fav.folderId,
                    relativePath = fav.relativePath,
                    fileName = fav.fileName,
                    fileHash = fav.fileHash
                )
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.list_favorites_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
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
                        }
                    )
                }
            }
        }
    }
}