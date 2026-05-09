package com.metrolist.composeApp.utils

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.ApplicationScope
import com.kdroid.composetray.tray.api.TrayApp
import com.kdroid.composetray.tray.api.ExperimentalTrayAppApi
import com.kdroid.composetray.menu.api.TrayMenuBuilder
import com.kdroid.composetray.utils.isMenuBarInDarkMode
import com.metrolist.composeApp.state.PlayerState
import com.metrolist.shared.settings.Settings
import com.metrolist.composeApp.state.UiState
import java.awt.image.BufferedImage

/**
 * Modern system tray manager using ComposeNativeTray
 * Provides native Linux, Windows, and macOS system tray support
 */
object ComposeTrayManager {
    private var windowState: WindowState? = null
    private var isWindowVisible = mutableStateOf(true)
    
    // Theme colors from Compose
    private var isDarkTheme: Boolean = false
    
    // Optional theme override (set from Compose side)
    private var useThemeColors: Boolean = false
    private var themeBgColor: Color? = null
    private var themeFgColor: Color? = null
    private var themeBorderColor: Color? = null
    
    fun initialize(mainWindowState: WindowState) {
        windowState = mainWindowState
    }
    
    /**
     * Allow Compose side to push theme color overrides into the tray manager.
     * `bgArgb`, `fgArgb`, and `borderArgb` are ARGB ints from Compose `toArgb()`.
     */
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
        windowState?.let { state ->
            state.isMinimized = false
            state.placement = WindowPlacement.Floating
            isWindowVisible.value = true
        }
    }
    
    @OptIn(ExperimentalTrayAppApi::class)
    @Composable
    fun ApplicationScope.TrayIcon() {
        val isPlaying = PlayerState.isPlaying
        val currentTrack = PlayerState.currentTrack
        
        // Detect menu bar theme for proper icon colors
        val isMenuBarDark = isMenuBarInDarkMode()
        
        // Use different icons for playing/paused states with dynamic tinting
        val icon = if (isPlaying) Icons.Default.PlayArrow else Icons.Default.MusicNote
        
        // Build tooltip based on current track
        val tooltip = currentTrack?.let { track ->
            val state = if (isPlaying) "Playing" else "Paused"
            "$state: ${track.title}\nby ${track.artists.joinToString { it.name }}\n\nMetrolist"
        } ?: "Metrolist"
        
        TrayApp(
            icon = icon,
            tooltip = tooltip,
            windowsTitle = "Metrolist",
            menu = {
                // Current track info (if playing)
                currentTrack?.let { track ->
                    Item(label = track.title, isEnabled = false)
                    Item(label = "by ${track.artists.joinToString { it.name }}", isEnabled = false)
                    Divider()
                }
                
                // Playback controls
                Item(
                    label = if (isPlaying) "Pause" else "Play"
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
                    label = if (isWindowVisible.value) "Hide Window" else "Show Window"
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
                    // This should trigger app cleanup and exit
                    ComposeTrayManager.cleanup()
                    // Note: actual exit should be handled in Main.kt
                }
            }
        ) {
            // Empty content - we're just using the tray icon, not the popup
        }
    }
    
    fun cleanup() {
        windowState = null
    }
}
