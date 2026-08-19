package com.rinplayer.app.ui.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.data.db.entity.FolderEntity
import com.rinplayer.app.domain.model.AudioFile
import com.rinplayer.app.ui.components.performHapticFeedback
import com.rinplayer.app.util.PlaybackLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenFolder: (Long) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenRecent: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenPlayer: () -> Unit,
    onResumePlayback: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val homeViewModel: HomeViewModel = viewModel()
    val folders by homeViewModel.folders.collectAsState()
    val recentSongs by AppContainer.recentRepository.observeRecent().collectAsState(initial = emptyList())
    val lastPlayedUri by AppContainer.settingsRepository.lastPlayedUriFlow.collectAsState(initial = "")
    val lastPlayedPosition by AppContainer.settingsRepository.lastPlayedPositionFlow.collectAsState(initial = 0L)
    val lastPlayedDuration by AppContainer.settingsRepository.lastPlayedDurationFlow.collectAsState(initial = 0L)
    val currentSong by com.rinplayer.app.core.player.PlayerManager.currentSong.collectAsState()

    var scanningFolder by remember { mutableStateOf<FolderEntity?>(null) }
    var scanMessage by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    // 权限申请（读取媒体 + 通知）
    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    val permissionRequested by AppContainer.settingsRepository.storagePermissionRequestedFlow.collectAsState(initial = false)
    LaunchedEffect(permissionRequested) {
        if (!permissionRequested) {
            if (Build.VERSION.SDK_INT >= 33) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                storagePermissionLauncher.launch(Manifest.permission.READ_MEDIA_AUDIO)
            } else {
                storagePermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            AppContainer.settingsRepository.setStoragePermissionRequested(true)
        }
    }

    // SAF 文件夹授权
    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val folder = withContext(Dispatchers.IO) {
                    AppContainer.folderRepository.grantFolder(uri)
                }
                if (folder != null) {
                    scanningFolder = folder
                    val count = withContext(Dispatchers.IO) {
                        AppContainer.folderRepository.scanFolder(folder)
                    }
                    scanningFolder = null
                    scanMessage = context.getString(R.string.home_scan_done, count)
                    snackbarHostState.showSnackbar(scanMessage ?: "")
                }
            }
        }
    }

    // 继续播放：优先当前播放，否则最近播放
    val continueSong = remember(currentSong, recentSongs) {
        if (currentSong != null) currentSong
        else recentSongs.firstOrNull { it.uri == lastPlayedUri }?.let {
            AudioFile(
                uri = it.uri, folderId = it.folderId, relativePath = it.relativePath,
                fileName = it.fileName, fileHash = it.fileHash,
                title = it.fileName.substringBeforeLast('.'),
                artist = "", durationMs = lastPlayedDuration, sizeBytes = 0,
                format = it.fileName.substringAfterLast('.', ""), bitrateKbps = 0,
                sampleRateHz = 0, mtime = 0L
            )
        }
    }

    // 标题随滚动收起（照搬示例 exitUntilCollapsedScrollBehavior）
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.home_title)) },
                actions = {
                    if (scanningFolder != null) {
                        CircularProgressIndicator(modifier = Modifier.padding(end = 16.dp).size(24.dp))
                    } else {
                        FilledTonalButton(
                            onClick = { folderPicker.launch(null) },
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.home_add_folder))
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
                windowInsets = WindowInsets(0),
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            state = homeViewModel.listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 96.dp, start = 16.dp, end = 16.dp)
        ) {
            item { Spacer(Modifier.height(8.dp)) }

            // 继续播放卡片
            item {
                ContinueCard(
                    song = continueSong,
                    positionMs = if (currentSong?.uri == continueSong?.uri) {
                        com.rinplayer.app.core.player.PlayerManager.positionMs.collectAsState().value
                    } else lastPlayedPosition,
                    durationMs = continueSong?.durationMs ?: lastPlayedDuration,
                    onResume = {
                        val cs = continueSong
                        if (cs != null) {
                            scope.launch {
                                // 从所在文件夹恢复完整队列，保证切歌可用
                                val folderQueue = withContext(Dispatchers.IO) {
                                    AppContainer.folderRepository.getFolderAudio(cs.folderId)
                                }
                                val queue = folderQueue.ifEmpty { listOf(cs) }
                                val idx = queue.indexOfFirst { it.uri == cs.uri }.coerceAtLeast(0)
                                PlaybackLauncher.play(context, queue, idx)
                            }
                            onResumePlayback()
                        }
                    }
                )
            }

            item { Spacer(Modifier.height(20.dp)) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EntryCard(Icons.Filled.Favorite, stringResource(R.string.home_favorite), onOpenFavorites, Modifier.weight(1f))
                    EntryCard(Icons.Filled.History, stringResource(R.string.home_recent), onOpenRecent, Modifier.weight(1f))
                    EntryCard(Icons.AutoMirrored.Outlined.PlaylistPlay, stringResource(R.string.home_playlists), onOpenPlaylists, Modifier.weight(1f))
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
            item {
                SectionHeader(
                    icon = Icons.Filled.Folder,
                    title = stringResource(R.string.home_authorized_folders)
                )
                Spacer(Modifier.height(4.dp))
            }

            if (folders.isEmpty()) {
                item {
                    EmptyFolderState()
                }
            } else {
                // 两列网格（照搬示例 PlaylistCard 网格风格）
                items(folders.chunked(2), key = { it.first().id }) { rowFolders ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowFolders.forEach { folder ->
                            FolderGridCard(
                                folder = folder,
                                onClick = { onOpenFolder(folder.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowFolders.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/** 分区标题：图标 + 标题（照搬示例 SectionHeader） */
@Composable
private fun SectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ContinueCard(
    song: AudioFile?,
    positionMs: Long,
    durationMs: Long,
    onResume: () -> Unit
) {
    val context = LocalContext.current
    var cover by remember(song?.uri) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(song?.uri) {
        cover = if (song != null) {
            withContext(Dispatchers.IO) {
                com.rinplayer.app.util.MediaMetadataHelper.extractCoverFromUri(
                    context,
                    android.net.Uri.parse(song.uri)
                )
            }
        } else null
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = song != null, onClick = onResume),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                val bmp = cover
                if (bmp != null) {
                    androidx.compose.foundation.Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_continue_playing),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
                Spacer(Modifier.height(4.dp))
                if (song == null) {
                    Text(
                        text = stringResource(R.string.home_no_continue),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                } else {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (durationMs > 0) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.home_resume_position, formatTime(positionMs)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                    }
                }
            }
            Icon(
                imageVector = Icons.Outlined.PlayArrow,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun EntryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.56f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** 文件夹网格卡片（封面 + 底部右端横向三点菜单） */
@Composable
private fun FolderGridCard(
    folder: com.rinplayer.app.domain.model.Folder,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    Card(
        modifier = modifier
            .padding(vertical = 4.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.56f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            ) {
                com.rinplayer.app.ui.components.FolderCover(
                    coverUri = folder.coverUri,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 10,
                    iconSize = 40
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = folder.displayTitle,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.folder_audio_count, folder.audioCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                // 卡片右下角横向三点胶囊按钮（与"x个音频"对齐，底部阴影为横向胶囊状）
                Box {
                    Box(
                        modifier = Modifier
                            .shadow(
                                elevation = 3.dp,
                                shape = RoundedCornerShape(percent = 50),
                                clip = false,
                                ambientColor = Color.Black.copy(alpha = 0.4f),
                                spotColor = Color.Black.copy(alpha = 0.4f)
                            )
                            .clip(RoundedCornerShape(percent = 50))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable {
                                context.performHapticFeedback()
                                showMenu = true
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreHoriz,
                            contentDescription = stringResource(R.string.list_more),
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    com.rinplayer.app.ui.components.FolderMenu(
                        folder = folder,
                        expanded = showMenu,
                        onDismiss = { showMenu = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyFolderState() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.home_no_folders),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.home_add_folder_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = ms / 1000
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}