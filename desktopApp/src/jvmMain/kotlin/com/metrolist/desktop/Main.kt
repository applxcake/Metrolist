/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalComposeUiApi::class,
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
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
import coil3.compose.setSingletonImageLoaderFactory
import com.materialkolor.ktx.isLight
import com.materialkolor.utils.ColorUtils
import com.metrolist.desktop.backup.DesktopBackupRestoreManager
import com.metrolist.desktop.di.composeStateModule
import com.metrolist.desktop.generated.resources.Res
import com.metrolist.desktop.generated.resources.action_log_in
import com.metrolist.desktop.generated.resources.action_not_now
import com.metrolist.desktop.generated.resources.action_ok
import com.metrolist.desktop.generated.resources.playback_error
import com.metrolist.desktop.generated.resources.youtube_signed_out_message
import com.metrolist.desktop.generated.resources.youtube_signed_out_title
import com.metrolist.desktop.input.DesktopShortcutLayer
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.AuthCallbacks
import com.metrolist.desktop.state.AuthState
import com.metrolist.desktop.state.DesktopLocaleManager
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.state.content.LibraryContentState
import com.metrolist.desktop.ui.WaylandDensityProvider
import com.metrolist.desktop.ui.components.FloatingSearchOverlay
import com.metrolist.desktop.ui.components.FullscreenPlayerView
import com.metrolist.desktop.ui.components.MiniplayerWindow
import com.metrolist.desktop.ui.components.TokenLoginDialog
import com.metrolist.desktop.ui.components.VideoFullscreenOverlay
import com.metrolist.desktop.ui.layouts.ComfortableLayout
import com.metrolist.desktop.ui.layouts.DynamicLayout
import com.metrolist.desktop.ui.layouts.ExpressLayout
import com.metrolist.desktop.ui.layouts.FocusedLayout
import com.metrolist.desktop.ui.layouts.LayoutUtils
import com.metrolist.desktop.ui.layouts.persistDesktopLayoutState
import com.metrolist.desktop.ui.screens.DesktopOnboarding
import com.metrolist.desktop.ui.screens.LoginDialog
import com.metrolist.desktop.ui.screens.settings.ApplicationLogsDialog
import com.metrolist.desktop.ui.screens.settings.IntegrationsOverlay
import com.metrolist.desktop.ui.theme.MetrolistTheme
import com.metrolist.desktop.utils.AppLogger
import com.metrolist.desktop.utils.ComposeTrayManager
import com.metrolist.desktop.utils.DesktopImageLoader
import com.metrolist.desktop.utils.DownloadManager
import com.metrolist.desktop.utils.MacMediaManager
import com.metrolist.desktop.utils.MemoryMonitor
import com.metrolist.desktop.utils.MprisManager
import com.metrolist.desktop.utils.SentryManager
import com.metrolist.desktop.utils.SkiaCacheCleaner
import com.metrolist.desktop.utils.SongCacheManager
import com.metrolist.desktop.utils.ThemeUtils
import com.metrolist.desktop.utils.WaylandScale
import com.metrolist.desktop.window.WindowFrame
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.auth.YouTubeSessionState
import com.metrolist.shared.discord.DiscordRpcManager
import com.metrolist.shared.model.HomePageData
import com.metrolist.shared.settings.AppLayout
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.state.coreModule
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.utils.OsUtil
import com.metrolist.shared.utils.ScrobbleSessions
import com.metrolist.shared.utils.XdgUtils
import com.metrolist.shared.youtube.di.sharedModule
import com.metrolist.shared.youtube.playback.StreamResolver
import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg
import io.sentry.Sentry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import java.awt.EventQueue
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.sql.DriverManager
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import javax.swing.JOptionPane
import javax.swing.SwingUtilities
import kotlin.system.exitProcess
import sun.misc.Signal
import sun.misc.SignalHandler
import java.awt.Color as AwtColor

@Composable
fun WindowScope.App(
    onMaximized: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
    checkDarkMode: (Boolean) -> Unit,
    isLinux: Boolean = false,
) {
    MetrolistTheme(
        seedColor =
            if (UiState.seedColor == Color(0xFF6750A4) && OsUtil.isWindows) {
                val value =
                    Advapi32Util
                        .registryGetIntValue(
                            WinReg.HKEY_CURRENT_USER,
                            "SOFTWARE\\Microsoft\\Windows\\DWM",
                            "AccentColor",
                        ).toLong()
                val alpha = (value and 0xFF000000)
                val green = (value and 0xFF).shl(16)
                val blue = (value and 0xFF00)
                val red = (value and 0xFF0000).shr(16)
                Color((alpha or green or blue or red).toInt())
            } else {
                UiState.seedColor
            },
    ) {
        checkDarkMode(!MaterialTheme.colorScheme.background.isLight())
        var onboardingComplete by remember { mutableStateOf(Settings.shared.desktopOnboardingComplete) }
        if (!onboardingComplete) {
            DesktopOnboarding { sendCrashReports, openLogin ->
                Settings.shared.desktopOnboardingComplete = true
                if (Settings.shared.desktopPendingOnboardingSentryConsent.isNotBlank()) {
                    Settings.shared.desktopPendingOnboardingSentryConsent = sendCrashReports.toString()
                }
                SentryManager.setEnabled(sendCrashReports)
                if (openLogin) {
                    UiState.showSignIn = true
                    UiState.showSwitchChannel = false
                }
                onboardingComplete = true
            }
            return@MetrolistTheme
        }
        val colorScheme = MaterialTheme.colorScheme
        val rootFocusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) { rootFocusRequester.requestFocus() }
        setSingletonImageLoaderFactory { context ->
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
            if (OsUtil.isMac && !UiState.isMaximized) {
                10.dp
            } else {
                0.dp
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
                TokenLoginDialog(
                    onDismiss = { UiState.showTokenLogin = false },
                    onSaved = {
                        UiState.showTokenLogin = false
                        UiState.isRefreshingApp = true
                        LibraryContentState.fetchLibraryData(force = true)
                        UiState.appRefreshKey++
                        HomeState.fetchHomeData {
                            UiState.isRefreshingApp = false
                        }
                    },
                )
            }
            if (UiState.showSignIn || UiState.showSwitchChannel) {
                val isSwitchingChannel = UiState.showSwitchChannel
                LoginDialog(
                    onDismissRequest = {
                        UiState.showSignIn = false
                        UiState.showSwitchChannel = false
                    },
                    onAuthDataExtracted = { cookie, visitorData, dataSyncId, authUser ->
                        AuthState.updateAuth(cookie, visitorData, dataSyncId, authUser)
                        UiState.showSignIn = false
                        UiState.showSwitchChannel = false
                        UiState.isRefreshingApp = true
                        LibraryContentState.fetchLibraryData(force = true)
                        UiState.appRefreshKey++
                        HomeState.fetchHomeData {
                            UiState.isRefreshingApp = false
                        }
                    },
                    isSwitchingChannel = isSwitchingChannel,
                )
            }
            if (YouTubeSessionState.showExpiredSessionNotice) {
                AlertDialog(
                    onDismissRequest = YouTubeSessionState::dismissExpiredSessionNotice,
                    title = { Text(stringResource(Res.string.youtube_signed_out_title)) },
                    text = {
                        Text(
                            stringResource(Res.string.youtube_signed_out_message),
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                YouTubeSessionState.dismissExpiredSessionNotice()
                                UiState.showSignIn = true
                                UiState.showSwitchChannel = false
                            },
                        ) {
                            Text(stringResource(Res.string.action_log_in))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = YouTubeSessionState::dismissExpiredSessionNotice) {
                            Text(stringResource(Res.string.action_not_now))
                        }
                    },
                )
            }
            if (PlayerState.showPlayerError) {
                AlertDialog(
                    onDismissRequest = { PlayerState.showPlayerError = false },
                    title = { Text(stringResource(Res.string.playback_error)) },
                    text = { Text(PlayerState.playerErrorMessage) },
                    confirmButton = {
                        TextButton(onClick = { PlayerState.showPlayerError = false }) {
                            Text(stringResource(Res.string.action_ok))
                        }
                    },
                )
            }
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(windowCornerRadius))
                        .background(colorScheme.background),
            ) {
                DesktopShortcutLayer(
                    modifier = Modifier.fillMaxSize(),
                    onRefresh = LayoutUtils::refreshCurrentPage,
                    toggleWindowFullscreen = toggleWindowFullscreen,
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
                            key(UiState.appRefreshKey) {
                                when (Settings.shared.appLayout) {
                                    AppLayout.COMFORTABLE -> {
                                        ComfortableLayout(onMaximized, toggleWindowFullscreen)
                                    }

                                    AppLayout.FOCUSED -> {
                                        FocusedLayout(onMaximized, toggleWindowFullscreen)
                                    }

                                    AppLayout.DYNAMIC -> {
                                        DynamicLayout(onMaximized, toggleWindowFullscreen)
                                    }

                                    else -> {
                                        ExpressLayout(onMaximized, toggleWindowFullscreen)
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
                        toggleFullscreen = { toggleWindowFullscreen() },
                        onFocus = {
                            window.requestFocus()
                        },
                    )
                }
            }
            VideoFullscreenOverlay(colorScheme)
            if (UiState.isRefreshingApp) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = colorScheme.surface.copy(alpha = 0.94f),
                ) {
                    LoadingScreen()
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
            Settings.shared.savedWidth =
                state.size.width.value
                    .toInt()
        }
        if (state.size.height.value >= 600) {
            Settings.shared.savedHeight =
                state.size.height.value
                    .toInt()
        }
    }
}

private fun Color.toAwtColor(): AwtColor = AwtColor(red, green, blue, alpha)

private val isShuttingDown = AtomicBoolean(false)
private val applicationScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
private val shutdownScope = CoroutineScope(Dispatchers.Default + SupervisorJob())

private fun startupRuntimeAvailable(): Boolean {
    var probe: Path? = null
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
                JOptionPane.showMessageDialog(
                    null,
                    message,
                    "Metrolist startup error",
                    JOptionPane.ERROR_MESSAGE,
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
                stopKoin()
            }
            runCatching { PlayerState.player.release() }
            runCatching { DesktopImageLoader.release() }
            runCatching { MemoryMonitor.shutdown() }
            runCatching { Sentry.close() }
            runCatching { AppLogger.shutdown() }
            applicationScope.cancel()
        } finally {
            EventQueue.invokeLater(onComplete)
        }
    }
}

private fun installGracefulShutdownSignals() {
    val handler =
        SignalHandler { signal ->
            AppLogger.info("Main", "Received ${signal.name} signal, shutting down")
            if (isShuttingDown.compareAndSet(false, true)) {
                Thread({
                    runCatching { shutdownApp(null, null) { exitProcess(0) } }
                    // Guarantee termination even if the shutdown path stalls.
                    Thread.sleep(2000)
                    exitProcess(0)
                }, "GracefulShutdown").apply {
                    priority = Thread.MAX_PRIORITY
                    start()
                }
            } else {
                exitProcess(0)
            }
        }
    runCatching { Signal.handle(Signal("TERM"), handler) }
    runCatching { Signal.handle(Signal("INT"), handler) }
}

fun main() {
    if (!startupRuntimeAvailable()) return
    installGracefulShutdownSignals()
    DesktopBackupRestoreManager
        .applyPendingRestore(Settings.shared)
    val settings = Settings.shared
    if (!settings.desktopOnboardingInitialized) {
        settings.desktopOnboardingComplete = File(XdgUtils.getXdgDataHome(), "metrolist/metrolist.db").isFile
        settings.desktopOnboardingInitialized = true
    }
    settings.desktopPendingOnboardingSentryConsent.takeIf(String::isNotBlank)?.let { consent ->
        settings.sentryEnabled = consent.toBooleanStrict()
        settings.desktopPendingOnboardingSentryConsent = ""
    }
    DesktopLocaleManager.apply(settings.appLanguage)
    val isLinux = OsUtil.isLinux

    // Apply Wayland scale detection for Linux
    if (isLinux) {
        println("[Main] Linux detected, applying Wayland scale")
        WaylandScale.detectAndApply()
    }

    // Initialize logging only after settings migration to avoid java.util.prefs/JUL class-init deadlocks.
    AppLogger.initialize(applicationScope)
    AppLogger.setEnabled(settings.enableLogging)
    if (settings.desktopOnboardingComplete) SentryManager.initialize()

    if (isLinux) {
        MprisManager.initialize()
        MprisManager.onQuit = {
            AppLogger.info("Main", "MPRIS quit requested, shutting down")
            shutdownApp(null, onComplete = { exitProcess(0) })
        }
    }

    if (OsUtil.isMac) {
        MacMediaManager
            .initialize()
    }

    AppLogger.info("Main", "Metrolist starting up")
    AppLogger.info("Main", "OS: ${OsUtil.name}")
    AppLogger.info("Main", "Java Version: ${System.getProperty("java.version")}")
    AppLogger.info("Main", "App Version: ${BuildConfig.APP_VERSION}")

    MemoryMonitor.initialize(applicationScope)
    SkiaCacheCleaner.initialize()

    // Content region and language are resolved and applied by applyContentRegion below.

    DiscordRpcManager
        .init(GlobalYouTube.client)

    startKoin {
        modules(
            coreModule,
            sharedModule,
            composeStateModule,
        )
    }

    applicationScope.launch(Dispatchers.Default) {
        runCatching {
            GlobalContext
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
    ScrobbleSessions
        .restorePersistedAccounts()

    val systemJvmLocale = Locale.getDefault()
    val systemCountry = systemJvmLocale.country
    val systemLanguage = systemJvmLocale.language

    GlobalYouTube.applyContentRegion(
        contentCountry = settings.contentCountry,
        contentLanguage = settings.contentLanguage,
        systemCountry = systemCountry,
        systemLanguage = systemLanguage,
    )

    if (settings.innerTubeCookie.isBlank() && settings.visitorData.isBlank()) {
        runBlocking(Dispatchers.IO) {
            runCatching {
                AppLogger.info("Main", "Fetching visitor data for unauthenticated user...")
                val freshVisitorData = GlobalInnerTube.instance.fetchFreshVisitorData()
                if (!freshVisitorData.isNullOrBlank()) {
                    settings.visitorData = freshVisitorData
                    AppLogger.info("Main", "Visitor data fetched")
                } else {
                    AppLogger.warning("Main", "Visitor data fetch returned null/blank")
                }
            }.onFailure {
                AppLogger.warning("Main", "Visitor data fetch failed", it)
            }
        }
    }

    AuthState.callbacks =
        object : AuthCallbacks {
            override fun onSignInRequested(show: Boolean) {
                UiState.showSignIn = show
                UiState.showSwitchChannel = false
            }

            override fun onAuthStateChanged(isAuthenticated: Boolean) {
            }

            override fun onHomeDataRefreshNeeded() {
                HomeState.fetchHomeData()
            }

            override fun onLibraryDataRefreshNeeded() {
                LibraryContentState.fetchLibraryData(force = true)
            }

            override fun onSignOut() {
                HomeState.homePageData =
                    HomePageData()
                LibraryContentState.fetchLibraryData(force = true)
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

        val windowState =
            rememberWindowState(
                placement = windowPlacement,
                position =
                    if (targetScreenBounds != null) {
                        WindowPosition(finalX.dp, finalY.dp)
                    } else {
                        WindowPosition.PlatformDefault
                    },
                size = DpSize(savedWidth.dp, savedHeight.dp),
            )

        val lastNormalPlacement = remember { mutableStateOf(windowPlacement) }

        LaunchedEffect(windowState.placement) {
            if (windowState.placement != WindowPlacement.Fullscreen) {
                lastNormalPlacement.value = windowState.placement
            }
            UiState.isMaximized = windowState.placement == WindowPlacement.Maximized
            UiState.isNativeFullscreen = windowState.placement == WindowPlacement.Fullscreen
        }

        @Suppress("DEPRECATION")
        val logoPainter = painterResource("logo.svg")
        val animatedPrimary by animateColorAsState(
            targetValue =
                if (UiState.seedColor == Color(0xFF6750A4) && OsUtil.isWindows) {
                    val value =
                        Advapi32Util
                            .registryGetIntValue(
                                WinReg.HKEY_CURRENT_USER,
                                "SOFTWARE\\Microsoft\\Windows\\DWM",
                                "AccentColor",
                            ).toLong()
                    val alpha = (value and 0xFF000000)
                    val green = (value and 0xFF).shl(16)
                    val blue = (value and 0xFF00)
                    val red = (value and 0xFF0000).shr(16)
                    Color((alpha or green or blue or red).toInt())
                } else {
                    UiState.seedColor
                },
            animationSpec = tween(1000),
        )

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
                            val logoSize = size * 0.75f
                            val offset =
                                Offset((size.width - logoSize.width) / 2f, (size.height - logoSize.height) / 2f)
                            translate(offset.x, offset.y) {
                                draw(
                                    logoSize,
                                    colorFilter =
                                        ColorFilter
                                            .tint(
                                                color =
                                                    if (ColorUtils.calculateLuminance(animatedPrimary.toArgb()) > 0.4) {
                                                        Color(
                                                            red = (animatedPrimary.red / 255) * (32 / 255),
                                                            green = (animatedPrimary.green / 255) * (32 / 255),
                                                            blue = (animatedPrimary.blue / 255) * (32 / 255),
                                                        )
                                                    } else {
                                                        Color.White
                                                    },
                                            ),
                                )
                            }
                        }
                    }
                }
            }

        Window(
            onCloseRequest = {
                shutdownApp(windowState, lastNormalPlacement.value) { exitProcess(0) }
            },
            title = "Metrolist",
            state = windowState,
            undecorated = isLinux && !useSystemWindowFrame,
            transparent = false,
            icon = dynamicIcon,
        ) {
            LaunchedEffect(Unit) {
                try {
                    window.minimumSize = java.awt.Dimension(800, 500)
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
                UiState.isMaximized =
                    windowState.placement == WindowPlacement.Maximized || windowState.placement == WindowPlacement.Fullscreen
                UiState.isNativeFullscreen = windowState.placement == WindowPlacement.Fullscreen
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
                                SwingUtilities.invokeLater {
                                    windowState.placement = targetPlacement
                                }
                            }
                        }
                    }
                window.addWindowListener(listener)

                // Detect native macOS fullscreen toggled via the traffic-light green button.
                // AppKit drives this outside Compose; windowState.placement lags, so we defer
                // the read with invokeLater to let Compose sync before we check.
                val windowStateListener =
                    java.awt.event.WindowStateListener { _ ->
                        if (OsUtil.isMac) {
                            SwingUtilities.invokeLater {
                                val isFs = windowState.placement == WindowPlacement.Fullscreen
                                UiState.isNativeFullscreen = isFs
                                UiState.isMaximized = windowState.placement == WindowPlacement.Maximized ||
                                    windowState.placement == WindowPlacement.Fullscreen
                            }
                        }
                    }
                window.addWindowStateListener(windowStateListener)

                val componentListener =
                    object : java.awt.event.ComponentAdapter() {
                        override fun componentResized(e: java.awt.event.ComponentEvent?) {
                            if (OsUtil.isMac) {
                                // componentResized fires after the window has settled, so
                                // windowState.placement is reliable here.
                                val isFs = windowState.placement == WindowPlacement.Fullscreen
                                UiState.isNativeFullscreen = isFs
                            }
                        }

                        override fun componentMoved(e: java.awt.event.ComponentEvent?) {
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
                    window.removeWindowStateListener(windowStateListener)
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
                    shutdownApp(windowState, lastNormalPlacement.value) { exitProcess(0) }
                }
            }

            LaunchedEffect(UiState.restartRequested) {
                if (UiState.restartRequested) {
                    AppLogger.info("Main", "Restarting application for setting change")
                    shutdownApp(windowState, lastNormalPlacement.value) {
                        DesktopBackupRestoreManager
                            .restart()
                            .getOrElse { exitProcess(1) }
                    }
                }
            }

            LaunchedEffect(UiState.updateManagerStarted) {
                if (UiState.updateManagerStarted) {
                    AppLogger.info("Main", "Update manager started, shutting down")
                    shutdownApp(windowState, lastNormalPlacement.value) { exitProcess(0) }
                }
            }

            fun onClose() {
                AppLogger.info("Main", "Application shutting down")
                shutdownApp(windowState, lastNormalPlacement.value) { exitProcess(0) }
            }

            val areWeInDarkMode = remember { mutableStateOf(false) }

            WindowFrame(
                onCloseRequest = { onClose() },
                lastNormalPlacement = lastNormalPlacement.value,
                darkTheme = areWeInDarkMode.value,
                state = windowState,
            ) { windowInset, contentInset, onMaximized, toggleFullscreen ->
                WaylandDensityProvider {
                    App(
                        onMaximized = { onMaximized() },
                        toggleWindowFullscreen = toggleFullscreen,
                        checkDarkMode = { areWeInDarkMode.value = it },
                        isLinux = isLinux,
                    )
                }
            }

            MiniplayerWindow()
        }

        // ComposeNativeTray is a composable that handles its own state
        with(ComposeTrayManager) {
            TrayIcon()
        }
    }
}
