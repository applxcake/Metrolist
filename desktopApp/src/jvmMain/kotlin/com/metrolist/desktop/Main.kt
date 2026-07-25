/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class,
    ExperimentalFoundationApi::class,
)

package com.metrolist.desktop
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.metrolist.desktop.ui.components.rememberIsWindowFullscreen
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import com.metrolist.desktop.input.DesktopShortcutLayer
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.AuthCallbacks
import com.metrolist.desktop.state.AuthState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.ui.components.FloatingSearchOverlay
import com.metrolist.desktop.ui.components.FullscreenPlayerView
import com.metrolist.desktop.ui.components.MiniplayerWindow
import com.metrolist.desktop.ui.layouts.ComfortableLayout
import com.metrolist.desktop.ui.layouts.DynamicLayout
import com.metrolist.desktop.ui.layouts.ExpressLayout
import com.metrolist.desktop.ui.layouts.FocusedLayout
import com.metrolist.desktop.ui.layouts.persistDesktopLayoutState
import com.metrolist.desktop.ui.screens.settings.ApplicationLogsDialog
import com.metrolist.desktop.ui.screens.settings.IntegrationsOverlay
import com.metrolist.desktop.ui.theme.MetrolistTheme
import com.metrolist.desktop.utils.AppLogger
import com.metrolist.desktop.utils.ComposeTrayManager
import com.metrolist.desktop.utils.DesktopImageLoader
import com.metrolist.desktop.utils.DownloadManager
import com.metrolist.desktop.utils.MacWindowUtils
import com.metrolist.desktop.utils.MemoryMonitor
import com.metrolist.desktop.utils.MprisManager
import com.metrolist.desktop.utils.SentryManager
import com.metrolist.desktop.utils.SkiaCacheCleaner
import com.metrolist.desktop.utils.SongCacheManager
import com.metrolist.desktop.utils.ThemeUtils
import com.metrolist.desktop.utils.WaylandScale
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.auth.YouTubeSessionState
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.OsUtil
import com.metrolist.shared.youtube.playback.StreamResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.nio.file.Files
import java.sql.DriverManager
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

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
        coil3.compose.setSingletonImageLoaderFactory { context ->
            DesktopImageLoader.create(context)
        }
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
        val windowCornerRadius =
            if (UiState.isMaximized || Settings.shared.enableSystemWindowFrame) {
                0.dp
            } else if (OsUtil.isMac) {
                16.dp
            } else {
                12.dp
            }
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
            if (UiState.showTokenLogin) {
                com.metrolist.desktop.ui.components.TokenLoginDialog(
                    onDismiss = { UiState.showTokenLogin = false },
                    onSaved = {
                        UiState.showTokenLogin = false
                        UiState.isRefreshingApp = true
                        HomeState.fetchLibraryData(force = true)
                        UiState.appRefreshKey++
                        HomeState.fetchHomeData {
                            UiState.isRefreshingApp = false
                        }
                    },
                )
            }
            if (UiState.showSignIn) {
                com.metrolist.desktop.ui.screens.LoginDialog(
                    onDismissRequest = { UiState.showSignIn = false },
                    onAuthDataExtracted = { cookie, visitorData, dataSyncId, authUser ->
                        AuthState.updateAuth(cookie, visitorData, dataSyncId, authUser)
                        UiState.showSignIn = false
                        UiState.isRefreshingApp = true
                        HomeState.fetchLibraryData(force = true)
                        UiState.appRefreshKey++
                        HomeState.fetchHomeData {
                            UiState.isRefreshingApp = false
                        }
                    },
                )
            }
            if (YouTubeSessionState.showExpiredSessionNotice) {
                AlertDialog(
                    onDismissRequest = YouTubeSessionState::dismissExpiredSessionNotice,
                    title = { Text("You may have been signed out") },
                    text = {
                        Text(
                            "Sign in again to restore YouTube account features. " +
                                "You can continue using downloaded and cached content offline.",
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                YouTubeSessionState.dismissExpiredSessionNotice()
                                UiState.showSignIn = true
                            },
                        ) {
                            Text("Log in")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = YouTubeSessionState::dismissExpiredSessionNotice) {
                            Text("Not now")
                        }
                    },
                )
            }
            if (PlayerState.showPlayerError) {
                AlertDialog(
                    onDismissRequest = { PlayerState.showPlayerError = false },
                    title = { Text("Playback Error") },
                    text = { Text(PlayerState.playerErrorMessage) },
                    confirmButton = {
                        TextButton(onClick = { PlayerState.showPlayerError = false }) {
                            Text("OK")
                        }
                    },
                )
            }
            Surface(
                modifier =
                    Modifier
                        .fillMaxSize(),
                shape = RoundedCornerShape(windowCornerRadius),
                color = colorScheme.background,
            ) {
                DesktopShortcutLayer(
                    modifier = Modifier.fillMaxSize(),
                    onRefresh = com.metrolist.desktop.ui.layouts.LayoutUtils::refreshCurrentPage,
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
                            androidx.compose.runtime.key(UiState.appRefreshKey) {
                                when (Settings.shared.appLayout) {
                                    com.metrolist.shared.settings.AppLayout.COMFORTABLE -> {
                                        ComfortableLayout(
                                            onClose,
                                            onMinimize,
                                            onMaximize,
                                        )
                                    }

                                    com.metrolist.shared.settings.AppLayout.FOCUSED -> {
                                        FocusedLayout(onClose, onMinimize, onMaximize)
                                    }

                                    com.metrolist.shared.settings.AppLayout.DYNAMIC -> {
                                        DynamicLayout(onClose, onMinimize, onMaximize)
                                    }

                                    else -> {
                                        ExpressLayout(onClose, onMinimize, onMaximize)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = PlayerState.currentTrack != null && PlayerState.isExpanded,
                enter =
                    slideInVertically(
                        animationSpec = tween(350, easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)),
                        initialOffsetY = { fullHeight -> fullHeight },
                    ) + fadeIn(animationSpec = tween(250, easing = LinearEasing)),
                exit =
                    slideOutVertically(
                        animationSpec = tween(300, easing = CubicBezierEasing(0.4f, 0.0f, 1.0f, 1.0f)),
                        targetOffsetY = { fullHeight -> fullHeight },
                    ) + fadeOut(animationSpec = tween(200, easing = LinearEasing)),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    FullscreenPlayerView(
                        seedColor = UiState.seedColor,
                        onMinimize = {
                            onMinimize()
                        },
                        onMaximize = {
                            onMaximize()
                        },
                        onFocus = {
                            window.requestFocus()
                        },
                    )
                }
            }
            if (UiState.isRefreshingApp) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = colorScheme.surface.copy(alpha = 0.94f),
                ) {
                    com.metrolist.shared.ui.components
                        .LoadingScreen()
                }
            }
        }

        AnimatedVisibility(
            visible = UiState.showFloatingSearch,
            enter =
                fadeIn(tween(200, easing = FastOutSlowInEasing)) +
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

private fun saveWindowState(
    state: WindowState,
    placementBeforeFullscreen: WindowPlacement? = null,
) {
    val placement =
        if (state.placement == WindowPlacement.Fullscreen) {
            placementBeforeFullscreen ?: WindowPlacement.Floating
        } else {
            state.placement
        }
    Settings.shared.windowPlacement = placement.name

    if (state.placement == WindowPlacement.Floating && state.position is WindowPosition.Absolute) {
        Settings.shared.windowX =
            state.position.x.value
                .toInt()
        Settings.shared.windowY =
            state.position.y.value
                .toInt()
        if (state.size.width.value >= 800) {
            Settings.shared.savedWidth = state.size.width.value.toInt()
        }
        if (state.size.height.value >= 600) {
            Settings.shared.savedHeight = state.size.height.value.toInt()
        }
    }
}

private fun Color.toAwtColor(): java.awt.Color = java.awt.Color(red, green, blue, alpha)

private val isShuttingDown = AtomicBoolean(false)
private val applicationScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
private val shutdownScope = CoroutineScope(Dispatchers.Default + SupervisorJob())

private fun startupRuntimeAvailable(): Boolean {
    var probe: java.nio.file.Path? = null
    return try {
        probe = Files.createTempFile("metrolist-startup-", ".tmp")
        Files.write(probe, ByteArray(4096))
        Class.forName("org.sqlite.JDBC")
        DriverManager.getConnection("jdbc:sqlite::memory:").use { }
        true
    } catch (error: Throwable) {
        if (error !is Exception && error !is LinkageError) throw error
        val location = System.getProperty("java.io.tmpdir")
        val message =
            "Metrolist cannot initialize its native runtime or temporary storage.\n\n" +
                "Location: $location\n" +
                "Error: ${error.message ?: error::class.simpleName}\n\n" +
                "Free disk space or adjust the temporary directory, then restart Metrolist."
        System.err.println(message)
        error.printStackTrace(System.err)
        if (!GraphicsEnvironment.isHeadless()) {
            runCatching {
                javax.swing.JOptionPane.showMessageDialog(
                    null,
                    message,
                    "Metrolist startup error",
                    javax.swing.JOptionPane.ERROR_MESSAGE,
                )
            }
        }
        false
    } finally {
        probe?.let { runCatching { Files.deleteIfExists(it) } }
    }
}

private fun shutdownApp(
    windowState: WindowState?,
    placementBeforeFullscreen: WindowPlacement? = null,
    onComplete: () -> Unit,
) {
    if (!isShuttingDown.compareAndSet(false, true)) return
    if (UiState.isPlayerFullscreen) {
        UiState.isPlayerFullscreen = false
        PlayerState.isExpanded = false
    }
    if (windowState != null) saveWindowState(windowState, placementBeforeFullscreen)
    persistDesktopLayoutState()
    shutdownScope.launch {
        try {
            runCatching { PlayerState.release() }
            runCatching { ComposeTrayManager.cleanup() }
            runCatching { SongCacheManager.release() }
            runCatching { DownloadManager.release() }
            runCatching { AppState.release() }
            runCatching {
                org.koin.core.context
                    .stopKoin()
            }
            runCatching { PlayerState.player.release() }
            runCatching { DesktopImageLoader.release() }
            runCatching { MemoryMonitor.shutdown() }
            runCatching { io.sentry.Sentry.close() }
            runCatching { AppLogger.shutdown() }
            applicationScope.cancel()
        } finally {
            java.awt.EventQueue.invokeLater(onComplete)
        }
    }
}

fun main() {
    if (!startupRuntimeAvailable()) return
    com.metrolist.desktop.backup.DesktopBackupRestoreManager
        .applyPendingRestore(Settings.shared)
    // Complete one-time preference migration before DBus/logging initialize locale providers on other threads.
    val settings = Settings.shared
    val isLinux = OsUtil.isLinux

    // Apply Wayland scale detection for Linux
    if (isLinux) {
        println("[Main] Linux detected, applying Wayland scale")
        WaylandScale.detectAndApply()
    }

    // Initialize logging only after settings migration to avoid java.util.prefs/JUL class-init deadlocks.
    AppLogger.initialize(applicationScope)
    AppLogger.setEnabled(settings.enableLogging)
    SentryManager.initialize()

    if (isLinux) {
        MprisManager.initialize()
        MprisManager.onQuit = {
            AppLogger.info("Main", "MPRIS quit requested, shutting down")
            shutdownApp(null, onComplete = { exitProcess(0) })
        }
    }

    if (OsUtil.isMac) {
        com.metrolist.desktop.utils.MacMediaManager.initialize()
    }

    AppLogger.info("Main", "Metrolist starting up")
    AppLogger.info("Main", "OS: ${OsUtil.name}")
    AppLogger.info("Main", "Java Version: ${System.getProperty("java.version")}")
    AppLogger.info("Main", "App Version: ${BuildConfig.APP_VERSION}")

    MemoryMonitor.initialize(applicationScope)
    SkiaCacheCleaner.initialize()

    org.koin.core.context.startKoin {
        modules(
            com.metrolist.shared.state.coreModule,
            com.metrolist.shared.youtube.di.sharedModule,
            com.metrolist.desktop.di.composeStateModule,
        )
    }

    CoroutineScope(Dispatchers.Default).launch {
        runCatching {
            org.koin.core.context.GlobalContext
                .get()
                .get<StreamResolver>()
                .prewarm()
        }.onFailure { AppLogger.warning("Main", "Stream resolver prewarm failed", it) }
    }

    LastFM.initialize(
        apiKey = BuildConfig.LASTFM_API_KEY,
        secret = BuildConfig.LASTFM_SECRET,
    )

    LastFM.sessionKey = settings.lastFmSession.ifBlank { null }
    com.metrolist.shared.utils.ScrobbleSessions
        .restorePersistedAccounts()

    AuthState.callbacks =
        object : AuthCallbacks {
            override fun onSignInRequested(show: Boolean) {
                UiState.showSignIn = show
            }

            override fun onAuthStateChanged(isAuthenticated: Boolean) {
            }

            override fun onHomeDataRefreshNeeded() {
                HomeState.fetchHomeData()
            }

            override fun onLibraryDataRefreshNeeded() {
                HomeState.fetchLibraryData(force = true)
            }

            override fun onSignOut() {
                HomeState.homePageData =
                    com.metrolist.shared.model
                        .HomePageData()
                HomeState.fetchLibraryData(force = true)
                HomeState.fetchHomeData()
            }
        }

    AuthState.loadSession()

    if (WaylandScale.isWayland() && !Settings.shared.waylandDefaultFrameApplied) {
        Settings.shared.enableSystemWindowFrame = true
        Settings.shared.waylandDefaultFrameApplied = true
    }
    if (OsUtil.isMac && !Settings.shared.macDefaultFrameApplied) {
        Settings.shared.enableSystemWindowFrame = true
        Settings.shared.macDefaultFrameApplied = true
    }
    val useSystemWindowFrame = Settings.shared.enableSystemWindowFrame

    // Initialize system theme detection for auto dark/light mode
    @Suppress("UNUSED_EXPRESSION")
    ThemeUtils

    // Ensure a display is available before starting Compose (which requires AWT/X11)
    if (isLinux && !WaylandScale.ensureDisplay()) {
        System.err.println(
            """
            |Error: No display server available.
            |Metrolist requires a graphical display (X11 or Wayland with XWayland) to run.
            |
            |
            """.trimMargin(),
        )
        System.err.println(
            """
            |If you are on Wayland:
            |  - Install XWayland (included by default on GNOME/KDE)
            |  - On Sway: add 'xwayland' to your config and install xorg-xwayland
            |  - On Hyprland: ensure XWayland is enabled
            |Then set: export DISPLAY=:0
            |
            |
            """.trimMargin(),
        )
        System.err.println("Exiting.")
        return
    }

    application {
        val savedX = Settings.shared.windowX
        val savedY = Settings.shared.windowY
        val savedWidth = maxOf(1024, Settings.shared.savedWidth)
        val savedHeight = maxOf(680, Settings.shared.savedHeight)

        val targetScreenBounds: Rectangle? =
            try {
                val ge = GraphicsEnvironment.getLocalGraphicsEnvironment()
                val screens = ge.screenDevices
                var bounds: Rectangle? = null
                for (screen in screens) {
                    val b = screen.defaultConfiguration.bounds
                    if (b.contains(savedX, savedY)) {
                        bounds = b
                        break
                    }
                }
                bounds
            } catch (_: Exception) {
                null
            }

        val finalX = targetScreenBounds?.let { savedX } ?: 100
        val finalY = targetScreenBounds?.let { savedY } ?: 100

        val windowPlacement =
            when (Settings.shared.windowPlacement) {
                WindowPlacement.Floating.name -> WindowPlacement.Floating
                WindowPlacement.Maximized.name -> WindowPlacement.Maximized
                else -> WindowPlacement.Maximized
            }
        UiState.isMaximized = windowPlacement == WindowPlacement.Maximized
        val placementBeforeFullscreen =
            remember {
                mutableStateOf(
                    if (windowPlacement == WindowPlacement.Fullscreen) {
                        WindowPlacement.Floating
                    } else {
                        windowPlacement
                    },
                )
            }
        val preMaximizeBounds = remember { mutableStateOf<Rectangle?>(null) }

        val windowState =
            rememberWindowState(
                placement = windowPlacement,
                position = WindowPosition(finalX.dp, finalY.dp),
                size = DpSize(savedWidth.dp, savedHeight.dp),
            )

        @Suppress("DEPRECATION")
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
                shutdownApp(windowState, placementBeforeFullscreen.value) { exitProcess(0) }
            },
            title = "Metrolist",
            state = windowState,
            undecorated = !useSystemWindowFrame,
            transparent = !useSystemWindowFrame && !OsUtil.isWindows,
            icon = dynamicIcon,
        ) {
            LaunchedEffect(window) {
                try {
                    window.minimumSize = java.awt.Dimension(800, 500)
                    val config = window.graphicsConfiguration ?: java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration
                    val insets = java.awt.Toolkit.getDefaultToolkit().getScreenInsets(config)
                    val bounds = config.bounds
                    val targetX = bounds.x + insets.left
                    val targetY = bounds.y + insets.top
                    val targetW = bounds.width - insets.left - insets.right
                    val targetH = bounds.height - insets.top - insets.bottom
                    javax.swing.SwingUtilities.invokeLater {
                        window.setBounds(targetX, targetY, targetW, targetH)
                        UiState.isMaximized = true
                        windowState.placement = WindowPlacement.Floating
                    }
                } catch (_: Exception) {
                }
            }

            DisposableEffect(useSystemWindowFrame) {
                if (OsUtil.isMac && useSystemWindowFrame) {
                    try {
                        val rootPane = window.rootPane
                        rootPane.putClientProperty("apple.awt.fullWindowContent", true)
                        rootPane.putClientProperty("apple.awt.transparentTitleBar", true)
                        rootPane.putClientProperty("apple.awt.windowTitleVisible", false)
                        rootPane.putClientProperty("apple.awt.draggableWindowBackground", false)
                    } catch (_: Exception) {
                    }
                }
                onDispose { }
            }

            val placementBeforeMinimize = remember { mutableStateOf<WindowPlacement?>(null) }

            LaunchedEffect(windowState.isMinimized) {
                if (windowState.isMinimized) {
                    placementBeforeMinimize.value = windowState.placement
                } else {
                    placementBeforeMinimize.value?.let { saved ->
                        windowState.placement = saved
                        placementBeforeMinimize.value = null
                    }
                }
            }

            LaunchedEffect(windowState.placement) {
                UiState.isMaximized = windowState.placement == WindowPlacement.Maximized
            }

            LaunchedEffect(UiState.isPlayerFullscreen) {
                if (UiState.isPlayerFullscreen) {
                    if (windowState.placement != WindowPlacement.Fullscreen) {
                        placementBeforeFullscreen.value = windowState.placement
                    }
                    if (OsUtil.isMac && !useSystemWindowFrame) {
                        try {
                            val config = window.graphicsConfiguration
                            if (config != null) {
                                if (preMaximizeBounds.value == null || !UiState.isMaximized) {
                                    preMaximizeBounds.value =
                                        Rectangle(window.x, window.y, window.width, window.height)
                                }
                                val insets =
                                    java.awt.Toolkit
                                        .getDefaultToolkit()
                                        .getScreenInsets(config)
                                val bounds = config.bounds
                                window.setBounds(
                                    bounds.x + insets.left,
                                    bounds.y + insets.top,
                                    bounds.width - insets.left - insets.right,
                                    bounds.height - insets.top - insets.bottom,
                                )
                            }
                        } catch (_: Exception) {
                        }
                    } else if (!useSystemWindowFrame) {
                        windowState.placement = WindowPlacement.Fullscreen
                    }
                } else {
                    if (OsUtil.isMac && !useSystemWindowFrame) {
                        if (windowState.placement == WindowPlacement.Floating && !UiState.isMaximized) {
                            preMaximizeBounds.value?.let { prev ->
                                window.setBounds(prev.x, prev.y, prev.width, prev.height)
                            }
                        }
                    }
                    if (!useSystemWindowFrame && windowState.placement == WindowPlacement.Fullscreen) {
                        val restorePlacement = placementBeforeFullscreen.value
                        try {
                            window.graphicsConfiguration?.device?.fullScreenWindow = null
                        } catch (_: Exception) {
                        }
                        windowState.placement = restorePlacement
                    }
                }
            }

            DisposableEffect(window) {
                var preMinimizePlacement: WindowPlacement? = null

                val listener =
                    object : WindowAdapter() {
                        override fun windowActivated(e: WindowEvent?) {
                            UiState.isWindowFocused = true
                        }

                        override fun windowDeactivated(e: WindowEvent?) {
                            UiState.isWindowFocused = false
                        }

                        override fun windowIconified(e: WindowEvent?) {
                            preMinimizePlacement = windowState.placement
                        }

                        override fun windowDeiconified(e: WindowEvent?) {
                            preMinimizePlacement?.let { targetPlacement ->
                                javax.swing.SwingUtilities.invokeLater {
                                    windowState.placement = targetPlacement
                                }
                            }
                        }
                    }
                window.addWindowListener(listener)

                fun updateMaximizedState() {
                    try {
                        if (windowState.placement == WindowPlacement.Fullscreen || PlayerState.isExpanded) return
                        val config = window.graphicsConfiguration ?: return
                        val bounds = config.bounds
                        val maxW = bounds.width - 10
                        val maxH = bounds.height - 40
                        val isMax = window.width >= maxW && window.height >= maxH
                        if (!isMax && windowState.placement == WindowPlacement.Floating) {
                            UiState.isMaximized = false
                            preMaximizeBounds.value = Rectangle(window.x, window.y, window.width, window.height)
                        } else if (isMax && windowState.placement == WindowPlacement.Maximized) {
                            UiState.isMaximized = true
                        }
                    } catch (_: Exception) {
                    }
                }

                val componentListener =
                    object : java.awt.event.ComponentAdapter() {
                        override fun componentResized(e: java.awt.event.ComponentEvent?) {
                            updateMaximizedState()
                        }

                        override fun componentMoved(e: java.awt.event.ComponentEvent?) {
                            updateMaximizedState()
                            if (OsUtil.isMac && !useSystemWindowFrame && windowState.placement == WindowPlacement.Floating &&
                                !UiState.isMaximized
                            ) {
                                try {
                                    val config = window.graphicsConfiguration ?: return
                                    val insets =
                                        java.awt.Toolkit
                                            .getDefaultToolkit()
                                            .getScreenInsets(config)
                                    val minTopY = insets.top
                                    if (window.y < minTopY) {
                                        window.setLocation(window.x, minTopY)
                                    }
                                } catch (_: Exception) {
                                }
                            }
                        }
                    }
                window.addComponentListener(componentListener)

                onDispose {
                    window.removeWindowListener(listener)
                    window.removeComponentListener(componentListener)
                }
            }

            LaunchedEffect(window) {
                MprisManager.onRaise = {
                    try {
                        window.toFront()
                        window.requestFocus()
                    } catch (_: Exception) {
                    }
                }
            }

            LaunchedEffect(window) {
                ComposeTrayManager.initialize(windowState) {
                    shutdownApp(windowState, placementBeforeFullscreen.value) { exitProcess(0) }
                }
            }

            // Apply native window shape clipping for rounded corners on Windows/Mac
            if (!isLinux && !useSystemWindowFrame) {
                val arcSize = if (OsUtil.isMac) 32.0 else 24.0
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
                                    arcSize,
                                    arcSize,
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
                                        arcSize,
                                        arcSize,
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
            if (isLinux && !useSystemWindowFrame) {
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
                LaunchedEffect(UiState.isMaximized, PlayerState.isExpanded) {
                    try {
                        if (!window.isUndecorated) return@LaunchedEffect
                        window.shape =
                            if (UiState.isMaximized || PlayerState.isExpanded) {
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
                // On Windows with undecorated windows, set maximizedBounds so the
                // window doesn't cover the taskbar when maximized.
                if (windowState.placement == WindowPlacement.Maximized && window.isUndecorated && !OsUtil.isMac) {
                    try {
                        val ge = GraphicsEnvironment.getLocalGraphicsEnvironment()
                        val config = ge.defaultScreenDevice.defaultConfiguration
                        val screenBounds = config.bounds
                        val insets =
                            java.awt.Toolkit
                                .getDefaultToolkit()
                                .getScreenInsets(config)
                        window.maximizedBounds =
                            Rectangle(
                                screenBounds.x + insets.left,
                                screenBounds.y + insets.top,
                                screenBounds.width - insets.left - insets.right,
                                screenBounds.height - insets.top - insets.bottom,
                            )
                    } catch (_: Exception) {
                    }
                }
            }

            LaunchedEffect(UiState.restartRequested) {
                if (UiState.restartRequested) {
                    AppLogger.info("Main", "Restarting application for setting change")
                    shutdownApp(windowState, placementBeforeFullscreen.value) { exitProcess(0) }
                }
            }

            App(
                onClose = {
                    AppLogger.info("Main", "Application shutting down")
                    shutdownApp(windowState, placementBeforeFullscreen.value) { exitProcess(0) }
                },
                onMinimize = {
                    windowState.isMinimized = true
                },
                onMaximize = {
                    if (OsUtil.isMac && !useSystemWindowFrame) {
                        try {
                            val config = window.graphicsConfiguration ?: return@App
                            val insets =
                                java.awt.Toolkit
                                    .getDefaultToolkit()
                                    .getScreenInsets(config)
                            val bounds = config.bounds
                            val targetX = bounds.x + insets.left
                            val targetY = bounds.y + insets.top
                            val targetW = bounds.width - insets.left - insets.right
                            val targetH = bounds.height - insets.top - insets.bottom

                            if (!UiState.isMaximized) {
                                // Save current floating window bounds before maximizing
                                preMaximizeBounds.value =
                                    Rectangle(window.x, window.y, window.width, window.height)
                                UiState.isMaximized = true
                                windowState.placement = WindowPlacement.Floating
                                window.setBounds(targetX, targetY, targetW, targetH)
                            } else {
                                UiState.isMaximized = false
                                windowState.placement = WindowPlacement.Floating
                                val prev = preMaximizeBounds.value
                                if (prev != null && (prev.width != targetW || prev.height != targetH)) {
                                    window.setBounds(prev.x, prev.y, prev.width, prev.height)
                                } else {
                                    val defaultW = 1280
                                    val defaultH = 800
                                    val defaultX = bounds.x + (bounds.width - defaultW) / 2
                                    val defaultY = bounds.y + (bounds.height - defaultH) / 2
                                    window.setBounds(defaultX, defaultY, defaultW, defaultH)
                                }
                            }
                        } catch (_: Exception) {
                            windowState.placement =
                                if (windowState.placement ==
                                    WindowPlacement.Maximized
                                ) {
                                    WindowPlacement.Floating
                                } else {
                                    WindowPlacement.Maximized
                                }
                            UiState.isMaximized = windowState.placement == WindowPlacement.Maximized
                        }
                    } else {
                        windowState.placement =
                            if (windowState.placement == WindowPlacement.Maximized || windowState.placement == WindowPlacement.Fullscreen) {
                                WindowPlacement.Floating
                            } else {
                                WindowPlacement.Maximized
                            }
                        UiState.isMaximized =
                            windowState.placement == WindowPlacement.Maximized || windowState.placement == WindowPlacement.Fullscreen
                    }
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
