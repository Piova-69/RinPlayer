package com.rinplayer.app.ui.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.ui.LocalFolderScan
import com.rinplayer.app.domain.model.AudioFile
import com.rinplayer.app.ui.components.AudioFileRow
import com.rinplayer.app.util.PlaybackLauncher

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderDetailScreen(
    folderId: Long,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    val context = LocalContext.current
    val library by remember(folderId) { AppContainer.folderRepository.observeFolderAudio(folderId) }
        .collectAsState(initial = null)
    val songs = library.orEmpty()
    val progress by LocalFolderScan.current.progress.collectAsState()
    val scanning = progress?.takeIf { it.folderId == folderId }
    var songToAdd by remember { mutableStateOf<AudioFile?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    val folder by remember(folderId) { AppContainer.folderRepository.observeFolder(folderId) }
        .collectAsState(initial = null)

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(folder?.displayTitle ?: stringResource(R.string.folder_detail_title))
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (scanning != null) {
                        if (scanning.total > 0) {
                            Text(
                                stringResource(R.string.home_scan_progress, scanning.processed, scanning.total),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp))
                    } else if (folder != null) {
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.list_more))
                            }
                            com.rinplayer.app.ui.components.FolderMenu(
                                folder = folder!!,
                                expanded = showMenu,
                                onDismiss = { showMenu = false },
                                onDeleted = onBack
                            )
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
                windowInsets = WindowInsets(0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent
                )
            )
        }
    ) { padding ->
        if (library == null) {
            CircularProgressIndicator(modifier = Modifier.fillMaxSize().padding(padding))
        } else if (songs.isEmpty()) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(if (scanning != null) R.string.home_scanning else R.string.home_scan_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                itemsIndexed(songs, key = { _, song -> song.uri }) { index, song ->
                    AudioFileRow(
                        song = song,
                        onClick = {
                            PlaybackLauncher.play(context, songs, index)
                            onOpenPlayer()
                        },
                        trailing = {
                            IconButton(onClick = { songToAdd = song }) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.PlaylistAdd,
                                    contentDescription = stringResource(R.string.list_add_to_playlist)
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    songToAdd?.let { song ->
        com.rinplayer.app.ui.components.AddToPlaylistDialog(
            song = song,
            onDismiss = { songToAdd = null }
        )
    }
}
