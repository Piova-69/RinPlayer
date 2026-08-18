package com.rinplayer.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rinplayer.app.AppContainer
import com.rinplayer.app.core.player.PlayerManager
import com.rinplayer.app.R
import com.rinplayer.app.ui.home.HomeScreen
import com.rinplayer.app.ui.library.FolderDetailScreen
import com.rinplayer.app.ui.navigation.Destinations
import com.rinplayer.app.ui.player.PlayerScreen
import com.rinplayer.app.ui.playlist.FavoritesScreen
import com.rinplayer.app.ui.playlist.PlaylistDetailScreen
import com.rinplayer.app.ui.playlist.PlaylistsScreen
import com.rinplayer.app.ui.playlist.RecentScreen
import com.rinplayer.app.ui.settings.SettingsScreen
import com.rinplayer.app.ui.theme.RinTheme
import com.rinplayer.app.util.CoverArtColorCache
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild
import dev.chrisbanes.haze.HazeDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RinApp() {
    val context = LocalContext.current
    val navController = rememberNavController()

    // 主题设置
    val settingsRepo = AppContainer.settingsRepository
    val followSystemDark by settingsRepo.followSystemDarkFlow.collectAsState(initial = true)
    val forceDark by settingsRepo.forceDarkFlow.collectAsState(initial = false)
    val dynamicColor by settingsRepo.dynamicColorFlow.collectAsState(initial = true)
    val seedColor by settingsRepo.seedColorFlow.collectAsState(initial = "1B5E20")

    var showNowPlaying by rememberSaveable { mutableStateOf(false) }

    // 封面种子色：正在播放且有封面时，用封面主色作为播放页主题种子
    val scope = rememberCoroutineScope()
    val currentSongByCover by PlayerManager.currentSong.collectAsState()
    var coverSeedHex by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(currentSongByCover?.uri) {
        val uri = currentSongByCover?.uri
        coverSeedHex = null
        if (uri != null) {
            coverSeedHex = withContext(Dispatchers.IO) {
                CoverArtColorCache.seedColorHex(context, uri)
            }
        }
    }
    val playerSeedHex = coverSeedHex ?: seedColor
    val hazeState = remember { HazeState() }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    // 是否隐藏底部栏：播放页全屏时不显示
    val isBottomTab = currentDestination?.route in listOf(
        Destinations.Home.route,
        Destinations.Settings.route
    )

    RinTheme(
        followSystemDark = followSystemDark,
        forceDark = forceDark,
        dynamicColor = dynamicColor,
        seedColorHex = seedColor
    ) {
        // 迷你播放器可见时预留高度（照搬示例 LocalMiniPlayerHeight）
        val miniPlayerVisible = PlayerManager.currentSong.collectAsState().value != null && !showNowPlaying
        val reservedMiniPlayerHeight = if (miniPlayerVisible) MiniPlayerDefaults.Height else 0.dp
        CompositionLocalProvider(LocalMiniPlayerHeight provides reservedMiniPlayerHeight) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (isBottomTab && !showNowPlaying) {
                    BottomBar(
                        currentDestination = currentDestination,
                        onSelect = { dest ->
                            navController.navigate(dest.route) {
                                popUpTo(Destinations.Home.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        hazeState = hazeState
                    )
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = Destinations.Home.route,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .haze(
                            hazeState,
                            HazeStyle(
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0f),
                                blurRadius = 24.dp,
                                noiseFactor = HazeDefaults.noiseFactor
                            )
                        )
                ) {
                    composable(Destinations.Home.route) {
                        HomeScreen(
                            onOpenFolder = { folderId ->
                                navController.navigate(Destinations.FolderDetail.createRoute(folderId))
                            },
                            onOpenFavorites = { navController.navigate(Destinations.Favorites.route) },
                            onOpenRecent = { navController.navigate(Destinations.Recent.route) },
                            onOpenPlaylists = { navController.navigate(Destinations.Playlists.route) },
                            onOpenPlayer = { showNowPlaying = true },
                            onResumePlayback = {
                                showNowPlaying = true
                            }
                        )
                    }
                    composable(Destinations.Settings.route) {
                        SettingsScreen()
                    }
                    composable(
                        route = Destinations.FolderDetail.route,
                        arguments = listOf(navArgument("folderId") { type = androidx.navigation.NavType.LongType })
                    ) { entry ->
                        val folderId = entry.arguments?.getLong("folderId") ?: 0L
                        FolderDetailScreen(
                            folderId = folderId,
                            onBack = { navController.popBackStack() },
                            onOpenPlayer = { showNowPlaying = true }
                        )
                    }
                    composable(Destinations.Favorites.route) {
                        FavoritesScreen(
                            onBack = { navController.popBackStack() },
                            onOpenPlayer = { showNowPlaying = true }
                        )
                    }
                    composable(Destinations.Recent.route) {
                        RecentScreen(
                            onBack = { navController.popBackStack() },
                            onOpenPlayer = { showNowPlaying = true }
                        )
                    }
                    composable(Destinations.Playlists.route) {
                        PlaylistsScreen(
                            onBack = { navController.popBackStack() },
                            onOpenPlaylist = { id -> navController.navigate(Destinations.PlaylistDetail.createRoute(id)) }
                        )
                    }
                    composable(
                        route = Destinations.PlaylistDetail.route,
                        arguments = listOf(navArgument("playlistId") { type = androidx.navigation.NavType.LongType })
                    ) { entry ->
                        val playlistId = entry.arguments?.getLong("playlistId") ?: 0L
                        PlaylistDetailScreen(
                            playlistId = playlistId,
                            onBack = { navController.popBackStack() },
                            onOpenPlayer = { showNowPlaying = true }
                        )
                    }
                }

                // Mini player（照搬示例：底部对齐 + 滑入滑出）
                AnimatedVisibility(
                    visible = PlayerManager.currentSong.collectAsState().value != null && !showNowPlaying,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = innerPadding.calculateBottomPadding()),
                    enter = slideInVertically(tween(220, easing = FastOutSlowInEasing), initialOffsetY = { it / 2 }) + fadeIn(tween(180)),
                    exit = slideOutVertically(tween(180, easing = FastOutSlowInEasing), targetOffsetY = { it / 2 }) + fadeOut(tween(120))
                ) {
                    MiniPlayer(
                        onExpand = { showNowPlaying = true },
                        hazeState = hazeState
                    )
                }
            }
        }
        } // CompositionLocalProvider

        // 全屏播放页（强制深色 + 封面种子色 双层主题）
        AnimatedVisibility(
            visible = showNowPlaying,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            RinTheme(
                followSystemDark = false,
                forceDark = true,
                dynamicColor = false,
                seedColorHex = playerSeedHex
            ) {
                PlayerScreen(
                    onClose = { showNowPlaying = false }
                )
            }
        }
    }
}

@Composable
private fun BottomBar(
    currentDestination: NavDestination?,
    onSelect: (Destinations) -> Unit,
    hazeState: HazeState
) {
    val items = listOf(
        Destinations.Home to stringResource(R.string.nav_home),
        Destinations.Settings to stringResource(R.string.nav_settings)
    )
    NavigationBar(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        modifier = Modifier.hazeChild(state = hazeState)
    ) {
        items.forEach { (dest, label) ->
            val selected = currentDestination?.route == dest.route
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(dest) },
                icon = {
                    if (dest is Destinations.Home) androidx.compose.material3.Icon(Icons.Filled.Home, contentDescription = label)
                    else androidx.compose.material3.Icon(Icons.Filled.Settings, contentDescription = label)
                },
                label = { Text(label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}