package com.rinplayer.app.ui.player

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.core.player.PlayerManager
import com.rinplayer.app.core.player.RepeatMode
import com.rinplayer.app.ui.components.HapticIconButton
import com.rinplayer.app.ui.components.formatDuration
import com.rinplayer.app.util.CoverArtColorCache
import com.rinplayer.app.util.MediaMetadataHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PlayerScreen(
    onClose: () -> Unit,
    viewModel: PlayerViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val song by PlayerManager.currentSong.collectAsState()
    val isPlaying by PlayerManager.isPlaying.collectAsState()
    val isBuffering by PlayerManager.isBuffering.collectAsState()
    val duration by PlayerManager.durationMs.collectAsState()
    val position by PlayerManager.positionMs.collectAsState()
    val repeatMode by PlayerManager.repeatMode.collectAsState()
    val shuffleEnabled by PlayerManager.shuffleEnabled.collectAsState()
    val speed by PlayerManager.playbackSpeed.collectAsState()

    val subtitleState by viewModel.subtitleState.collectAsState()

    val subtitleFontScale by AppContainer.settingsRepository.subtitleFontScaleFlow.collectAsState(initial = 1f)
    val subtitlePosition by AppContainer.settingsRepository.subtitlePositionFlow.collectAsState(initial = "bottom")
    val subtitleBgAlpha by AppContainer.settingsRepository.subtitleBgAlphaFlow.collectAsState(initial = 0f)
    val subtitleEnabled by AppContainer.settingsRepository.subtitleEnabledFlow.collectAsState(initial = true)
    val subtitleOffsetMs by AppContainer.settingsRepository.subtitleDefaultOffsetMsFlow.collectAsState(initial = 0L)
    val seekStep by AppContainer.settingsRepository.seekStepSecondsFlow.collectAsState(initial = 10)

    val currentIndex by PlayerManager.currentIndex.collectAsState()
    val isFavorite = remember(song?.uri) {
        mutableStateOf(false)
    }

    LaunchedEffect(song?.uri) {
        if (song != null) {
            isFavorite.value = AppContainer.favoriteRepository.isFavorite(song!!.uri)
            viewModel.onSongChanged()
        } else {
            viewModel.clear()
        }
    }

    // TXT 字幕：音频时长就绪后回填时间戳
    LaunchedEffect(duration) {
        if (duration > 0L) {
            viewModel.assignTxtTimestampsIfNeeded(duration)
        }
    }

    // 封面
    var coverBitmap by remember(song?.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(song?.uri) {
        val s = song ?: return@LaunchedEffect
        coverBitmap = withContext(Dispatchers.IO) {
            MediaMetadataHelper.extractCoverFromUri(context, android.net.Uri.parse(s.uri))
        }
    }

var showSpeedMenu by remember { mutableStateOf(false) }
    var showAddSubtitleDialog by remember { mutableStateOf(false) }
    var songToAdd by remember { mutableStateOf<com.rinplayer.app.domain.model.AudioFile?>(null) }
    var showTopMenu by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    val sleepTimerState by PlayerManager.sleepTimerManager.timerState.collectAsState()

    val subtitlePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.loadManual(uri)
        }
    }

    // 进度条拖动
    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderPosition by remember(song?.uri) { mutableFloatStateOf(position.toFloat()) }
    // 播放位置推进时不打断拖动：仅未拖拽时同步进度
    LaunchedEffect(position, isDraggingSlider) {
        if (!isDraggingSlider) {
            sliderPosition = position.toFloat()
        }
    }

    // 封面强调色（作为背景色）
    var coverAccent by remember(song?.uri) { mutableStateOf<Color?>(null) }
    LaunchedEffect(song?.uri) {
        val s = song ?: return@LaunchedEffect
        coverAccent = withContext(Dispatchers.IO) {
            CoverArtColorCache.seedColor(context, s.uri)?.let { Color(it) }
        }
    }
    // 背景：封面主色深色渐变；无封面用深色回退
    // 封面强调色与深色底混合为不透明色，避免半透明背景透出底层应用内容
    val bgTop = coverAccent?.let { accent ->
        Color(androidx.core.graphics.ColorUtils.blendARGB(accent.toArgb(), 0xFF121212.toInt(), 0.35f))
    } ?: Color(0xFF2A2A2A)
    val bgBottom = Color(0xFF121212)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        // 顶部栏（标题绝对居中，两侧按钮不影响居中）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Text(
                text = stringResource(R.string.player_now_playing),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.Center),
                color = Color.White
            )
            HapticIconButton(
                onClick = onClose,
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back), tint = Color.White)
            }
            Row(modifier = Modifier.align(Alignment.CenterEnd)) {
                HapticIconButton(onClick = {
                    val s = song ?: return@HapticIconButton
                    scope.launch {
                        if (isFavorite.value) {
                            AppContainer.favoriteRepository.removeFavorite(s.uri)
                            isFavorite.value = false
                        } else {
                            AppContainer.favoriteRepository.addFavorite(
                                com.rinplayer.app.domain.model.FavoriteSong(
                                    uri = s.uri, folderId = s.folderId,
                                    relativePath = s.relativePath, fileName = s.fileName, fileHash = s.fileHash
                                )
                            )
                            isFavorite.value = true
                        }
                    }
                }) {
                    Icon(
                        imageVector = if (isFavorite.value) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = stringResource(R.string.player_add_favorite),
                        tint = if (isFavorite.value) Color(0xFFFF5252) else Color.White
                    )
                }
                Box {
                    HapticIconButton(onClick = { showTopMenu = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.player_more_options), tint = Color.White)
                    }
                    DropdownMenu(
                        expanded = showTopMenu,
                        onDismissRequest = { showTopMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.player_add_subtitle)) },
                            onClick = {
                                showTopMenu = false
                                showAddSubtitleDialog = true
                            }
                        )
                        if (subtitleState.isManual) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.player_use_auto_subtitle)) },
                                onClick = {
                                    showTopMenu = false
                                    viewModel.clearManualSelection()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.list_add_to_playlist)) },
                            onClick = {
                                showTopMenu = false
                                songToAdd = song
                            }
                        )
                    }
                }
            }
        }

        // 封面 + 标题 + 艺术家（上，封面缩小给字幕更多空间）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(170.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val bmp = coverBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = song?.title,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(72.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = song?.title ?: stringResource(R.string.player_unknown_title),
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = Color.White
            )
            Text(
                text = song?.artist?.ifBlank { null } ?: stringResource(R.string.player_unknown_artist),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.weight(0.2f))

        // 字幕区（中，占据主要空间）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (subtitleEnabled) {
                SubtitleContainer(
                    position = subtitlePosition,
                    lines = subtitleState.lines,
                    positionMs = position,
                    offsetMs = subtitleOffsetMs,
                    fontSizeScale = subtitleFontScale,
                    textColor = Color.White,
                    bgAlpha = subtitleBgAlpha,
                    emptyText = subtitleState.error ?: stringResource(R.string.player_no_subtitle),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Spacer(Modifier.weight(0.2f))

        // 进度条 + 时间（下）
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            com.rinplayer.app.ui.components.WaveformSlider(
                value = if (duration > 0) (sliderPosition / duration.toFloat()).coerceIn(0f, 1f) else 0f,
                onValueChangeStarted = { isDraggingSlider = true },
                onValueChange = { fraction -> sliderPosition = fraction * duration.toFloat() },
                onValueChangeFinished = {
                    isDraggingSlider = false
                    PlayerManager.seekTo(sliderPosition.toLong())
                },
                onValueChangeCanceled = {
                    isDraggingSlider = false
                    sliderPosition = position.toFloat()
                },
                isPlaying = isPlaying && !isBuffering,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDuration(position),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
                Text(
                    text = "-${formatDuration((duration - position).coerceAtLeast(0L))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
            Spacer(Modifier.height(8.dp))

// 控制按钮行
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 循环/随机合并按钮：OFF → 列表循环 → 单曲循环 → 随机 → OFF…
                HapticIconButton(onClick = { cyclePlaybackMode() }) {
                    Icon(
                        imageVector = when {
                            shuffleEnabled -> Icons.Outlined.Shuffle
                            repeatMode == RepeatMode.ONE -> Icons.Filled.RepeatOne
                            else -> Icons.Filled.Repeat
                        },
                        contentDescription = stringResource(R.string.player_repeat_off),
                        tint = if (shuffleEnabled || repeatMode != RepeatMode.OFF) Color.White else Color.White.copy(alpha = 0.7f)
                    )
                }
                HapticIconButton(onClick = { PlayerManager.previous() }) {
                    Icon(Icons.Outlined.SkipPrevious, contentDescription = stringResource(R.string.action_previous), modifier = Modifier.size(32.dp), tint = Color.White)
                }
                HapticIconButton(
                    onClick = { PlayerManager.togglePlayPause() },
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(36.dp))
                        .background(Color.White.copy(alpha = 0.25f))
                ) {
                    if (isBuffering) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = stringResource(if (isPlaying) R.string.action_pause else R.string.action_play),
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                HapticIconButton(onClick = { PlayerManager.next() }) {
                    Icon(Icons.Outlined.SkipNext, contentDescription = stringResource(R.string.action_next), modifier = Modifier.size(32.dp), tint = Color.White)
                }
                // 倍速按钮 + 上方弹出的菜单
                Box {
                    HapticIconButton(onClick = { showSpeedMenu = true }) {
                        Text(
                            text = "x${speed}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                    DropdownMenu(
                        expanded = showSpeedMenu,
                        onDismissRequest = { showSpeedMenu = false },
                        offset = androidx.compose.ui.unit.DpOffset(0.dp, (-130).dp)
                    ) {
                        listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s ->
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.player_speed, s.toString())) },
                                onClick = {
                                    PlayerManager.setPlaybackSpeed(s)
                                    showSpeedMenu = false
                                }
                            )
                        }
                    }
                }
            }

            // 第二行控制：睡眠定时 + 快进快退 + 加入播放列表
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HapticIconButton(onClick = { showSleepTimerDialog = true }) {
                    Icon(
                        imageVector = Icons.Outlined.Timer,
                        contentDescription = stringResource(R.string.player_sleep_timer),
                        tint = if (sleepTimerState.isActive) Color.White else Color.White.copy(alpha = 0.7f)
                    )
                }
                HapticIconButton(onClick = { PlayerManager.seekBackward(seekStep) }) {
                    Icon(Icons.Outlined.FastRewind, contentDescription = stringResource(R.string.player_seek_backward, seekStep), tint = Color.White)
                }
                HapticIconButton(onClick = { PlayerManager.seekForward(seekStep) }) {
                    Icon(Icons.Outlined.FastForward, contentDescription = stringResource(R.string.player_seek_forward, seekStep), tint = Color.White)
                }
                HapticIconButton(onClick = { songToAdd = song }) {
                    Icon(Icons.AutoMirrored.Outlined.PlaylistAdd, contentDescription = stringResource(R.string.list_add_to_playlist), tint = Color.White)
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }

// 加入播放列表
    songToAdd?.let { s ->
        com.rinplayer.app.ui.components.AddToPlaylistDialog(
            song = s,
            onDismiss = { songToAdd = null }
        )
    }

    // 手动添加字幕对话框
    if (showAddSubtitleDialog) {
        AlertDialog(
            onDismissRequest = { showAddSubtitleDialog = false },
            title = { Text(stringResource(R.string.player_add_subtitle)) },
            text = {
                Text(
                    text = stringResource(R.string.player_add_subtitle_hint),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showAddSubtitleDialog = false
                    // 使用 "*/*" 让 .lrc/.vtt/.txt 等所有文件可选（这些格式常无标准 MIME）
                    subtitlePicker.launch(arrayOf("*/*"))
                }) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
dismissButton = {
                TextButton(onClick = { showAddSubtitleDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // 睡眠定时对话框
    if (showSleepTimerDialog) {
        SleepTimerDialog(
            timerState = sleepTimerState,
            onDismiss = { showSleepTimerDialog = false }
        )
    }
}

/** 循环/随机合并按钮的循环逻辑：OFF → 列表循环 → 单曲循环 → 随机 → OFF… */
private fun cyclePlaybackMode() {
    if (PlayerManager.shuffleEnabled.value) {
        PlayerManager.setShuffle(false)
        PlayerManager.setRepeatMode(RepeatMode.ALL)
    } else {
        when (PlayerManager.repeatMode.value) {
            RepeatMode.OFF -> PlayerManager.setRepeatMode(RepeatMode.ALL)
            RepeatMode.ALL -> PlayerManager.setRepeatMode(RepeatMode.ONE)
            RepeatMode.ONE -> {
                PlayerManager.setRepeatMode(RepeatMode.ALL)
                PlayerManager.setShuffle(true)
            }
        }
    }
}

/** 睡眠定时对话框（倒计时 / 播完当前 / 播完队列 / 取消） */
@Composable
private fun SleepTimerDialog(
    timerState: com.rinplayer.app.core.player.SleepTimerState,
    onDismiss: () -> Unit
) {
    val manager = PlayerManager.sleepTimerManager
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sleep_timer_title)) },
        text = {
            Column {
                if (timerState.isActive) {
                    Text(
                        text = when (timerState.mode) {
                            com.rinplayer.app.core.player.SleepTimerMode.COUNTDOWN ->
                                stringResource(R.string.sleep_timer_minutes, (timerState.remainingMs / 60000L).toInt())
                            com.rinplayer.app.core.player.SleepTimerMode.FINISH_CURRENT ->
                                stringResource(R.string.sleep_timer_finish_current)
                            com.rinplayer.app.core.player.SleepTimerMode.FINISH_PLAYLIST ->
                                stringResource(R.string.sleep_timer_finish_playlist)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
                }
                listOf(15, 30, 45, 60, 90, 120).forEach { minutes ->
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                manager.startCountdown(minutes)
                                onDismiss()
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.sleep_timer_minutes, minutes),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            manager.startFinishCurrent()
                            onDismiss()
                        }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.sleep_timer_finish_current),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            manager.startFinishPlaylist()
                            onDismiss()
                        }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.sleep_timer_finish_playlist),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                if (timerState.isActive) {
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                manager.cancel()
                                onDismiss()
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.sleep_timer_cancel),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}