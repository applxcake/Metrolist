package com.metrolist.desktop.window

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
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
    if (!OsUtil.isWindows || !isWindows10OrLater()) {
        LaunchedEffect(PlayerState.isExpanded, lastNormalPlacement) {
            if (PlayerState.isExpanded && PlayerState.currentTrack != null) {
                state.placement = WindowPlacement.Fullscreen
            } else if (state.placement == WindowPlacement.Fullscreen) {
                state.placement = lastNormalPlacement
            }
        }
    }

    fun toggleFullscreen() {
        if (!PlayerState.isExpanded) {
            if (PlayerState.currentTrack == null) return
            PlayerState.enterFullscreen()
            state.placement = WindowPlacement.Fullscreen
        } else {
            PlayerState.exitFullscreen()
            if (state.placement == WindowPlacement.Fullscreen) {
                state.placement = lastNormalPlacement
            }
        }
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
