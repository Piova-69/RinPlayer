package com.rinplayer.app.ui

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp
import com.rinplayer.app.util.CoverArt

/** 迷你播放器预留高度（照搬示例 LocalMiniPlayerHeight） */
val LocalMiniPlayerHeight = compositionLocalOf { 0.dp }
internal val LocalPlayingCover = compositionLocalOf<CoverArt?> { null }
internal val LocalAnimationsEnabled = compositionLocalOf { true }
