/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class,
    ExperimentalFoundationApi::class
)

package com.metrolist.desktop

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowScope
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.metrolist.desktop.state.AppLayout
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.NavItem
import com.metrolist.desktop.ui.components.AsyncImage
import com.metrolist.desktop.ui.components.ExpandedPlayerView
import com.metrolist.desktop.ui.components.MiniplayerWindow
import com.metrolist.desktop.ui.layouts.ComfortableLayout
import com.metrolist.desktop.ui.layouts.DynamicLayout
import com.metrolist.desktop.ui.layouts.ExpressLayout
import com.metrolist.desktop.ui.layouts.FocusedLayout
import com.metrolist.desktop.ui.screens.AlbumScreen
import com.metrolist.desktop.ui.screens.ArtistScreen
import com.metrolist.desktop.ui.screens.HistoryScreen
import com.metrolist.desktop.ui.screens.HomeScreen
import com.metrolist.desktop.ui.screens.LibraryScreen
import com.metrolist.desktop.ui.screens.ListenTogetherScreen
import com.metrolist.desktop.ui.screens.LocalPlaylistScreen
import com.metrolist.desktop.ui.screens.LoginScreen
import com.metrolist.desktop.ui.screens.PlaylistScreen
import com.metrolist.desktop.ui.screens.SearchResultsList
import com.metrolist.desktop.ui.screens.StatsScreen
import com.metrolist.desktop.ui.screens.settings.AboutScreen
import com.metrolist.desktop.ui.screens.settings.AiSettingsScreen
import com.metrolist.desktop.ui.screens.settings.AppearanceSettingsScreen
import com.metrolist.desktop.ui.screens.settings.ContentSettingsScreen
import com.metrolist.desktop.ui.screens.settings.IntegrationsOverlay
import com.metrolist.desktop.ui.screens.settings.LocalSettingsSearchQuery
import com.metrolist.desktop.ui.screens.settings.PlayerSettingsScreen
import com.metrolist.desktop.ui.screens.settings.PrivacySettingsScreen
import com.metrolist.desktop.ui.screens.settings.SettingsGroup
import com.metrolist.desktop.ui.screens.settings.SettingsNavigationWithIcon
import com.metrolist.desktop.ui.screens.settings.StorageSettingsScreen
import com.metrolist.desktop.ui.screens.settings.ThemeSettingsScreen
import com.metrolist.desktop.ui.theme.MetrolistTheme
import com.metrolist.desktop.utils.TrayManager
import com.metrolist.desktop.utils.WaylandScale
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.model.PlaylistItem
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent

@Composable
fun WindowScope.App(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    isLinux: Boolean = false,
) {
    val animatedPrimary by animateColorAsState(targetValue = AppState.seedColor, animationSpec = tween(1000))

    MetrolistTheme(seedColor = animatedPrimary) {
        val colorScheme = MaterialTheme.colorScheme
        LaunchedEffect(colorScheme) {
            try {
                val bg = colorScheme.background.toArgb()
                val fg = colorScheme.onSurface.toArgb()
                val border = colorScheme.outline.toArgb()
                val dark = colorScheme.background.luminance() < 0.5f
                TrayManager.setThemeColors(bg, fg, border, dark)
            } catch (_: Exception) {
            }
        }
        val windowCornerRadius = if (AppState.isMaximized) 0.dp else 12.dp
        val outlineColor =
            if (!AppState.isMaximized) {
                if (isLinux) {
                    if (AppState.isWindowFocused) colorScheme.outlineVariant else colorScheme.outlineVariant.copy(alpha = 0.5f)
                } else {
                    if (AppState.isWindowFocused) colorScheme.primary.copy(alpha = 0.15f) else Color.Transparent
                }
            } else {
                Color.Transparent
            }
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(if (AppState.isMaximized || isLinux) 0.dp else 1.dp)
                    .clip(RoundedCornerShape(windowCornerRadius)),
        ) {
            if (AppState.showIntegrationsSettings) {
                IntegrationsOverlay(colorScheme)
            }
            Surface(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .onKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown) {
                                if (AppState.isSearchFocused) {
                                    false
                                } else when (event.key) {
                                    Key.Spacebar -> {
                                        AppState.togglePlay()
                                        true
                                    }

                                    Key.DirectionRight, Key.MediaNext -> {
                                        AppState.skipNext()
                                        true
                                    }

                                    Key.DirectionLeft, Key.MediaPrevious -> {
                                        AppState.skipPrevious()
                                        true
                                    }

                                    Key.M -> {
                                        if (AppState.volume > 0) {
                                            AppState.player.setVolume(0)
                                        } else {
                                            AppState.player.setVolume(50)
                                        }
                                        true
                                    }

                                    Key.S -> {
                                        AppState.shuffleEnabled = !AppState.shuffleEnabled
                                        true
                                    }

                                    Key.R -> {
                                        AppState.cycleRepeatMode()
                                        true
                                    }

                                    Key.F -> {
                                        AppState.isExpanded = !AppState.isExpanded
                                        true
                                    }

                                    Key.L -> {
                                        AppState.showLyricsDrawer = !AppState.showLyricsDrawer
                                        true
                                    }

                                    Key.Q -> {
                                        AppState.showPersistentPlayerDrawer = !AppState.showPersistentPlayerDrawer
                                        true
                                    }

                                    Key.Equals, Key.Plus -> {
                                        AppState.volume = (AppState.volume + 0.1f).coerceIn(0f, 1f)
                                        AppState.player.setVolume((AppState.volume * 100).toInt())
                                        true
                                    }

                                    Key.Minus -> {
                                        AppState.volume = (AppState.volume - 0.1f).coerceIn(0f, 1f)
                                        AppState.player.setVolume((AppState.volume * 100).toInt())
                                        true
                                    }

                                    else -> {
                                        false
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
                                    if (AppState.isMaximized) 0.dp else 1.dp,
                                    outlineColor,
                                    RoundedCornerShape(windowCornerRadius),
                                ),
                    ) {
                        when (AppState.appLayout) {
                            AppLayout.COMFORTABLE -> ComfortableLayout(onClose, onMinimize, onMaximize)
                            AppLayout.FOCUSED -> FocusedLayout(onClose, onMinimize, onMaximize)
                            AppLayout.DYNAMIC -> DynamicLayout(onClose, onMinimize, onMaximize)
                            else -> ExpressLayout(onClose, onMinimize, onMaximize)
                        }
                    }

                    if (AppState.currentTrack != null && AppState.isExpanded) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            ExpandedPlayerView(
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
            }
        }
    }
}

private fun saveWindowState(state: WindowState) {
    AppState.prefs.put("WINDOW_PLACEMENT", state.placement.name)
    val position = state.position
    if (position is WindowPosition.Absolute) {
        AppState.prefs.putInt("WINDOW_X", position.x.value.toInt())
        AppState.prefs.putInt("WINDOW_Y", position.y.value.toInt())
    }
    AppState.prefs.putInt(
        "WINDOW_WIDTH",
        state.size.width.value
            .toInt(),
    )
    AppState.prefs.putInt(
        "WINDOW_HEIGHT",
        state.size.height.value
            .toInt(),
    )
    AppState.prefs.flush()
}

fun main() {
    val isLinux = System.getProperty("os.name").contains("Linux", ignoreCase = true)

    // Apply Wayland scale detection for Linux
    if (isLinux) {
        WaylandScale.detectAndApply()
    }

    val logDir = java.io.File(System.getProperty("user.home"), ".metrolist")
    logDir.mkdirs()
    val logFile = java.io.File(logDir, "crash.log")
    Thread.setDefaultUncaughtExceptionHandler { t, e ->
        logFile.appendText("[${java.time.Instant.now()}] Thread '${t.name}':\n${e.stackTraceToString()}\n\n")
    }

    org.koin.core.context.startKoin {
        modules(
            com.metrolist.shared.state.coreModule,
            com.metrolist.shared.youtube.di.sharedModule,
        )
    }

    LastFM.initialize(
        apiKey = BuildConfig.LASTFM_API_KEY,
        secret = BuildConfig.LASTFM_SECRET,
    )

    LastFM.sessionKey = AppState.prefs.get("LASTFM_SESSION", null)
    AppState.loadSession()

    application {
        val ge = GraphicsEnvironment.getLocalGraphicsEnvironment()
        val screens = ge.screenDevices

        val savedX = AppState.prefs.getInt("WINDOW_X", 100)
        val savedY = AppState.prefs.getInt("WINDOW_Y", 100)
        val savedWidth = AppState.prefs.getInt("WINDOW_WIDTH", 1280)
        val savedHeight = AppState.prefs.getInt("WINDOW_HEIGHT", 800)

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

        val windowPlacement =
            try {
                WindowPlacement.valueOf(AppState.prefs.get("WINDOW_PLACEMENT", WindowPlacement.Maximized.name))
            } catch (_: Exception) {
                WindowPlacement.Maximized
            }

        val windowState =
            rememberWindowState(
                placement = windowPlacement,
                position = WindowPosition(finalX.dp, finalY.dp),
                size = DpSize(savedWidth.dp, savedHeight.dp),
            )

        val logoPainter = painterResource("logo.svg")
        val animatedPrimary by animateColorAsState(targetValue = AppState.seedColor, animationSpec = tween(1000))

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
                AppState.player.release()
                exitApplication()
            },
            title = "Metrolist",
            state = windowState,
            undecorated = true,
            transparent = !isLinux,
            icon = dynamicIcon,
        ) {
            LaunchedEffect(Unit) {
                try {
                    val geLocal = GraphicsEnvironment.getLocalGraphicsEnvironment()
                    val gd = geLocal.defaultScreenDevice
                    val gc = gd.defaultConfiguration
                    val insets =
                        java.awt.Toolkit
                            .getDefaultToolkit()
                            .getScreenInsets(gc)
                    val bounds = gc.bounds
                    val maxBounds =
                        Rectangle(
                            bounds.x + insets.left,
                            bounds.y + insets.top,
                            bounds.width - (insets.left + insets.right),
                            bounds.height - (insets.top + insets.bottom),
                        )
                    window.maximizedBounds = maxBounds
                } catch (_: Exception) {
                }
            }

            DisposableEffect(window) {
                val listener =
                    object : WindowAdapter() {
                        override fun windowActivated(e: WindowEvent?) {
                            AppState.isWindowFocused = true
                        }

                        override fun windowDeactivated(e: WindowEvent?) {
                            AppState.isWindowFocused = false
                        }
                    }
                window.addWindowListener(listener)
                onDispose { window.removeWindowListener(listener) }
            }

            LaunchedEffect(window) {
                TrayManager.initialize(window)
                // Removed SMTC integration
            }

            LaunchedEffect(AppState.isPlaying, AppState.currentTrack) {
                TrayManager.updateTrayIcon()
                // Removed SMTC integration
            }

            DisposableEffect(Unit) {
                onDispose {
                    // Removed SMTC integration
                }
            }

            // On Linux: use window.shape to clip rounded corners instead of transparency.
            // This lets tiling WMs (i3, sway, Hyprland, etc.) treat the window as a normal
            // tileable window rather than force-floating it.
            if (isLinux) {
                DisposableEffect(window) {
                    fun applyShape() {
                        window.shape =
                            if (AppState.isMaximized) {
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
                    }

                    val resizeListener =
                        object : java.awt.event.ComponentAdapter() {
                            override fun componentResized(e: java.awt.event.ComponentEvent?) = applyShape()
                        }
                    window.addComponentListener(resizeListener)
                    applyShape()
                    onDispose { window.removeComponentListener(resizeListener) }
                }
                LaunchedEffect(AppState.isMaximized) {
                    window.shape =
                        if (AppState.isMaximized) {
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
                }
            }
            LaunchedEffect(windowState.placement) {
                AppState.isMaximized = windowState.placement == WindowPlacement.Maximized
            }
            App(
                onClose = {
                    saveWindowState(windowState)
                    AppState.player.release()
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
                    AppState.isMaximized = windowState.placement == WindowPlacement.Maximized
                },
                isLinux = isLinux,
            )

            MiniplayerWindow()
        }
    }
}
