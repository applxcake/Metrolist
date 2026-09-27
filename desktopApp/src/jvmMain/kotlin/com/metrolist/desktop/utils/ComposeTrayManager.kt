package com.metrolist.desktop.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import com.kdroid.composetray.tray.api.Tray
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.playback.ListenTogetherState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.tray_by
import com.metrolist.shared.generated.resources.tray_hide_window
import com.metrolist.shared.generated.resources.tray_next_track
import com.metrolist.shared.generated.resources.tray_pause
import com.metrolist.shared.generated.resources.tray_play
import com.metrolist.shared.generated.resources.tray_previous_track
import com.metrolist.shared.generated.resources.tray_quit_metrolist
import com.metrolist.shared.generated.resources.tray_settings
import com.metrolist.shared.generated.resources.tray_show_miniplayer
import com.metrolist.shared.generated.resources.tray_show_window
import com.metrolist.shared.generated.resources.tray_tooltip_paused
import com.metrolist.shared.generated.resources.tray_tooltip_playing
import com.metrolist.shared.generated.resources.tray_unknown
import com.metrolist.shared.generated.resources.tray_unknown_title
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource
import java.awt.EventQueue
import java.awt.Window
import kotlin.time.Duration.Companion.milliseconds

/**
 * Modern system tray manager using ComposeNativeTray
 * Provides native Linux, Windows, and macOS system tray support
 */
object ComposeTrayManager {
    private var windowState: WindowState? = null
    private var mainWindow: Window? = null
    private var onQuit: (() -> Unit)? = null
    private var isWindowVisible = mutableStateOf(true)
    private val trayEnabled = mutableStateOf(true)
    private var trayDisposed = CompletableDeferred(Unit)

    // Theme colors from Compose
    private var isDarkTheme: Boolean = false

    // Optional theme override (set from Compose side)
    private var useThemeColors: Boolean = false
    private var themeBgColor: Color? = null
    private var themeFgColor: Color? = null
    private var themeBorderColor: Color? = null

    fun initialize(
        mainWindowState: WindowState,
        mainWindow: Window,
        onQuit: () -> Unit,
    ) {
        windowState = mainWindowState
        this.mainWindow = mainWindow
        this.onQuit = onQuit
        trayDisposed = CompletableDeferred()
        trayEnabled.value = true
    }

    fun setThemeColors(
        bgArgb: Int,
        fgArgb: Int,
        borderArgb: Int,
        dark: Boolean,
    ) {
        try {
            useThemeColors = true
            themeBgColor = Color(bgArgb)
            themeFgColor = Color(fgArgb)
            themeBorderColor = Color(borderArgb)
            isDarkTheme = dark
        } catch (_: Exception) {
            // ignore invalid colors
        }
    }

    fun toggleWindow() {
        windowState?.let { state ->
            if (state.isMinimized) {
                state.isMinimized = false
                isWindowVisible.value = true
            } else {
                state.isMinimized = true
                isWindowVisible.value = false
            }
        }
    }

    fun showWindow() {
        EventQueue.invokeLater {
            windowState?.let { state ->
                state.isMinimized = false
                if (state.placement == WindowPlacement.Fullscreen) state.placement = WindowPlacement.Floating
                isWindowVisible.value = true
            }
            mainWindow?.let { window ->
                window.isVisible = true
                window.toFront()
                window.requestFocus()
            }
        }
    }

    fun setWindowVisible(visible: Boolean) {
        isWindowVisible.value = visible
    }

    @Composable
    private fun rememberMacOsMenuBarIsDark(): Boolean {
        var isDark by remember {
            mutableStateOf(
                runCatching<Boolean> {
                    com.kdroid.composetray.lib.mac.MacOSMenuBarThemeDetector
                        .isDark()
                }.getOrDefault(true),
            )
        }
        DisposableEffect(Unit) {
            val listener =
                java.util.function.Consumer<Boolean> { dark ->
                    isDark = dark
                }
            runCatching {
                com.kdroid.composetray.lib.mac.MacOSMenuBarThemeDetector
                    .registerListener(listener)
            }
            onDispose {
                runCatching {
                    com.kdroid.composetray.lib.mac.MacOSMenuBarThemeDetector
                        .removeListener(listener)
                }
            }
        }
        return isDark
    }

    @Composable
    fun ApplicationScope.TrayIcon() {
        if (!trayEnabled.value) return
        val isPlaying = PlayerState.isPlaying
        val currentTrack = PlayerState.currentTrack
        val isListenTogetherGuest = ListenTogetherState.isListenTogetherGuest()

        // File icons bypass ComposeNativeTray's renderer, which is incompatible with the current Skia ABI.
        val isMac = remember { System.getProperty("os.name").contains("Mac", ignoreCase = true) }
        val isMacDarkMenu = if (isMac) rememberMacOsMenuBarIsDark() else true

        val iconPath =
            remember(isMac, isMacDarkMenu) {
                val resourceName = if (isMac && !isMacDarkMenu) "/logo_dark.png" else "/logo.png"
                requireNotNull(ComposeTrayManager::class.java.getResource(resourceName)).toExternalForm()
            }
        val windowsIconPath =
            remember { requireNotNull(ComposeTrayManager::class.java.getResource("/logo.ico")).toExternalForm() }

        val strUnknownTitle = stringResource(Res.string.tray_unknown_title)
        val strUnknown = stringResource(Res.string.tray_unknown)
        val strPlay = stringResource(Res.string.tray_play)
        val strPause = stringResource(Res.string.tray_pause)
        val strNextTrack = stringResource(Res.string.tray_next_track)
        val strPreviousTrack = stringResource(Res.string.tray_previous_track)
        val strHideWindow = stringResource(Res.string.tray_hide_window)
        val strShowWindow = stringResource(Res.string.tray_show_window)
        val strShowMiniplayer = stringResource(Res.string.tray_show_miniplayer)
        val strSettings = stringResource(Res.string.tray_settings)
        val strQuitMetrolist = stringResource(Res.string.tray_quit_metrolist)
        val strTrayByTemplate = stringResource(Res.string.tray_by)

        // Build tooltip based on current track
        val tooltip =
            currentTrack?.let { track ->
                val artistStr = track.artists.joinToString { it.name }.takeIf { it.isNotBlank() } ?: strUnknown
                val title = track.title.takeIf { it.isNotBlank() } ?: strUnknownTitle
                if (isPlaying) {
                    stringResource(Res.string.tray_tooltip_playing, title, artistStr)
                } else {
                    stringResource(Res.string.tray_tooltip_paused, title, artistStr)
                }
            } ?: "Metrolist"

        @Suppress("DEPRECATION")
        Tray(
            iconPath = iconPath,
            windowsIconPath = windowsIconPath,
            tooltip = tooltip,
            menuContent = {
                // Current track info (if playing)
                currentTrack?.let { track ->
                    val titleLabel = track.title.takeIf { it.isNotBlank() } ?: strUnknownTitle
                    val artistStr = track.artists.joinToString { it.name }.takeIf { it.isNotBlank() } ?: strUnknown
                    val artistLabel = String.format(strTrayByTemplate, artistStr)
                    Item(label = titleLabel, isEnabled = false)
                    Item(label = artistLabel, isEnabled = false)
                    Divider()
                }

                // Playback controls
                if (!isListenTogetherGuest) {
                    Item(
                        label = if (isPlaying) strPause else strPlay,
                    ) {
                        PlayerState.togglePlay()
                    }

                    if (currentTrack != null) {
                        Item(label = strNextTrack) {
                            PlayerState.skipNext()
                        }

                        Item(label = strPreviousTrack) {
                            PlayerState.skipPrevious()
                        }
                    }

                    Divider()
                }

                // Window controls
                Item(
                    label = if (isWindowVisible.value) strHideWindow else strShowWindow,
                ) {
                    toggleWindow()
                }

                Item(label = strShowMiniplayer) {
                    PlayerState.showMiniplayer = true
                }

                Divider()

                // App controls
                Item(label = strSettings) {
                    UiState.showSettings = true
                    // Show window if hidden when opening settings
                    if (!isWindowVisible.value) {
                        showWindow()
                    }
                }

                Divider()

                Item(label = strQuitMetrolist) {
                    onQuit?.invoke()
                }
            },
        )
        DisposableEffect(Unit) {
            onDispose { trayDisposed.complete(Unit) }
        }
    }

    suspend fun cleanup() {
        withContext(Dispatchers.Main) { trayEnabled.value = false }
        withTimeoutOrNull(1000.milliseconds) { trayDisposed.await() }
        delay(50.milliseconds)
        windowState = null
        mainWindow = null
        onQuit = null
    }
}
