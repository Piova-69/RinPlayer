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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
                        }
                    )
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = Destinations.Home.route,
                    modifier = Modifier.padding(innerPadding)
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

                // Mini player
                AnimatedVisibility(
                    visible = PlayerManager.currentSong.collectAsState().value != null && !showNowPlaying,
                    modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding()),
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut()
                ) {
                    MiniPlayer(
                        onExpand = { showNowPlaying = true }
                    )
                }
            }
        }

        // 全屏播放页
        AnimatedVisibility(
            visible = showNowPlaying,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            PlayerScreen(
                onClose = { showNowPlaying = false }
            )
        }
    }
}

@Composable
private fun BottomBar(
    currentDestination: NavDestination?,
    onSelect: (Destinations) -> Unit
) {
    val items = listOf(
        Destinations.Home to stringResource(R.string.nav_home),
        Destinations.Settings to stringResource(R.string.nav_settings)
    )
    NavigationBar {
        items.forEach { (dest, label) ->
            val selected = currentDestination?.route == dest.route
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(dest) },
                icon = {
                    if (dest is Destinations.Home) androidx.compose.material3.Icon(Icons.Filled.Home, contentDescription = label)
                    else androidx.compose.material3.Icon(Icons.Filled.Settings, contentDescription = label)
                },
                label = { Text(label) }
            )
        }
    }
}