package com.metrolist.desktop.window

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.desktop.window.jna.structure.isWindows10OrLater
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.OsUtil

@Composable
fun FrameWindowScope.WindowFrame(
    onCloseRequest: () -> Unit,
    darkTheme: Boolean,
    state: WindowState,
    captionBarHeight: Dp = 32.dp,
    lastNormalPlacement: WindowPlacement,
    content: @Composable (
        windowInset: WindowInsets,
        captionBarInset: WindowInsets,
        onMaximized: () -> Unit,
        toggleFullscreen: () -> Unit,
    ) -> Unit,
) {
    val playerFullscreenPlacement = remember { PlayerFullscreenPlacement() }

    if (!OsUtil.isWindows || !isWindows10OrLater()) {
        LaunchedEffect(state.placement) {
            if (PlayerState.isFullscreen && state.placement != WindowPlacement.Fullscreen) {
                PlayerState.isFullscreen = false
                playerFullscreenPlacement.cancel()
            }
        }
    }

    fun toggleFullscreen() {
        if (PlayerState.isFullscreen) {
            PlayerState.isFullscreen = false
            if (state.placement == WindowPlacement.Fullscreen) {
                val restorePlacement = playerFullscreenPlacement.exit(lastNormalPlacement)
                if (restorePlacement == WindowPlacement.Maximized) {
                    // Compose's Maximized setter does not clear native fullscreen first.
                    window.placement = WindowPlacement.Floating
                }
                state.placement = restorePlacement
            } else {
                playerFullscreenPlacement.cancel()
            }
            return
        }
        if (PlayerState.currentTrack == null) {
            if (state.placement == WindowPlacement.Fullscreen) state.placement = lastNormalPlacement
            return
        }
        playerFullscreenPlacement.enter(state.placement)
        PlayerState.isFullscreen = true
        PlayerState.enterExpanded()
        state.placement = WindowPlacement.Fullscreen
    }

    when {
        OsUtil.isWindows && isWindows10OrLater() -> {
            WindowsWindowFrame(
                onCloseRequest = onCloseRequest,
                content = content,
                state = state,
                captionBarHeight = captionBarHeight,
                darkTheme = darkTheme,
            )
        }

        OsUtil.isMac -> {
            // Mac goes here.
            content(WindowInsets(0), WindowInsets(0), { }, { toggleFullscreen() })
        }

        // Linux
        else -> {
            Box {
                fun onMaximized() {
                    state.placement =
                        if (state.placement == WindowPlacement.Maximized || state.placement == WindowPlacement.Fullscreen) {
                            WindowPlacement.Floating
                        } else {
                            WindowPlacement.Maximized
                        }
                    UiState.isMaximized =
                        state.placement == WindowPlacement.Maximized || state.placement == WindowPlacement.Fullscreen
                }
                content(WindowInsets(0), WindowInsets(0), { onMaximized() }, { toggleFullscreen() })
                if (state.placement != WindowPlacement.Fullscreen && !Settings.shared.enableSystemWindowFrame) {
                    Row(modifier = Modifier.fillMaxWidth().height(32.dp)) {
                        Box(Modifier.weight(1f))
                        CaptionButton(
                            onClick = {
                                state.isMinimized = true
                            },
                            icon = CaptionButtonIcon.Minimize,
                            isActive = true,
                            isCloseButton = false,
                            darkTheme = darkTheme,
                        )
                        CaptionButton(
                            onClick = { onMaximized() },
                            icon =
                                if (state.placement == WindowPlacement.Maximized || state.placement == WindowPlacement.Fullscreen) {
                                    CaptionButtonIcon.Restore
                                } else {
                                    CaptionButtonIcon.Maximize
                                },
                            isActive = true,
                            isCloseButton = false,
                            darkTheme = darkTheme,
                        )
                        CaptionButton(
                            icon = CaptionButtonIcon.Close,
                            onClick = onCloseRequest,
                            isActive = true,
                            isCloseButton = true,
                            darkTheme = darkTheme,
                        )
                    }
                }
            }
        }
    }
}
