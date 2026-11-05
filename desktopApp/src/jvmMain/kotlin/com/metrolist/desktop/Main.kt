/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:Suppress("FunctionName")

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalComposeUiApi::class,
    ExperimentalFoundationApi::class,
)

package com.metrolist.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowScope
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import coil3.compose.setSingletonImageLoaderFactory
import com.materialkolor.ktx.isLight
import com.materialkolor.utils.ColorUtils
import com.metrolist.desktop.backup.DesktopBackupRestoreManager
import com.metrolist.desktop.crash.DesktopCrashRecovery
import com.metrolist.desktop.deviceconnect.DesktopDeviceConnect
import com.metrolist.desktop.di.composeStateModule
import com.metrolist.desktop.input.DesktopShortcutLayer
import com.metrolist.desktop.state.DesktopLocaleManager
import com.metrolist.desktop.state.app.AppState
import com.metrolist.desktop.state.app.DesktopNavigation
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.auth.AuthState
import com.metrolist.desktop.state.content.HomeState
import com.metrolist.desktop.state.content.LibraryContentState
import com.metrolist.desktop.state.content.LibraryState
import com.metrolist.desktop.state.playback.DesktopPlaybackController
import com.metrolist.desktop.state.playback.ListenTogetherState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.desktop.storage.DownloadManager
import com.metrolist.desktop.storage.DownloadState
import com.metrolist.desktop.storage.SongCacheManager
import com.metrolist.desktop.ui.WaylandDensityProvider
import com.metrolist.desktop.ui.components.DesktopMenuBar
import com.metrolist.desktop.ui.components.FloatingSearchOverlay
import com.metrolist.desktop.ui.components.FullscreenPlayerView
import com.metrolist.desktop.ui.components.LocalCaptionBarInsets
import com.metrolist.desktop.ui.components.MiniplayerWindow
import com.metrolist.desktop.ui.components.ShortcutsOverlay
import com.metrolist.desktop.ui.components.TokenLoginDialog
import com.metrolist.desktop.ui.components.VideoFullscreenOverlay
import com.metrolist.desktop.ui.layouts.ExpressLayout
import com.metrolist.desktop.ui.layouts.FocusedLayout
import com.metrolist.desktop.ui.layouts.LayoutUtils
import com.metrolist.desktop.ui.screens.DesktopOnboarding
import com.metrolist.desktop.ui.screens.LastFmArtistBrowser
import com.metrolist.desktop.ui.screens.LastFmArtistBrowserHost
import com.metrolist.desktop.ui.screens.LoginDialog
import com.metrolist.desktop.ui.screens.settings.ApplicationLogsDialog
import com.metrolist.desktop.ui.screens.settings.IntegrationsOverlay
import com.metrolist.desktop.ui.screens.settings.SettingsOverlay
import com.metrolist.desktop.ui.theme.MetrolistTheme
import com.metrolist.desktop.utils.AppLogger
import com.metrolist.desktop.utils.ComposeTrayManager
import com.metrolist.desktop.utils.DesktopImageLoader
import com.metrolist.desktop.utils.DesktopSingleInstance
import com.metrolist.desktop.utils.DesktopUrlHandler
import com.metrolist.desktop.utils.NativeMemoryTrimmer
import com.metrolist.desktop.utils.SentryManager
import com.metrolist.desktop.utils.SkiaCacheCleaner
import com.metrolist.desktop.utils.SystemMediaManager
import com.metrolist.desktop.utils.ThemeUtils
import com.metrolist.desktop.utils.WaylandScale
import com.metrolist.desktop.utils.WindowsAppIdentity
import com.metrolist.desktop.utils.configureDesktopJvmErrorFile
import com.metrolist.desktop.utils.configureLinuxWebKitRenderer
import com.metrolist.desktop.utils.isDesktopPlatformSupported
import com.metrolist.desktop.utils.resolveDesktopSeedColor
import com.metrolist.desktop.window.WindowFrame
import com.metrolist.desktop.window.WindowVisibility
import com.metrolist.desktop.window.restoreWindowPosition
import com.metrolist.desktop.youtube.DesktopPageBoundTokenHost
import com.metrolist.desktop.youtube.DesktopPageBoundTokenRuntime
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.auth.YouTubeSessionState
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.discord.DiscordRpcManager
import com.metrolist.shared.discord.observeDiscordInitialization
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_login
import com.metrolist.shared.generated.resources.action_not_now
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.copy
import com.metrolist.shared.generated.resources.desktop_display_unavailable
import com.metrolist.shared.generated.resources.desktop_platform_unsupported
import com.metrolist.shared.generated.resources.liked_songs
import com.metrolist.shared.generated.resources.ok
import com.metrolist.shared.generated.resources.playback_error
import com.metrolist.shared.generated.resources.technical_information
import com.metrolist.shared.generated.resources.youtube_session_expired_message
import com.metrolist.shared.generated.resources.youtube_session_expired_title
import com.metrolist.shared.scrobble.ScrobbleSessions
import com.metrolist.shared.settings.AppLayout
import com.metrolist.shared.settings.LibraryFilterType
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.defaultOpenTabRoot
import com.metrolist.shared.settings.defaultOpenTabScreen
import com.metrolist.shared.settings.desktopDefaultOpenTab
import com.metrolist.shared.settings.flushDesktopCredentialWarnings
import com.metrolist.shared.settings.flushDesktopSettings
import com.metrolist.shared.settings.recoverDesktopCredentials
import com.metrolist.shared.settings.refreshRecoveredDesktopCredentials
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongMetadataState
import com.metrolist.shared.state.applyContentRegion
import com.metrolist.shared.state.coreModule
import com.metrolist.shared.ui.components.AlertDialog
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.LocalDownloadedSongIds
import com.metrolist.shared.ui.components.PopupVisibility
import com.metrolist.shared.ui.navigation.LocalNavVisibilityScope
import com.metrolist.shared.ui.navigation.LocalNavigationContainerState
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.navigation.NavigationContentProvider
import com.metrolist.shared.ui.navigation.Navigator
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.ui.navigation.acceptsInput
import com.metrolist.shared.ui.navigation.blockInput
import com.metrolist.shared.ui.navigation.navigationContainerTransform
import com.metrolist.shared.ui.navigation.rememberNavigationMotion
import com.metrolist.shared.ui.navigation.rememberNavigationState
import com.metrolist.shared.ui.playback.LocalPlaybackController
import com.metrolist.shared.ui.utils.LocalMouseScrollFactors
import com.metrolist.shared.ui.utils.desktopMouseScrollFactors
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import com.metrolist.shared.utils.OsUtil
import com.metrolist.shared.utils.XdgUtils
import com.metrolist.shared.youtube.di.sharedModule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import sun.misc.Signal
import sun.misc.SignalHandler
import java.awt.EventQueue
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.sql.DriverManager
import java.util.concurrent.atomic.AtomicBoolean
import javax.imageio.ImageIO
import javax.swing.JOptionPane
import javax.swing.SwingUtilities
import kotlin.system.exitProcess
import java.awt.Color as AwtColor

@Composable
fun WindowScope.App(
    navigator: Navigator,
    onMaximized: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
    checkDarkMode: (Boolean) -> Unit,
    isLinux: Boolean = false,
) {
    val playbackController = remember { DesktopPlaybackController(AppState.scope) }
    val downloadStates = LibraryState.downloadStates
    val downloadedSongIds = remember(downloadStates) { downloadStates.filterValues { it == DownloadState.DOWNLOADED }.keys }
    NavigationContentProvider(
        LocalNavigator provides navigator,
        LocalNavigationContainerState provides navigator.state.containers,
        LocalPlaybackController provides playbackController,
        LocalDownloadedSongIds provides downloadedSongIds,
        LocalMouseScrollFactors provides desktopMouseScrollFactors(LocalDensity.current),
    ) {
        AppContent(navigator, onMaximized, toggleWindowFullscreen, checkDarkMode, isLinux)
    }
}

@Composable
private fun WindowScope.AppContent(
    navigator: Navigator,
    onMaximized: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
    checkDarkMode: (Boolean) -> Unit,
    isLinux: Boolean,
) {
    MetrolistTheme(
        seedColor =
            resolveDesktopSeedColor(UiState.seedColor),
    ) {
        val colorScheme = MaterialTheme.colorScheme
        val motion = rememberNavigationMotion()
        val isExpandedPlayerVisible = PlayerState.currentTrack != null && PlayerState.isExpanded
        checkDarkMode(
            if (isExpandedPlayerVisible && !UiState.showSettings && !UiState.isRefreshingApp) {
                Settings.shared.playerBackgroundStyle != PlayerBackgroundStyle.SOLID || !colorScheme.surfaceContainer.isLight()
            } else {
                !colorScheme.background.isLight()
            },
        )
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
        val rootFocusRequester = remember { FocusRequester() }
        val contentFocusRequester = remember { FocusRequester() }
        var isRootFocused by remember { mutableStateOf(false) }
        var isPlayerBackgroundFocused by remember { mutableStateOf(false) }
        val lastFmBrowser = remember { LastFmArtistBrowser().also { LastFM.renderedPageLoader = it::load } }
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
        var searchWasOpen by remember { mutableStateOf(false) }
        LaunchedEffect(UiState.showFloatingSearch) {
            if (UiState.showFloatingSearch) {
                searchWasOpen = true
            } else if (searchWasOpen) {
                contentFocusRequester.requestFocus()
                searchWasOpen = false
            }
        }
        LaunchedEffect(isExpandedPlayerVisible) {
            if (!isExpandedPlayerVisible && !UiState.showFloatingSearch) rootFocusRequester.requestFocus()
        }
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
                    .focusRequester(contentFocusRequester)
                    .focusRestorer(rootFocusRequester)
                    .focusGroup()
                    .clip(RoundedCornerShape(windowCornerRadius)),
        ) {
            LastFmArtistBrowserHost(lastFmBrowser)
            Box(
                Modifier
                    .fillMaxSize()
                    // A pointer handler in the native caption would prevent Windows from dragging it.
                    .windowInsetsPadding(LocalCaptionBarInsets.current.only(WindowInsetsSides.Top))
                    .focusRequester(rootFocusRequester)
                    .onFocusChanged { isRootFocused = it.isFocused }
                    .focusable()
                    // Only background hits reach this sibling; controls and overlays retain their focus.
                    .pointerInput(rootFocusRequester) {
                        detectTapGestures { rootFocusRequester.requestFocus() }
                    },
            )
            DesktopPageBoundTokenHost(GlobalContext.get().get<DesktopPageBoundTokenRuntime>())
            if (UiState.showIntegrationsSettings) {
                IntegrationsOverlay(colorScheme)
            }
            PopupVisibility(visible = UiState.showLogViewer) {
                ApplicationLogsDialog(onDismiss = { UiState.showLogViewer = false })
            }
            PopupVisibility(visible = UiState.showTokenLogin) {
                TokenLoginDialog(
                    onDismiss = { UiState.showTokenLogin = false },
                    onSaved = {
                        UiState.showTokenLogin = false
                        UiState.appRefreshKey++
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
                        AuthState.updateAuth(
                            cookie,
                            visitorData,
                            dataSyncId,
                            authUser,
                            accountInfo = GlobalYouTubeRepository.instance.lastAccountInfo,
                        )
                        UiState.showSignIn = false
                        UiState.showSwitchChannel = false
                        UiState.appRefreshKey++
                    },
                    isSwitchingChannel = isSwitchingChannel,
                )
            }
            PopupVisibility(visible = YouTubeSessionState.showExpiredSessionNotice) {
                AlertDialog(
                    onDismissRequest = YouTubeSessionState::dismissExpiredSessionNotice,
                    title = { Text(stringResource(Res.string.youtube_session_expired_title)) },
                    text = {
                        Text(
                            stringResource(Res.string.youtube_session_expired_message),
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                YouTubeSessionState.dismissExpiredSessionNotice()
                                UiState.showSignIn = true
                                UiState.showSwitchChannel = false
                            },
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            Text(stringResource(Res.string.action_login))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = YouTubeSessionState::dismissExpiredSessionNotice, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(Res.string.action_not_now))
                        }
                    },
                )
            }
            PopupVisibility(visible = PlayerState.showPlayerError) {
                AlertDialog(
                    onDismissRequest = { PlayerState.showPlayerError = false },
                    title = { Text(stringResource(Res.string.playback_error)) },
                    text = {
                        val details = PlayerState.playerErrorDetails
                        Column(Modifier.heightIn(max = 360.dp).verticalScrollWithDrag(rememberScrollState())) {
                            Text(PlayerState.playerErrorMessage)
                            if (details.isNotBlank()) {
                                Text(
                                    stringResource(Res.string.technical_information),
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                                )
                                SelectionContainer {
                                    Text(details, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { PlayerState.showPlayerError = false }, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(Res.string.ok))
                        }
                    },
                    dismissButton =
                        PlayerState.playerErrorDetails.takeIf { it.isNotBlank() }?.let { details ->
                            {
                                TextButton(
                                    onClick = { AppState.copyToClipboard("${PlayerState.playerErrorMessage}\n\n$details") },
                                    shapes = ButtonDefaults.shapes(),
                                ) {
                                    Text(stringResource(Res.string.copy))
                                }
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
                    clearPointerFocus = { rootFocusRequester.requestFocus() },
                    onForward = { navigator.goForward() },
                    modifier = Modifier.fillMaxSize(),
                    isPlaybackBackgroundFocused = {
                        isRootFocused || (isExpandedPlayerVisible && isPlayerBackgroundFocused)
                    },
                    onRefresh = { LayoutUtils.refreshCurrentPage(navigator.state.currentRoute) },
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
                                    AppLayout.COMFORTABLE,
                                    AppLayout.EXPRESS,
                                    -> ExpressLayout(onMaximized, toggleWindowFullscreen) { rootFocusRequester.requestFocus() }

                                    AppLayout.DYNAMIC,
                                    AppLayout.FOCUSED,
                                    -> FocusedLayout(onMaximized, toggleWindowFullscreen) { rootFocusRequester.requestFocus() }
                                }
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = isExpandedPlayerVisible,
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                CompositionLocalProvider(LocalNavVisibilityScope provides this) {
                    Box(modifier = Modifier.fillMaxSize().navigationContainerTransform("player", MaterialTheme.shapes.large)) {
                        FullscreenPlayerView(
                            seedColor = UiState.seedColor,
                            toggleFullscreen = { toggleWindowFullscreen() },
                            onBackgroundFocusChanged = { isPlayerBackgroundFocused = it },
                            onFocus = {
                                window.requestFocus()
                            },
                        )
                    }
                }
            }
            VideoFullscreenOverlay(colorScheme, toggleWindowFullscreen)
            if (UiState.isRefreshingApp) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = colorScheme.surface.copy(alpha = 0.94f),
                ) {
                    LoadingScreen()
                }
            }
            AnimatedVisibility(
                visible = UiState.showSettings,
                enter = motion.popupEnter,
                exit = motion.popupExit,
            ) {
                Box(Modifier.blockInput(!transition.acceptsInput(EnterExitState.Visible))) {
                    SettingsOverlay(colorScheme)
                }
            }
            SnackbarHost(AppState.snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
        }

        if (UiState.showFloatingSearch) {
            FloatingSearchOverlay(
                colorScheme = colorScheme,
                onDismiss = { UiState.showFloatingSearch = false },
            )
        }

        AnimatedVisibility(
            visible = UiState.showShortcutsDialog,
            enter = motion.popupEnter,
            exit = motion.popupExit,
        ) {
            Box(Modifier.blockInput(!transition.acceptsInput(EnterExitState.Visible))) {
                ShortcutsOverlay(
                    colorScheme = colorScheme,
                    onDismiss = { UiState.showShortcutsDialog = false },
                )
            }
        }
    }
}

private fun Color.toAwtColor(): AwtColor = AwtColor(red, green, blue, alpha)

private val isShuttingDown = AtomicBoolean(false)
private val applicationScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
private val shutdownScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
private var uiVisible by mutableStateOf(true)
private val uiDisposed = CompletableDeferred<Unit>()
private const val UI_DISPOSE_TIMEOUT_MS = 500L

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
            val _ =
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
        probe?.let { val _ = runCatching { Files.deleteIfExists(it) } }
    }
}

private fun configureLinuxWindowIdentity() {
    if (!OsUtil.isLinux) return
    System.setProperty("awt.app.id", "Metrolist")
    val _ =
        runCatching {
            val xToolkit = Class.forName("sun.awt.X11.XToolkit")
            xToolkit.getDeclaredField("awtAppClassName").apply {
                isAccessible = true
                set(null, "Metrolist")
            }
        }
}

private fun shutdownApp(onComplete: () -> Unit) {
    if (!isShuttingDown.compareAndSet(false, true)) return
    shutdownScope.launch {
        try {
            // Bounded: after a fatal error the composition may never dispose, and cleanup must still run.
            withTimeoutOrNull(UI_DISPOSE_TIMEOUT_MS) {
                withContext(Dispatchers.Main) { uiVisible = false }
                uiDisposed.await()
            }
            val deviceConnectRelease = launch { val _ = runCatching { DesktopDeviceConnect.manager.release() } }
            val _ = runCatching { PlayerState.release() }
            val _ = runCatching { DiscordRpcManager.destroy() }
            val _ = runCatching { ComposeTrayManager.cleanup() }
            val _ = runCatching { SongCacheManager.release() }
            val _ = runCatching { DownloadManager.release() }
            val _ = runCatching { SystemMediaManager.shutdown() }
            val _ = runCatching { AppState.release() }
            val _ = runCatching { PlayerState.player.release() }
            val _ = runCatching { DesktopImageLoader.release() }
            val _ = runCatching { SentryManager.shutdown() }
            deviceConnectRelease.join()
            val _ = runCatching { applicationScope.coroutineContext[Job]?.cancelAndJoin() }
            val _ = runCatching { stopKoin() }
            runCatching { flushDesktopSettings() }.onFailure { it.printStackTrace() }
            val _ = runCatching { AppLogger.shutdown() }
        } finally {
            DesktopSingleInstance.release()
            EventQueue.invokeLater(onComplete)
        }
    }
}

internal fun runBoundedShutdown(
    timeoutMillis: Long = 2_000L,
    beginShutdown: ((() -> Unit) -> Unit),
    terminate: () -> Unit,
    forceTerminate: () -> Unit,
) {
    val isTerminating = AtomicBoolean(false)
    val terminateOnce = { if (isTerminating.compareAndSet(false, true)) terminate() }
    Thread({
        val _ = runCatching { Thread.sleep(timeoutMillis) }
        forceTerminate()
    }, "ShutdownWatchdog").apply {
        priority = Thread.MAX_PRIORITY
        start()
    }
    Thread({
        try {
            beginShutdown(terminateOnce)
        } catch (_: Throwable) {
            terminateOnce()
        }
    }, "ShutdownCleanup").apply {
        priority = Thread.MAX_PRIORITY
        start()
    }
}

private fun installGracefulShutdownSignals() {
    val handler =
        SignalHandler { signal ->
            AppLogger.info("Main", "Received ${signal.name} signal, shutting down")
            runBoundedShutdown(
                beginShutdown = ::shutdownApp,
                terminate = { exitProcess(0) },
                forceTerminate = { Runtime.getRuntime().halt(0) },
            )
        }
    val _ = runCatching { Signal.handle(Signal("TERM"), handler) }
    val _ = runCatching { Signal.handle(Signal("INT"), handler) }
}

fun main() {
    main(emptyArray())
}

fun main(args: Array<String>) {
    val recoveryIndex = args.indexOf(DesktopCrashRecovery.ARGUMENT)
    val pendingReport = if (recoveryIndex < 0) runCatching { DesktopCrashRecovery.store.pendingReportId() }.getOrNull() else null
    if (recoveryIndex >= 0 || pendingReport != null) {
        // A fresh process with no app services or recovery handler: recovery cannot loop.
        DesktopCrashRecovery.show(pendingReport ?: args.getOrElse(recoveryIndex + 1) { "" })
        return
    }
    DesktopCrashRecovery.install()
    try {
        configureDesktopJvmErrorFile()
        NativeMemoryTrimmer.limitArenasByReexec()
        val _ = runCatching { System.getProperty("metrolist.cds.cache")?.let { File(it).mkdirs() } }
        runDesktopApp(args)
    } catch (error: Throwable) {
        Thread.getDefaultUncaughtExceptionHandler()?.uncaughtException(Thread.currentThread(), error)
    }
}

private fun runDesktopApp(args: Array<String>) {
    if (!isDesktopPlatformSupported()) {
        val message = runBlocking { getString(Res.string.desktop_platform_unsupported) }
        System.err.println(message)
        if (!GraphicsEnvironment.isHeadless()) {
            val _ =
                runCatching {
                    JOptionPane.showMessageDialog(null, message, runBlocking { getString(Res.string.app_name) }, JOptionPane.ERROR_MESSAGE)
                }
        }
        exitProcess(1)
    }
    val isLinux = OsUtil.isLinux
    if (OsUtil.isWindows) {
        System.setProperty("compose.scrolling.smooth.enabled", "false")
        WindowsAppIdentity.initialize(runBlocking { getString(Res.string.app_name) })
    }
    if (OsUtil.isMac) {
        if (System.getProperty("skiko.renderApi") == null && System.getenv("SKIKO_RENDER_API") == null) {
            System.setProperty("skiko.renderApi", "METAL")
        }
    }
    configureLinuxWindowIdentity()
    if (isLinux) {
        configureLinuxWebKitRenderer()
        if (!WaylandScale.ensureDisplay()) {
            System.err.println(runBlocking { getString(Res.string.desktop_display_unavailable) })
            exitProcess(1)
        }
    }
    System.setProperty("org.bytedeco.javacpp.maxPhysicalBytes", "0")
    System.setProperty("org.bytedeco.javacpp.maxBytes", "0")
    if (!DesktopSingleInstance.acquire(args)) return
    if (!startupRuntimeAvailable()) {
        DesktopSingleInstance.release()
        exitProcess(1)
    }
    DesktopUrlHandler.install()
    args.firstOrNull { DesktopUrlHandler.canHandle(it) }?.let { url ->
        DesktopUrlHandler.handleUrl(url)
    }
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

    // Apply Wayland scale detection for Linux
    if (isLinux) {
        println("[Main] Linux detected, applying Wayland scale")
        WaylandScale.detectAndApply()
    }

    // Initialize logging only after settings migration to avoid java.util.prefs/JUL class-init deadlocks.
    AppLogger.initialize(applicationScope)
    AppLogger.setEnabled(settings.enableLogging)
    flushDesktopCredentialWarnings()
    if (settings.desktopOnboardingComplete) SentryManager.initialize()

    AppLogger.info("Main", "Metrolist starting up")
    AppLogger.info("Main", "OS: ${OsUtil.name}")
    val javaVersion = Runtime.version()
    AppLogger.info(
        "Main",
        "Java Version: feature=${javaVersion.feature()} interim=${javaVersion.interim()} " +
            "update=${javaVersion.update()} patch=${javaVersion.patch()}",
    )
    AppLogger.info("Main", "App Version: ${BuildConfig.APP_VERSION}")

    startKoin {
        modules(
            coreModule,
            sharedModule,
            composeStateModule,
        )
    }
    SongMetadataState.bind(GlobalContext.get().get<MusicDatabase>(), applicationScope)

    SystemMediaManager.onQuit = {
        AppLogger.info("Main", "Media controls requested quit, shutting down")
        shutdownApp { exitProcess(0) }
    }

    SkiaCacheCleaner.initialize()
    NativeMemoryTrimmer.initialize()

    // Content region and language are resolved and applied by applyContentRegion below.

    applicationScope.launch {
        observeDiscordInitialization { DiscordRpcManager.init(GlobalYouTube.client) }
    }

    LastFM.initialize(
        apiKey = BuildConfig.LASTFM_API_KEY,
        secret = BuildConfig.LASTFM_SECRET,
    )

    LastFM.sessionKey = settings.lastFmSession.ifBlank { null }
    ScrobbleSessions
        .restorePersistedAccounts()

    val systemJvmLocale = DesktopLocaleManager.systemLocale

    GlobalYouTube.applyContentRegion(
        contentCountry = settings.contentCountry,
        contentLanguage = settings.contentLanguage,
        systemLocale = systemJvmLocale,
    )

    fun fetchAnonymousVisitorData() {
        applicationScope.launchVisitorDataFetch(
            shouldFetch = !settings.credentialsPending && settings.innerTubeCookie.isBlank() && settings.visitorData.isBlank(),
            fetch = {
                AppLogger.info("Main", "Fetching visitor data for unauthenticated user...")
                GlobalInnerTube.instance.fetchFreshVisitorData()
            },
            save = saveVisitorData@{
                if (settings.credentialsPending || settings.innerTubeCookie.isNotBlank() ||
                    settings.visitorData.isNotBlank()
                ) {
                    return@saveVisitorData
                }
                settings.visitorData = it
                GlobalYouTube.updateSession(
                    cookie = settings.innerTubeCookie,
                    visitorData = it,
                    dataSyncId = settings.dataSyncId,
                    authUser = settings.innerTubeAuthUser,
                    useLoginForBrowse = false,
                )
                AppLogger.info("Main", "Visitor data fetched")
            },
            onBlank = { AppLogger.warning("Main", "Visitor data fetch returned null/blank") },
            onFailure = { AppLogger.warning("Main", "Visitor data fetch failed", it) },
        )
    }
    fetchAnonymousVisitorData()

    AuthState.loadSession()
    if (isLinux || OsUtil.isMac) {
        applicationScope.launch(Dispatchers.IO) {
            var retryDelayMs = 1_000L
            while (true) {
                when (recoverDesktopCredentials()) {
                    null -> {
                        if (!isLinux) break
                        retryDelayMs = 1_000L
                    }

                    true -> {
                        withContext(Dispatchers.Main) {
                            refreshRecoveredDesktopCredentials()
                            ScrobbleSessions.restorePersistedAccounts()
                            if (settings.enableDiscordIntegration) {
                                DiscordRpcManager.init(GlobalYouTube.client)
                            }
                            settings.discordAccessToken.takeIf { it.isNotBlank() }?.let(DiscordRpcManager::reconnectWithToken)
                            GlobalYouTube.applyContentRegion(
                                contentCountry = settings.contentCountry,
                                contentLanguage = settings.contentLanguage,
                                systemLocale = systemJvmLocale,
                            )
                            AuthState.loadSession()
                            fetchAnonymousVisitorData()
                        }
                        applicationScope.launch(Dispatchers.Default) { DesktopDeviceConnect.manager.restoreIfEnabled(Unit) }
                        retryDelayMs = 1_000L
                    }

                    false -> {
                        retryDelayMs = (retryDelayMs * 2).coerceAtMost(30_000L)
                    }
                }
                delay(retryDelayMs)
            }
        }
    }
    ListenTogetherState.initialize()

    applicationScope.launch(Dispatchers.Default) {
        if (!settings.credentialsPending) DesktopDeviceConnect.manager.restoreIfEnabled(Unit)
    }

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
    ThemeUtils.getCurrentThemeIsDark()

    application {
        if (!uiVisible) {
            SideEffect { uiDisposed.complete(Unit) }
            // Keep the application alive until shutdown cleanup invokes its completion callback.
            LaunchedEffect(Unit) { awaitCancellation() }
            return@application
        }
        val savedWidth = Settings.shared.savedWidth
        val savedHeight = Settings.shared.savedHeight

        val windowPlacement =
            remember {
                WindowPlacement.entries.firstOrNull { it.name == Settings.shared.desktopWindowPlacement } ?: WindowPlacement.Floating
            }
        val savedPosition =
            remember {
                restoreWindowPosition(
                    Settings.shared.desktopWindowPosition,
                    GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.map { it.defaultConfiguration.bounds },
                )
            }

        val windowState =
            rememberWindowState(
                placement = windowPlacement,
                position = savedPosition?.let { WindowPosition(it.x.dp, it.y.dp) } ?: WindowPosition(Alignment.Center),
                size = DpSize(savedWidth.coerceAtLeast(800).dp, savedHeight.coerceAtLeast(500).dp),
            )

        var lastFloatingSize by remember { mutableStateOf(windowState.size) }
        var lastFloatingPosition by remember { mutableStateOf(windowState.position) }
        SideEffect {
            if (windowState.placement == WindowPlacement.Floating) {
                lastFloatingSize = windowState.size
                lastFloatingPosition = windowState.position
            }
        }
        DisposableEffect(windowState) {
            onDispose {
                Settings.shared.savedWidth = lastFloatingSize.width.value.toInt()
                Settings.shared.savedHeight = lastFloatingSize.height.value.toInt()
                (lastFloatingPosition as? WindowPosition.Absolute)?.let {
                    Settings.shared.desktopWindowPosition = "${it.x.value.toInt()},${it.y.value.toInt()}"
                }
                Settings.shared.desktopWindowPlacement = windowState.placement.name
            }
        }

        val lastNormalPlacement =
            remember {
                mutableStateOf(windowPlacement.takeUnless { it == WindowPlacement.Fullscreen } ?: WindowPlacement.Floating)
            }

        LaunchedEffect(windowState.placement) {
            if (windowState.placement != WindowPlacement.Fullscreen) {
                lastNormalPlacement.value = windowState.placement
            }
            UiState.isMaximized =
                windowState.placement == WindowPlacement.Maximized || windowState.placement == WindowPlacement.Fullscreen
            UiState.isNativeFullscreen = windowState.placement == WindowPlacement.Fullscreen
        }

        @Suppress("DEPRECATION")
        val logoPainter = painterResource("logo.svg")
        val iconColor =
            resolveDesktopSeedColor(UiState.seedColor)

        val dynamicIcon =
            remember(iconColor) {
                object : Painter() {
                    override val intrinsicSize: Size = Size(256f, 256f)

                    override fun DrawScope.onDraw() {
                        drawCircle(
                            brush =
                                Brush.linearGradient(
                                    colors =
                                        listOf(
                                            iconColor.copy(alpha = 0.8f),
                                            iconColor,
                                            iconColor.copy(alpha = 0.6f),
                                        ),
                                    start = Offset(0f, 0f),
                                    end = Offset(size.width, size.height),
                                ),
                            radius = size.minDimension / 2,
                            center = center,
                        )

                        drawCircle(
                            color = iconColor,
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
                                                    if (ColorUtils.calculateLuminance(iconColor.toArgb()) > 0.4) {
                                                        Color(
                                                            red = (iconColor.red / 255) * (32 / 255),
                                                            green = (iconColor.green / 255) * (32 / 255),
                                                            blue = (iconColor.blue / 255) * (32 / 255),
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

        val startRoute =
            remember {
                when (defaultOpenTabRoot(Settings.shared.desktopDefaultOpenTab())) {
                    "SEARCH" -> {
                        Screen.Search
                    }

                    "LIBRARY" -> {
                        Settings.shared.libraryFilter = LibraryFilterType.DEFAULT
                        Screen.Library
                    }

                    else -> {
                        Screen.Home
                    }
                }
            }
        // All nav-rail destinations are top-level; none of them should show the global back arrow.
        val topLevelRoutes =
            remember {
                setOf(
                    Screen.Home,
                    Screen.Search,
                    Screen.Library,
                    Screen.History,
                    Screen.Statistics,
                    Screen.ListenTogether,
                )
            }
        val navigationState =
            rememberNavigationState(
                startRoute,
                topLevelRoutes,
                initialDestination = remember { defaultOpenTabScreen(Settings.shared.desktopDefaultOpenTab()) },
            )
        val navigator = remember(navigationState) { Navigator(navigationState) }
        DisposableEffect(navigator) {
            DesktopNavigation.bind(navigator)
            onDispose { DesktopNavigation.unbind(navigator) }
        }

        Window(
            onCloseRequest = {
                shutdownApp { exitProcess(0) }
            },
            title = if (BuildConfig.DEBUG) "Metrolist Debug" else "Metrolist",
            state = windowState,
            undecorated = isLinux && !useSystemWindowFrame,
            transparent = false,
            icon = dynamicIcon,
        ) {
            LaunchedEffect(window) {
                val _ =
                    runCatching {
                        val icon =
                            Thread
                                .currentThread()
                                .contextClassLoader
                                .getResourceAsStream("logo.png")
                                ?.use(ImageIO::read)
                        if (icon != null) (window as? Frame)?.iconImage = icon
                    }
            }

            if (OsUtil.isMac) {
                DesktopMenuBar(
                    navigator = navigator,
                    windowState = windowState,
                    toggleWindowFullscreen = {
                        windowState.placement =
                            if (windowState.placement == WindowPlacement.Fullscreen) {
                                lastNormalPlacement.value
                            } else {
                                WindowPlacement.Fullscreen
                            }
                    },
                    onRefresh = {
                        UiState.isRefreshingApp = true
                        LibraryContentState.fetchLibraryData(force = true)
                        UiState.appRefreshKey++
                        HomeState.fetchHomeData {
                            UiState.isRefreshingApp = false
                        }
                    },
                    onCloseWindow = {
                        shutdownApp { exitProcess(0) }
                    },
                )
            }

            LaunchedEffect(Unit) {
                HomeState.setLikedSongsName(getString(Res.string.liked_songs))
                try {
                    window.minimumSize = java.awt.Dimension(800, 500)
                } catch (_: Exception) {
                }
            }

            DisposableEffect(useSystemWindowFrame) {
                if (OsUtil.isMac && !useSystemWindowFrame) {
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
                            ComposeTrayManager.setWindowVisible(false)
                        }

                        override fun windowDeiconified(e: WindowEvent?) {
                            ComposeTrayManager.setWindowVisible(true)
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

                var preFullscreenSize: java.awt.Dimension? = null
                var preFullscreenLocation: java.awt.Point? = null

                val componentListener =
                    object : java.awt.event.ComponentAdapter() {
                        override fun componentResized(e: java.awt.event.ComponentEvent?) {
                            if (OsUtil.isMac) {
                                // componentResized fires after the window has settled, so
                                // windowState.placement is reliable here.
                                val isFs = windowState.placement == WindowPlacement.Fullscreen
                                if (!isFs) {
                                    // Save the user's manual window size and position while floating
                                    preFullscreenSize = window.size
                                    preFullscreenLocation = window.location
                                }
                                UiState.isNativeFullscreen = isFs
                            }
                        }

                        override fun componentMoved(e: java.awt.event.ComponentEvent?) {
                            if (OsUtil.isMac) {
                                if (windowState.placement != WindowPlacement.Fullscreen) {
                                    preFullscreenLocation = window.location
                                }
                                if (!useSystemWindowFrame && windowState.placement == WindowPlacement.Floating &&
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
                    }
                window.addComponentListener(componentListener)

                onDispose {
                    window.removeWindowListener(listener)
                    window.removeWindowStateListener(windowStateListener)
                    window.removeComponentListener(componentListener)
                }
            }

            LaunchedEffect(window) {
                SystemMediaManager.initialize()
                SystemMediaManager.onRaise = ComposeTrayManager::showWindow
            }

            LaunchedEffect(window) {
                ComposeTrayManager.initialize(windowState, window) {
                    shutdownApp { exitProcess(0) }
                }
                DesktopSingleInstance.setRestoreHandler { payload ->
                    ComposeTrayManager.showWindow()
                    if (DesktopUrlHandler.canHandle(payload)) {
                        DesktopUrlHandler.handleUrl(payload)
                    }
                }
                DesktopUrlHandler.onUiReady()
            }

            LaunchedEffect(UiState.restartRequested) {
                if (UiState.restartRequested) {
                    AppLogger.info("Main", "Restarting application for setting change")
                    shutdownApp {
                        DesktopBackupRestoreManager
                            .restart()
                            .getOrElse { exitProcess(1) }
                    }
                }
            }

            LaunchedEffect(UiState.updateManagerStarted) {
                if (UiState.updateManagerStarted) {
                    AppLogger.info("Main", "Update manager started, shutting down")
                    shutdownApp { exitProcess(0) }
                }
            }

            fun onClose() {
                AppLogger.info("Main", "Application shutting down")
                shutdownApp { exitProcess(0) }
            }

            val areWeInDarkMode = remember { mutableStateOf(false) }

            WindowVisibility(window) {
                WindowFrame(
                    onCloseRequest = { onClose() },
                    lastNormalPlacement = lastNormalPlacement.value,
                    darkTheme = areWeInDarkMode.value,
                    state = windowState,
                ) { _, contentInset, onMaximized, toggleFullscreen ->
                    CompositionLocalProvider(LocalCaptionBarInsets provides contentInset) {
                        WaylandDensityProvider {
                            App(
                                navigator = navigator,
                                onMaximized = { onMaximized() },
                                toggleWindowFullscreen = toggleFullscreen,
                                checkDarkMode = { areWeInDarkMode.value = it },
                                isLinux = isLinux,
                            )
                        }
                    }
                }
            }

            MiniplayerWindow()
        }

        // ComposeNativeTray is a composable that handles its own state
        ComposeTrayManager.TrayIcon()
    }
}
