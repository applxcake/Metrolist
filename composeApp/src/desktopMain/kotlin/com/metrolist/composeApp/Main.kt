/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class,
    ExperimentalFoundationApi::class,
)

package com.metrolist.composeApp
import com.metrolist.shared.settings.Settings
import com.metrolist.composeApp.state.HomeState
import com.metrolist.composeApp.state.PlayerState
import com.metrolist.composeApp.state.AppState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowScope
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.metrolist.shared.settings.AppLayout
import com.metrolist.composeApp.state.AuthState
import com.metrolist.composeApp.state.AuthCallbacks
import com.metrolist.shared.settings.ThemeMode
import com.metrolist.shared.model.HomePageData

import com.metrolist.composeApp.ui.components.FullscreenPlayerView
import com.metrolist.composeApp.ui.components.MiniplayerWindow
import com.metrolist.composeApp.ui.layouts.ComfortableLayout
import com.metrolist.composeApp.ui.layouts.DynamicLayout
import com.metrolist.composeApp.ui.layouts.ExpressLayout
import com.metrolist.composeApp.ui.layouts.FocusedLayout
import com.metrolist.composeApp.ui.screens.settings.ApplicationLogsDialog
import com.metrolist.composeApp.ui.screens.settings.IntegrationsOverlay
import com.metrolist.composeApp.ui.theme.MetrolistTheme
import com.metrolist.composeApp.utils.ComposeTrayManager
import com.metrolist.composeApp.utils.WaylandScale
import com.metrolist.composeApp.utils.AppLogger
import com.metrolist.composeApp.utils.MemoryMonitor
import com.metrolist.composeApp.utils.ThemeUtils
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.api.lastfm.LastFM
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.awt.KeyboardFocusManager
import java.awt.event.KeyEvent as AwtKeyEvent
import com.metrolist.composeApp.state.UiState
import com.metrolist.composeApp.ui.components.FloatingSearchOverlay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

@Composable
fun WindowScope.App(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    isLinux: Boolean = false,
) {
    MetrolistTheme(seedColor = UiState.seedColor) {
        val colorScheme = MaterialTheme.colorScheme
        val rootFocusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) { rootFocusRequester.requestFocus() }
        LaunchedEffect(colorScheme) {
            try {
                val bg = colorScheme.background.toArgb()
                val fg = colorScheme.onSurface.toArgb()
                val border = colorScheme.outline.toArgb()
                val dark = colorScheme.background.luminance() < 0.5f
                ComposeTrayManager.setThemeColors(bg, fg, border, dark)
                if (!isLinux) {
                    window.background = colorScheme.background.toAwtColor()
                }
            } catch (_: Exception) {
            }
        }
        LaunchedEffect(UiState.showFloatingSearch) { if (!UiState.showFloatingSearch) rootFocusRequester.requestFocus() }
        val windowCornerRadius = if (UiState.isMaximized || Settings.shared.enableSystemWindowFrame) 0.dp else 12.dp
        val outlineColor =
            if (!UiState.isMaximized) {
                if (isLinux) {
                    if (UiState.isWindowFocused) {
                        colorScheme.outlineVariant
                    } else {
                        colorScheme.outlineVariant.copy(
                            alpha = 0.5f,
                        )
                    }
                } else {
                    if (UiState.isWindowFocused) colorScheme.primary.copy(alpha = 0.15f) else Color.Transparent
                }
            } else {
                Color.Transparent
            }
        Box(
            modifier =
                    Modifier
                        .fillMaxSize()
                        .focusRequester(rootFocusRequester)
                        .focusable()
                        .clip(RoundedCornerShape(windowCornerRadius)),
        ) {
            if (UiState.showIntegrationsSettings) {
                IntegrationsOverlay(colorScheme)
            }
            if (UiState.showLogViewer) {
                ApplicationLogsDialog(onDismiss = { UiState.showLogViewer = false })
            }
            Surface(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown) {
                                if ((event.isCtrlPressed || event.isMetaPressed) && event.isShiftPressed && event.key == Key.L) {
                                    UiState.showLogViewer = true
                                    true
                                } else
                                if ((event.isCtrlPressed || event.isMetaPressed) && event.key == Key.K) {
                                    UiState.showFloatingSearch = !UiState.showFloatingSearch
                                    true
                                } else
                                if (UiState.isSearchFocused) {
                                    false
                                } else {
                                    when (event.key) {
                                        Key.Spacebar -> {
                                            PlayerState.togglePlay()
                                            true
                                        }

                                        Key.DirectionRight, Key.MediaNext -> {
                                            PlayerState.skipNext()
                                            true
                                        }

                                        Key.DirectionLeft, Key.MediaPrevious -> {
                                            PlayerState.skipPrevious()
                                            true
                                        }

                                        Key.M -> {
                                            if (PlayerState.volume > 0) {
                                                PlayerState.player.setVolume(0)
                                            } else {
                                                PlayerState.player.setVolume(50)
                                            }
                                            true
                                        }

                                        Key.S -> {
                                            PlayerState.shuffleEnabled = !PlayerState.shuffleEnabled
                                            true
                                        }

                                        Key.R -> {
                                            PlayerState.cycleRepeatMode()
                                            true
                                        }

                                        Key.F -> {
                                            PlayerState.isExpanded = !PlayerState.isExpanded
                                            true
                                        }

                                        Key.L -> {
                                            UiState.showLyricsDrawer = !UiState.showLyricsDrawer
                                            true
                                        }

                                        Key.Q -> {
                                            UiState.showPersistentPlayerDrawer = !UiState.showPersistentPlayerDrawer
                                            true
                                        }

                                        Key.Equals, Key.Plus -> {
                                            PlayerState.volume = (PlayerState.volume + 0.1f).coerceIn(0f, 1f)
                                            PlayerState.player.setVolume((PlayerState.volume * 100).toInt())
                                            true
                                        }

                                        Key.Minus -> {
                                            PlayerState.volume = (PlayerState.volume - 0.1f).coerceIn(0f, 1f)
                                            PlayerState.player.setVolume((PlayerState.volume * 100).toInt())
                                            true
                                        }

                                        else -> {
                                            false
                                        }
                                    }
                                }
                            } else {
                                false
                            }
                        },
                color = colorScheme.background,
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .border(
                                    if (UiState.isMaximized || Settings.shared.enableSystemWindowFrame) 0.dp else 1.dp,
                                    outlineColor,
                                    RoundedCornerShape(windowCornerRadius),
                                ),
                    ) {
                        when (Settings.shared.appLayout) {
                            com.metrolist.shared.settings.AppLayout.COMFORTABLE -> ComfortableLayout(onClose, onMinimize, onMaximize)
                            com.metrolist.shared.settings.AppLayout.FOCUSED -> FocusedLayout(onClose, onMinimize, onMaximize)
                            com.metrolist.shared.settings.AppLayout.DYNAMIC -> DynamicLayout(onClose, onMinimize, onMaximize)
                            else -> ExpressLayout(onClose, onMinimize, onMaximize)
                        }
                    }
                }
            }

            if (PlayerState.currentTrack != null && PlayerState.isExpanded) {
                Box(modifier = Modifier.fillMaxSize()) {
                    FullscreenPlayerView(
                        seedColor = UiState.seedColor,
                        onMinimize = {
                            println("DEBUG: Minimize button clicked")
                            onMinimize()
                        },
                        onMaximize = {
                            println("DEBUG: Maximize button clicked")
                            onMaximize()
                        },
                        onFocus = {
                            println("DEBUG: Focus button clicked")
                            try {
                                window.toFront()
                                window.requestFocus()
                            } catch (e: Exception) {
                                println("Could not bring window to front: ${e.message}")
                            }
                        },
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = UiState.showFloatingSearch,
            enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 1.05f, animationSpec = tween(280, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.95f, animationSpec = tween(120)),
        ) {
            FloatingSearchOverlay(
                colorScheme = colorScheme,
                onDismiss = { UiState.showFloatingSearch = false },
            )
        }
    }
}

private fun saveWindowState(state: WindowState) {
    Settings.shared.windowPlacement = state.placement.name

    if (state.position is WindowPosition.Absolute) {
        Settings.shared.windowX = state.position.x.value.toInt()
        Settings.shared.windowY = state.position.y.value.toInt()
    }

    Settings.shared.savedWidth = state.size.width.value.toInt()
    Settings.shared.savedHeight = state.size.height.value.toInt()
}

private fun Color.toAwtColor(): java.awt.Color =
    java.awt.Color(red, green, blue, alpha)

fun main() {
    val isLinux = System.getProperty("os.name").contains("Linux", ignoreCase = true)

    // Apply Wayland scale detection for Linux
    if (isLinux) {
        WaylandScale.detectAndApply()
    }

    // Initialize logging
    val appScope = CoroutineScope(Dispatchers.Main)
    AppLogger.initialize(appScope)
    AppLogger.setEnabled(Settings.shared.enableLogging)
    // Add a global AWT key dispatcher as a reliable fallback for global shortcuts
    try {
        val kfm = KeyboardFocusManager.getCurrentKeyboardFocusManager()
        kfm.addKeyEventDispatcher { ev ->
            if (ev.id == AwtKeyEvent.KEY_PRESSED) {
                val ctrl = ev.isControlDown
                val meta = ev.isMetaDown
                val shift = ev.isShiftDown
                println("DEBUG: AWT key ${ev.keyCode}, ctrl=$ctrl, meta=$meta, shift=$shift")
                if ((ctrl || meta) && shift && ev.keyCode == AwtKeyEvent.VK_L) {
                    println("DEBUG: Shortcut detected, opening log viewer")
                    UiState.showLogViewer = true
                    return@addKeyEventDispatcher true
                }
            }
            return@addKeyEventDispatcher false
        }
    } catch (_: Exception) {
    }
    AppLogger.info("Main", "Metrolist starting up")
    AppLogger.info("Main", "OS: ${System.getProperty("os.name")}")
    AppLogger.info("Main", "Java Version: ${System.getProperty("java.version")}")
    AppLogger.info("Main", "App Version: ${BuildConfig.APP_VERSION}")

    // Initialize memory monitoring
    MemoryMonitor.initialize(appScope)

    // Initialize theme detection
    ThemeUtils

    org.koin.core.context.startKoin {
        modules(
            com.metrolist.shared.state.coreModule,
            com.metrolist.shared.youtube.di.sharedModule,
            com.metrolist.composeApp.di.composeStateModule,
        )
    }

    LastFM.initialize(
        apiKey = BuildConfig.LASTFM_API_KEY,
        secret = BuildConfig.LASTFM_SECRET,
    )

    LastFM.sessionKey = Settings.shared.lastFmSession

    AuthState.callbacks = object : AuthCallbacks {
        override fun onSignInRequested(show: Boolean) {
            UiState.showSignIn = show
        }

        override fun onAuthStateChanged(isAuthenticated: Boolean) {
        }

        override fun onHomeDataRefreshNeeded() {
            HomeState.fetchHomeData()
        }

        override fun onLibraryDataRefreshNeeded() {
            HomeState.fetchLibraryData()
        }

        override fun onSignOut() {
            HomeState.homePageData = com.metrolist.shared.model.HomePageData()
            HomeState.librarySections = emptyMap()
            HomeState.fetchHomeData()
        }
    }

    AuthState.loadSession()

    // Enable system window frame by default on Wayland (only first launch)
    if (WaylandScale.isWayland() && !Settings.shared.waylandDefaultFrameApplied) {
        Settings.shared.enableSystemWindowFrame = true
        Settings.shared.waylandDefaultFrameApplied = true
    }

    application {

        val ge = GraphicsEnvironment.getLocalGraphicsEnvironment()
        val screens = ge.screenDevices

        val savedX = Settings.shared.windowX
        val savedY = Settings.shared.windowY
        val savedWidth = Settings.shared.savedWidth
        val savedHeight = Settings.shared.savedHeight

        var targetScreenBounds: Rectangle? = null
        for (screen in screens) {
            val bounds = screen.defaultConfiguration.bounds
            if (bounds.contains(savedX, savedY)) {
                targetScreenBounds = bounds
                break
            }
        }

        val finalX = targetScreenBounds?.let { savedX } ?: 100
        val finalY = targetScreenBounds?.let { savedY } ?: 100

        val windowPlacement = when (Settings.shared.windowPlacement) {
            WindowPlacement.Maximized.name -> WindowPlacement.Maximized
            WindowPlacement.Floating.name -> WindowPlacement.Floating
            WindowPlacement.Fullscreen.name -> WindowPlacement.Fullscreen
            else -> WindowPlacement.Maximized
        }
        UiState.isMaximized = windowPlacement == WindowPlacement.Maximized
        val placementBeforeFullscreen =
            remember {
                mutableStateOf(
                    if (windowPlacement == WindowPlacement.Fullscreen) {
                        WindowPlacement.Maximized
                    } else {
                        windowPlacement
                    },
                )
            }

        val windowState =
            rememberWindowState(
                placement = windowPlacement,
                position = WindowPosition(finalX.dp, finalY.dp),
                size = DpSize(savedWidth.dp, savedHeight.dp),
            )

        val logoPainter = painterResource("logo.svg")
        val animatedPrimary by animateColorAsState(targetValue = UiState.seedColor, animationSpec = tween(1000))

        val dynamicIcon =
            remember(animatedPrimary) {
                object : Painter() {
                    override val intrinsicSize: Size = Size(256f, 256f)

                    override fun DrawScope.onDraw() {
                        drawCircle(
                            brush =
                                Brush.linearGradient(
                                    colors =
                                        listOf(
                                            animatedPrimary.copy(alpha = 0.8f),
                                            animatedPrimary,
                                            animatedPrimary.copy(alpha = 0.6f),
                                        ),
                                    start = Offset(0f, 0f),
                                    end = Offset(size.width, size.height),
                                ),
                            radius = size.minDimension / 2,
                            center = center,
                        )

                        drawCircle(
                            color = animatedPrimary,
                            radius = size.minDimension / 2.5f,
                            center = center,
                        )

                        with(logoPainter) {
                            val logoSize = size * 0.55f
                            val offset =
                                Offset((size.width - logoSize.width) / 2f, (size.height - logoSize.height) / 2f)
                            translate(offset.x, offset.y) {
                                draw(logoSize, colorFilter = ColorFilter.tint(Color.White))
                            }
                        }
                    }
                }
            }

        Window(
            onCloseRequest = {
                saveWindowState(windowState)
                PlayerState.player.release()
                exitApplication()
            },
            title = "Metrolist",
            state = windowState,
            undecorated = !Settings.shared.enableSystemWindowFrame,
            icon = dynamicIcon,
        ) {
            LaunchedEffect(Unit) {
                try {
                    window.minimumSize = java.awt.Dimension(640, 480)
                } catch (_: Exception) {
                }
            }

            LaunchedEffect(PlayerState.isExpanded) {
                if (PlayerState.isExpanded) {
                    if (windowState.placement != WindowPlacement.Fullscreen) {
                        placementBeforeFullscreen.value = windowState.placement
                    }
                    windowState.placement = WindowPlacement.Fullscreen
                } else if (windowState.placement == WindowPlacement.Fullscreen) {
                    val restorePlacement = placementBeforeFullscreen.value
                    try {
                        window.graphicsConfiguration.device.fullScreenWindow = null
                    } catch (_: Exception) {
                    }
                    windowState.placement = restorePlacement
                }
            }

            LaunchedEffect(windowState.placement) {
                if (windowState.placement != WindowPlacement.Fullscreen && PlayerState.isExpanded) {
                    PlayerState.isExpanded = false
                }
            }

            DisposableEffect(window) {
                val listener =
                    object : WindowAdapter() {
                        override fun windowActivated(e: WindowEvent?) {
                            UiState.isWindowFocused = true
                        }

                        override fun windowDeactivated(e: WindowEvent?) {
                            UiState.isWindowFocused = false
                        }
                    }
                window.addWindowListener(listener)
                onDispose { window.removeWindowListener(listener) }
            }

            LaunchedEffect(window) {
                ComposeTrayManager.initialize(windowState)
            }

            // Apply native window shape clipping for rounded corners on Windows/Mac
            if (!isLinux && !Settings.shared.enableSystemWindowFrame) {
                LaunchedEffect(UiState.isMaximized, window) {
                    try {
                        if (!window.isUndecorated) return@LaunchedEffect
                        window.shape =
                            if (UiState.isMaximized) {
                                null
                            } else {
                                java.awt.geom.RoundRectangle2D.Double(
                                    0.0,
                                    0.0,
                                    window.width.toDouble(),
                                    window.height.toDouble(),
                                    24.0,
                                    24.0,
                                )
                            }
                    } catch (_: Exception) {
                    }
                }

                DisposableEffect(window) {
                    fun applyShape() {
                        try {
                            if (!window.isUndecorated) return
                            window.shape =
                                if (UiState.isMaximized) {
                                    null
                                } else {
                                    java.awt.geom.RoundRectangle2D.Double(
                                        0.0,
                                        0.0,
                                        window.width.toDouble(),
                                        window.height.toDouble(),
                                        24.0,
                                        24.0,
                                    )
                                }
                        } catch (_: Exception) {
                        }
                    }

                    val resizeListener =
                        object : java.awt.event.ComponentAdapter() {
                            override fun componentResized(e: java.awt.event.ComponentEvent?) = applyShape()
                        }
                    window.addComponentListener(resizeListener)
                    applyShape()
                    onDispose { window.removeComponentListener(resizeListener) }
                }
            }

            // On Linux: use window.shape to clip rounded corners instead of transparency.
            // This lets tiling WMs (i3, sway, Hyprland, etc.) treat the window as a normal
            // tileable window rather than force-floating it.
            if (isLinux && !Settings.shared.enableSystemWindowFrame) {
                DisposableEffect(window) {
                    fun applyShape() {
                        try {
                            if (!window.isUndecorated) return
                            window.shape =
                                if (UiState.isMaximized) {
                                    null
                                } else {
                                    java.awt.geom.RoundRectangle2D.Double(
                                        0.0,
                                        0.0,
                                        window.width.toDouble(),
                                        window.height.toDouble(),
                                        24.0,
                                        24.0,
                                    )
                                }
                        } catch (_: Exception) {
                        }
                    }

                    val resizeListener =
                        object : java.awt.event.ComponentAdapter() {
                            override fun componentResized(e: java.awt.event.ComponentEvent?) = applyShape()
                        }
                    window.addComponentListener(resizeListener)
                    applyShape()
                    onDispose { window.removeComponentListener(resizeListener) }
                }
                LaunchedEffect(UiState.isMaximized) {
                    try {
                        if (!window.isUndecorated) return@LaunchedEffect
                        window.shape =
                            if (UiState.isMaximized) {
                                null
                            } else {
                                java.awt.geom.RoundRectangle2D.Double(
                                    0.0,
                                    0.0,
                                    window.width.toDouble(),
                                    window.height.toDouble(),
                                    24.0,
                                    24.0,
                                )
                            }
                    } catch (_: Exception) {
                    }
                }
            }
            LaunchedEffect(windowState.placement) {
                UiState.isMaximized = windowState.placement == WindowPlacement.Maximized
            }

            App(
                onClose = {
                    AppLogger.info("Main", "Application shutting down")
                    saveWindowState(windowState)
                    PlayerState.release()
                    ComposeTrayManager.cleanup()
                    com.metrolist.composeApp.utils.SongCacheManager.release()
                    com.metrolist.composeApp.utils.DownloadManager.release()
                    org.koin.core.context.stopKoin()
                    PlayerState.player.release()
                    MemoryMonitor.shutdown()
                    AppLogger.shutdown()
                    exitApplication()
                },
                onMinimize = { windowState.isMinimized = true },
                onMaximize = {
                    windowState.placement =
                        if (windowState.placement == WindowPlacement.Maximized) {
                            WindowPlacement.Floating
                        } else {
                            WindowPlacement.Maximized
                        }
                    UiState.isMaximized = windowState.placement == WindowPlacement.Maximized
                },
                isLinux = isLinux,
            )

            MiniplayerWindow()
        }
        
        // ComposeNativeTray is a composable that handles its own state
        with(ComposeTrayManager) {
            TrayIcon()
        }
    }
}
