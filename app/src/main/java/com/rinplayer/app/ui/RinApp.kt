package com.rinplayer.app.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rinplayer.app.AppContainer
import com.rinplayer.app.AppTheme
import com.rinplayer.app.core.player.PlayerManager
import com.rinplayer.app.R
import com.rinplayer.app.ui.components.ThemeRevealOverlay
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
import com.rinplayer.app.ui.components.rememberAudioCover
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild
import dev.chrisbanes.haze.HazeDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun RinApp() {
    val context = LocalContext.current
    val navController = rememberNavController()
    val scanner: FolderScanViewModel = viewModel()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(scanner) {
        scanner.results.collect { notice ->
            val retry = notice.retryFolderId
            val result = snackbar.showSnackbar(
                message = notice.text,
                actionLabel = retry?.let { context.getString(R.string.action_retry) },
                duration = androidx.compose.material3.SnackbarDuration.Short
            )
            if (retry != null && result == SnackbarResult.ActionPerformed) scanner.refresh(retry)
        }
    }

    // 主题设置
    val settingsRepo = AppContainer.settingsRepository
    val animationsEnabled by settingsRepo.animationsEnabledFlow.collectAsState(initial = true)
    val followSystemDark by settingsRepo.followSystemDarkFlow.collectAsState(initial = true)
    val forceDark by settingsRepo.forceDarkFlow.collectAsState(initial = false)
    val dynamicColor by settingsRepo.dynamicColorFlow.collectAsState(initial = true)
    val seedColor by settingsRepo.seedColorFlow.collectAsState(initial = "1B5E20")
    val paletteStyleValue by settingsRepo.paletteStyleFlow.collectAsState(initial = "TonalSpot")
    val paletteStyle = remember(paletteStyleValue) {
        runCatching { com.materialkolor.PaletteStyle.valueOf(paletteStyleValue) }
            .getOrDefault(com.materialkolor.PaletteStyle.TonalSpot)
    }

    var showNowPlaying by rememberSaveable { mutableStateOf(false) }

    // 主题切换 reveal 动画状态（照搬示例 requestThemeModeChange）
    val scope = rememberCoroutineScope()
    var themeRevealSnapshot by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var themeRevealOriginWindow by remember { mutableStateOf<Offset?>(null) }
    var themeRevealStartRadiusPx by remember { mutableFloatStateOf(0f) }
    var themeRevealFallbackColorArgb by remember { mutableStateOf<Int?>(null) }
    var themeRevealCaptureInFlight by remember { mutableStateOf(false) }
    val systemDark = isSystemInDarkTheme()
    val isDark = when {
        forceDark -> true
        followSystemDark -> systemDark
        else -> false
    }

    // 状态栏/导航栏图标颜色跟随应用主题（浅色=深色图标，深色=浅色图标）
    // 全屏播放页恒为深色，打开时图标固定为浅色
    val activity = context as? android.app.Activity
    SideEffect {
        val window = activity?.window ?: return@SideEffect
        val useDarkIcons = !isDark && !showNowPlaying
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = useDarkIcons
        controller.isAppearanceLightNavigationBars = useDarkIcons
    }

    val currentThemeBackgroundArgb = MaterialTheme.colorScheme.background.toArgb()

    fun requestThemeToggle(originInWindow: Offset, startRadiusPx: Float) {
        if (themeRevealCaptureInFlight || themeRevealOriginWindow != null) return
        val targetDark = !isDark
        if (!animationsEnabled) {
            scope.launch {
                settingsRepo.setForceDark(targetDark)
                if (!targetDark) settingsRepo.setFollowSystemDark(false)
            }
            return
        }
        themeRevealCaptureInFlight = true
        val captureView = activity?.window?.decorView?.rootView ?: android.view.View(context)
        scope.launch {
            awaitStableDraw(captureView)
            val snapshot = runCatching {
                captureThemeRevealSnapshot(activity, captureView)
            }.getOrNull()
            themeRevealCaptureInFlight = false
            themeRevealSnapshot = snapshot
            themeRevealFallbackColorArgb = currentThemeBackgroundArgb
            themeRevealOriginWindow = originInWindow
            themeRevealStartRadiusPx = startRadiusPx.coerceAtLeast(1f)
            if (targetDark) {
                settingsRepo.setForceDark(true)
            } else {
                settingsRepo.setForceDark(false)
                settingsRepo.setFollowSystemDark(false)
            }
        }
    }

    fun clearThemeRevealState() {
        themeRevealSnapshot = null
        themeRevealOriginWindow = null
        themeRevealStartRadiusPx = 0f
        themeRevealFallbackColorArgb = null
    }

    val currentSong by PlayerManager.currentSong.collectAsState()
    val artwork = rememberAudioCover(currentSong?.uri, color = true)
    val coverSeedHex = artwork?.seed?.let { "%06X".format(it and 0xFFFFFF) }
    val effectiveSeedHex = if (dynamicColor) (coverSeedHex ?: seedColor) else seedColor
    val hazeState = remember { HazeState() }

    // 自定义背景
    val backgroundImageUri by settingsRepo.backgroundImageUriFlow.collectAsState(initial = null)
    val backgroundImageBlur by settingsRepo.backgroundImageBlurFlow.collectAsState(initial = 0f)
    val backgroundImageAlpha by settingsRepo.backgroundImageAlphaFlow.collectAsState(initial = 0.3f)

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    // 底部栏：除全屏播放页外所有页面显示（子页面也保留主页/设置导航）
    val isBottomTab = currentDestination?.route != null

    RinTheme(
        followSystemDark = followSystemDark,
        forceDark = forceDark,
        dynamicColor = false,
        seedColorHex = effectiveSeedHex,
        paletteStyle = paletteStyle
    ) {
        // 发布当前主题主色，供悬浮字幕窗等非 Compose 场景使用
        val currentPrimaryArgb = MaterialTheme.colorScheme.primary.toArgb()
        SideEffect {
            AppTheme.setPrimary(currentPrimaryArgb)
        }
        Box(modifier = Modifier.fillMaxSize()) {
            // 自定义背景层（haze 源之一，照搬示例）
            val backgroundModifier = if (backgroundImageUri == null) {
                Modifier
            } else Modifier
                .haze(
                    hazeState,
                    HazeStyle(
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0f),
                        blurRadius = 30.dp,
                        noiseFactor = HazeDefaults.noiseFactor
                    )
                )
            CustomBackground(
                imageUri = backgroundImageUri,
                blur = backgroundImageBlur,
                alpha = backgroundImageAlpha,
                modifier = backgroundModifier
            )

            // 迷你播放器可见时预留高度（照搬示例 LocalMiniPlayerHeight）
            val miniPlayerVisible = currentSong != null && !showNowPlaying
            val reservedMiniPlayerHeight = if (miniPlayerVisible) MiniPlayerDefaults.Height else 0.dp
            CompositionLocalProvider(
                LocalMiniPlayerHeight provides reservedMiniPlayerHeight,
                LocalAnimationsEnabled provides animationsEnabled,
                LocalFolderScan provides scanner,
                LocalPlayingCover provides artwork
            ) {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = reservedMiniPlayerHeight)) },
                    containerColor = if (backgroundImageUri == null) {
                        MaterialTheme.colorScheme.background
                    } else Color.Transparent,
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
                            enterTransition = { if (animationsEnabled) fadeIn() else EnterTransition.None },
                            exitTransition = { if (animationsEnabled) fadeOut() else ExitTransition.None },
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
                                    onOpenPlayer = { showNowPlaying = true }
                                )
                            }
                            composable(Destinations.Settings.route) {
                                SettingsScreen(
                                    isDarkTheme = isDark,
                                    onThemeToggleRequest = ::requestThemeToggle
                                )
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
                            visible = miniPlayerVisible,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(bottom = innerPadding.calculateBottomPadding()),
                            enter = if (animationsEnabled) slideInVertically(tween(220, easing = FastOutSlowInEasing), initialOffsetY = { it / 2 }) + fadeIn(tween(180)) else EnterTransition.None,
                            exit = if (animationsEnabled) slideOutVertically(tween(180, easing = FastOutSlowInEasing), targetOffsetY = { it / 2 }) + fadeOut(tween(120)) else ExitTransition.None
                        ) {
                            MiniPlayer(
                                onExpand = { showNowPlaying = true },
                                hazeState = hazeState
                            )
                        }
                    }
                }

                // 全屏播放页（强制深色 + 封面种子色 双层主题）
                AnimatedVisibility(
                    visible = showNowPlaying,
                    enter = if (animationsEnabled) slideInVertically { it } + fadeIn() else EnterTransition.None,
                    exit = if (animationsEnabled) slideOutVertically { it } + fadeOut() else ExitTransition.None
                ) {
                    RinTheme(
                        followSystemDark = false,
                        forceDark = true,
                        dynamicColor = false,
                        seedColorHex = effectiveSeedHex,
                        paletteStyle = paletteStyle
                    ) {
                        PlayerScreen(
                            onClose = { showNowPlaying = false }
                        )
                    }
                }
            }

            // 主题切换圆形揭示动画覆盖层（最上层）
            themeRevealOriginWindow?.let { origin ->
                ThemeRevealOverlay(
                    snapshot = themeRevealSnapshot,
                    fallbackColor = themeRevealFallbackColorArgb?.let(::Color) ?: Color.Black,
                    originInWindow = origin,
                    startRadiusPx = themeRevealStartRadiusPx,
                    onFinished = { clearThemeRevealState() }
                )
            }
        } // Box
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

// ---- 主题切换 reveal 截屏工具（照搬示例 NeriApp） ----

private const val THEME_REVEAL_SNAPSHOT_MAX_DIMENSION_PX = 1080
private const val THEME_REVEAL_STABLE_DRAW_PASSES = 1
private val THEME_REVEAL_SNAPSHOT_CONFIG = android.graphics.Bitmap.Config.RGB_565

private data class ThemeRevealSnapshotDimensions(
    val width: Int,
    val height: Int
)

private fun resolveThemeRevealSnapshotDimensions(
    width: Int,
    height: Int,
    maxDimensionPx: Int = THEME_REVEAL_SNAPSHOT_MAX_DIMENSION_PX
): ThemeRevealSnapshotDimensions {
    val safeWidth = width.coerceAtLeast(1)
    val safeHeight = height.coerceAtLeast(1)
    val maxDimension = maxOf(safeWidth, safeHeight)
    val downsampleRatio = (maxDimension.toFloat() / maxDimensionPx)
        .coerceAtLeast(1f)
    return ThemeRevealSnapshotDimensions(
        width = (safeWidth / downsampleRatio).roundToInt().coerceAtLeast(1),
        height = (safeHeight / downsampleRatio).roundToInt().coerceAtLeast(1)
    )
}

private fun android.view.View.drawScaledThemeRevealBitmap(): android.graphics.Bitmap? {
    if (width <= 0 || height <= 0) {
        return null
    }
    val snapshotDimensions = resolveThemeRevealSnapshotDimensions(
        width = width,
        height = height
    )
    return runCatching {
        androidx.core.graphics.createBitmap(
            snapshotDimensions.width,
            snapshotDimensions.height,
            THEME_REVEAL_SNAPSHOT_CONFIG
        ).also { bitmap ->
            val canvas = android.graphics.Canvas(bitmap)
            canvas.scale(
                snapshotDimensions.width.toFloat() / width.toFloat(),
                snapshotDimensions.height.toFloat() / height.toFloat()
            )
            draw(canvas)
        }
    }.getOrNull()
}

private suspend fun captureThemeRevealSnapshot(
    activity: android.app.Activity?,
    fallbackView: android.view.View
): androidx.compose.ui.graphics.ImageBitmap? {
    val windowBitmap = activity?.let { currentActivity ->
        kotlinx.coroutines.suspendCancellableCoroutine<android.graphics.Bitmap?> { continuation ->
            val decorView = currentActivity.window.decorView
            if (decorView.width <= 0 || decorView.height <= 0) {
                continuation.resumeWith(Result.success(null))
                return@suspendCancellableCoroutine
            }

            val snapshotDimensions = resolveThemeRevealSnapshotDimensions(
                width = decorView.width,
                height = decorView.height
            )
            val bitmap = androidx.core.graphics.createBitmap(
                snapshotDimensions.width,
                snapshotDimensions.height,
                THEME_REVEAL_SNAPSHOT_CONFIG
            )

            android.view.PixelCopy.request(
                currentActivity.window,
                bitmap,
                { result ->
                    continuation.resumeWith(Result.success(if (result == android.view.PixelCopy.SUCCESS) bitmap else null))
                },
                android.os.Handler(android.os.Looper.getMainLooper())
            )
        }
    }

    return windowBitmap?.asImageBitmap() ?: captureThemeRevealFallbackSnapshot(fallbackView)
}

private suspend fun captureThemeRevealFallbackSnapshot(view: android.view.View): androidx.compose.ui.graphics.ImageBitmap? {
    return withContext(Dispatchers.Main.immediate) {
        runCatching {
            if (view.width > 0 && view.height > 0) {
                view.drawScaledThemeRevealBitmap()?.asImageBitmap()
            } else {
                null
            }
        }.getOrNull()
    }
}

private suspend fun awaitNextDraw(view: android.view.View) {
    if (!view.isAttachedToWindow || view.width <= 0 || view.height <= 0) {
        return
    }

    kotlinx.coroutines.withTimeoutOrNull(120L) {
        kotlinx.coroutines.suspendCancellableCoroutine<Unit> { continuation ->
            val observer = view.viewTreeObserver
            var handled = false
            val drawListener = object : android.view.ViewTreeObserver.OnDrawListener {
                override fun onDraw() {
                    if (handled) return
                    handled = true
                    view.post {
                        if (observer.isAlive) {
                            observer.removeOnDrawListener(this)
                        }
                        if (continuation.isActive) {
                            continuation.resumeWith(Result.success(Unit))
                        }
                    }
                }
            }

            observer.addOnDrawListener(drawListener)
            continuation.invokeOnCancellation { _ ->
                if (handled) {
                    return@invokeOnCancellation
                }
                handled = true
                view.post {
                    if (observer.isAlive) {
                        observer.removeOnDrawListener(drawListener)
                    }
                }
            }
            view.invalidate()
        }
    }
}

private suspend fun awaitStableDraw(view: android.view.View) {
    repeat(THEME_REVEAL_STABLE_DRAW_PASSES) {
        awaitNextDraw(view)
    }
}
