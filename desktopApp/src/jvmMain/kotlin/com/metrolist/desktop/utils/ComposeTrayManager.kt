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
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.awt.EventQueue
import java.awt.Window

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

        // Build tooltip based on current track
        val tooltip =
            currentTrack?.let { track ->
                val state = if (isPlaying) "Playing" else "Paused"
                val artistStr = track.artists.joinToString { it.name }.takeIf { it.isNotBlank() } ?: "Unknown"
                "$state: ${track.title} • $artistStr"
            } ?: "Metrolist"

        @Suppress("DEPRECATION")
        Tray(
            iconPath = iconPath,
            windowsIconPath = windowsIconPath,
            tooltip = tooltip,
            menuContent = {
                // Current track info (if playing)
                currentTrack?.let { track ->
                    val titleLabel = track.title.takeIf { it.isNotBlank() } ?: "Unknown Title"
                    val artistLabel = "by " + (track.artists.joinToString { it.name }.takeIf { it.isNotBlank() } ?: "Unknown")
                    Item(label = titleLabel, isEnabled = false)
                    Item(label = artistLabel, isEnabled = false)
                    Divider()
                }

                // Playback controls
                Item(
                    label = if (isPlaying) "Pause" else "Play",
                ) {
                    PlayerState.togglePlay()
                }

                if (currentTrack != null) {
                    Item(label = "Next Track") {
                        PlayerState.skipNext()
                    }

                    Item(label = "Previous Track") {
                        PlayerState.skipPrevious()
                    }
                }

                Divider()

                // Window controls
                Item(
                    label = if (isWindowVisible.value) "Hide Window" else "Show Window",
                ) {
                    toggleWindow()
                }

                Item(label = "Show Miniplayer") {
                    PlayerState.showMiniplayer = true
                }

                Divider()

                // App controls
                Item(label = "Settings") {
                    UiState.showSettings = true
                    // Show window if hidden when opening settings
                    if (!isWindowVisible.value) {
                        showWindow()
                    }
                }

                Divider()

                Item(label = "Quit Metrolist") {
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
        withTimeoutOrNull(1000) { trayDisposed.await() }
        delay(50)
        windowState = null
        mainWindow = null
        onQuit = null
    }
}
