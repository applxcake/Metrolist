/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.input

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import com.metrolist.desktop.state.LyricsState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.OsUtil
import java.awt.Dialog
import java.awt.KeyboardFocusManager
import javax.swing.text.JTextComponent
import java.awt.event.KeyEvent as AwtKeyEvent

private fun triggerSearchShortcut() {
    if (Settings.shared.floatingSearch) {
        UiState.showFloatingSearch = !UiState.showFloatingSearch
    } else {
        if (UiState.isInlineSearchAvailable && !PlayerState.isExpanded) {
            UiState.focusInlineSearchTrigger++
        } else {
            UiState.showFloatingSearch = !UiState.showFloatingSearch
        }
    }
}

@Composable
fun DesktopShortcutLayer(
    modifier: Modifier = Modifier,
    onRefresh: () -> Unit = {},
    toggleWindowFullscreen: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    DisposableEffect(onRefresh, toggleWindowFullscreen) {
        val dispatcher = installGlobalShortcutDispatcher(onRefresh, toggleWindowFullscreen)
        onDispose { dispatcher.close() }
    }

    Box(modifier = modifier) {
        content()
    }
}

private fun installGlobalShortcutDispatcher(
    onRefresh: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
): AutoCloseable {
    val keyboardFocusManager = KeyboardFocusManager.getCurrentKeyboardFocusManager()
    val dispatcher =
        java.awt.KeyEventDispatcher { event ->
            handleAwtKeyEvent(event, onRefresh, toggleWindowFullscreen)
        }

    keyboardFocusManager.addKeyEventDispatcher(dispatcher)

    return AutoCloseable {
        keyboardFocusManager.removeKeyEventDispatcher(dispatcher)
    }
}

private fun handleAwtKeyEvent(
    event: AwtKeyEvent,
    onRefresh: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
): Boolean {
    if (event.id != AwtKeyEvent.KEY_PRESSED) return false
    val focusManager = KeyboardFocusManager.getCurrentKeyboardFocusManager()
    val owner = focusManager.focusOwner
    val editableInputActive =
        (owner as? JTextComponent)?.isEditable == true ||
            owner?.inputMethodRequests != null ||
            UiState.isTextInputFocused ||
            UiState.isSearchFocused
    val modalActive = focusManager.activeWindow is Dialog || isComposeModalActive()
    if (event.keyCode == AwtKeyEvent.VK_F5 && modalActive) return false
    return handleShortcut(
        ctrl = event.isControlDown,
        meta = event.isMetaDown,
        shift = event.isShiftDown,
        keyCode = event.keyCode,
        suppressUnmodified = editableInputActive || modalActive,
        onRefresh = onRefresh,
        toggleWindowFullscreen = toggleWindowFullscreen,
    )
}

private fun isPrimaryModifier(
    ctrl: Boolean,
    meta: Boolean,
): Boolean = if (OsUtil.isMac) meta && !ctrl else ctrl || meta

private fun handleShortcut(
    ctrl: Boolean,
    meta: Boolean,
    shift: Boolean,
    keyCode: Any,
    suppressUnmodified: Boolean,
    onRefresh: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
): Boolean {
    val primary = isPrimaryModifier(ctrl, meta)

    if (primary && keyCodeMatches(keyCode, Key.K, AwtKeyEvent.VK_K)) {
        triggerSearchShortcut()
        return true
    }

    if (primary && keyCodeMatches(keyCode, Key.F, AwtKeyEvent.VK_F)) {
        triggerSearchShortcut()
        return true
    }

    if (primary && shift && keyCodeMatches(keyCode, Key.L, AwtKeyEvent.VK_L)) {
        UiState.showLogViewer = true
        return true
    }

    if (primary && keyCodeMatches(keyCode, Key.Comma, AwtKeyEvent.VK_COMMA)) {
        UiState.showSettings = true
        return true
    }

    if (!ctrl && !meta && !shift && keyCodeMatches(keyCode, Key.F5, AwtKeyEvent.VK_F5)) {
        onRefresh()
        return true
    }

    if (suppressUnmodified) return false

    return when {
        keyCodeMatches(keyCode, Key.Slash, AwtKeyEvent.VK_SLASH) -> {
            triggerSearchShortcut()
            true
        }

        keyCodeMatches(keyCode, Key.Spacebar, AwtKeyEvent.VK_SPACE) -> {
            PlayerState.togglePlay()
            true
        }

        keyCodeMatches(keyCode, Key.DirectionRight, AwtKeyEvent.VK_RIGHT) -> {
            if (ctrl || meta) {
                PlayerState.skipNext()
            } else {
                PlayerState.seekRelative(Settings.shared.seekDurationSeconds * 1000L)
            }
            true
        }

        keyCodeMatches(keyCode, Key.DirectionLeft, AwtKeyEvent.VK_LEFT) -> {
            if (ctrl || meta) {
                PlayerState.skipPrevious()
            } else {
                PlayerState.seekRelative(-Settings.shared.seekDurationSeconds * 1000L)
            }
            true
        }

        keyCodeMatches(keyCode, Key.M, AwtKeyEvent.VK_M) -> {
            if (PlayerState.volume > 0f) {
                PlayerState.previousVolume = PlayerState.volume
                PlayerState.setVolumeLevel(0f)
            } else {
                PlayerState.setVolumeLevel(PlayerState.previousVolume)
            }
            true
        }

        keyCodeMatches(keyCode, Key.S, AwtKeyEvent.VK_S) -> {
            PlayerState.toggleShuffle()
            true
        }

        keyCodeMatches(keyCode, Key.R, AwtKeyEvent.VK_R) -> {
            PlayerState.cycleRepeatMode()
            true
        }

        keyCodeMatches(keyCode, Key.F, AwtKeyEvent.VK_F) -> {
            if (UiState.isMaximized || UiState.isPlayerFullscreen || PlayerState.isExpanded) {
                toggleWindowFullscreen()
            } else {
                toggleWindowFullscreen()
            }
            true
        }

        keyCodeMatches(keyCode, Key.L, AwtKeyEvent.VK_L) -> {
            LyricsState.toggleLyricsDrawer()
            true
        }

        keyCodeMatches(keyCode, Key.Q, AwtKeyEvent.VK_Q) -> {
            UiState.showPersistentPlayerDrawer = !UiState.showPersistentPlayerDrawer
            true
        }

        keyCodeMatches(keyCode, Key.Equals, AwtKeyEvent.VK_EQUALS) ||
            keyCodeMatches(keyCode, Key.Plus, AwtKeyEvent.VK_ADD) -> {
            PlayerState.setVolumeLevel((PlayerState.volume + 0.1f).coerceIn(0f, 1f))
            true
        }

        keyCodeMatches(keyCode, Key.Minus, AwtKeyEvent.VK_MINUS) -> {
            PlayerState.setVolumeLevel((PlayerState.volume - 0.1f).coerceIn(0f, 1f))
            true
        }

        keyCodeMatches(keyCode, Key.DirectionUp, AwtKeyEvent.VK_UP) -> {
            PlayerState.setVolumeLevel((PlayerState.volume + 0.1f).coerceIn(0f, 1f))
            true
        }

        keyCodeMatches(keyCode, Key.DirectionDown, AwtKeyEvent.VK_DOWN) -> {
            PlayerState.setVolumeLevel((PlayerState.volume - 0.1f).coerceIn(0f, 1f))
            true
        }

        keyCodeMatches(keyCode, Key.J, AwtKeyEvent.VK_J) -> {
            PlayerState.seekRelative(-10_000)
            true
        }

        keyCodeMatches(keyCode, Key.K, AwtKeyEvent.VK_K) -> {
            PlayerState.seekRelative(10_000)
            true
        }

        keyCodeMatches(keyCode, Key.Zero, AwtKeyEvent.VK_0) -> {
            if (PlayerState.currentTrack != null) {
                PlayerState.seekToPosition(0L)
            }
            true
        }

        keyCodeMatches(keyCode, Key.One, AwtKeyEvent.VK_1) -> {
            PlayerState.seekToPosition(
                PlayerState.player.duration.value
                    .div(10L),
            )
            true
        }

        keyCodeMatches(keyCode, Key.Two, AwtKeyEvent.VK_2) -> {
            if (PlayerState.currentTrack != null) {
                PlayerState.seekToPosition(
                    PlayerState.player.duration.value
                        .div(10L)
                        .times(2),
                )
            }
            true
        }

        keyCodeMatches(keyCode, Key.Three, AwtKeyEvent.VK_3) -> {
            if (PlayerState.currentTrack != null) {
                PlayerState.seekToPosition(
                    PlayerState.player.duration.value
                        .div(10L)
                        .times(3),
                )
            }
            true
        }

        keyCodeMatches(keyCode, Key.Four, AwtKeyEvent.VK_4) -> {
            if (PlayerState.currentTrack != null) {
                PlayerState.seekToPosition(
                    PlayerState.player.duration.value
                        .div(10L)
                        .times(4),
                )
            }
            true
        }

        keyCodeMatches(keyCode, Key.Five, AwtKeyEvent.VK_5) -> {
            if (PlayerState.currentTrack != null) {
                PlayerState.seekToPosition(
                    PlayerState.player.duration.value
                        .div(10L)
                        .times(5),
                )
            }
            true
        }

        keyCodeMatches(keyCode, Key.Six, AwtKeyEvent.VK_6) -> {
            if (PlayerState.currentTrack != null) {
                PlayerState.seekToPosition(
                    PlayerState.player.duration.value
                        .div(10L)
                        .times(6),
                )
            }
            true
        }

        keyCodeMatches(keyCode, Key.Seven, AwtKeyEvent.VK_7) -> {
            if (PlayerState.currentTrack != null) {
                PlayerState.seekToPosition(
                    PlayerState.player.duration.value
                        .div(10L)
                        .times(7),
                )
            }
            true
        }

        keyCodeMatches(keyCode, Key.Eight, AwtKeyEvent.VK_8) -> {
            if (PlayerState.currentTrack != null) {
                PlayerState.seekToPosition(
                    PlayerState.player.duration.value
                        .div(10L)
                        .times(8),
                )
            }
            true
        }

        keyCodeMatches(keyCode, Key.Nine, AwtKeyEvent.VK_9) -> {
            if (PlayerState.currentTrack != null) {
                PlayerState.seekToPosition(
                    PlayerState.player.duration.value
                        .div(10L)
                        .times(9),
                )
            }
            true
        }

        keyCodeMatches(keyCode, Key.NumPad0, AwtKeyEvent.VK_NUMPAD0) -> {
            if (PlayerState.currentTrack != null) {
                PlayerState.seekToPosition(0L)
            }
            true
        }

        keyCodeMatches(keyCode, Key.NumPad1, AwtKeyEvent.VK_NUMPAD1) -> {
            PlayerState.seekToPosition(
                PlayerState.player.duration.value
                    .div(10L),
            )
            true
        }

        keyCodeMatches(keyCode, Key.NumPad2, AwtKeyEvent.VK_NUMPAD2) -> {
            if (PlayerState.currentTrack != null) {
                PlayerState.seekToPosition(
                    PlayerState.player.duration.value
                        .div(10L)
                        .times(2),
                )
            }
            true
        }

        keyCodeMatches(keyCode, Key.NumPad3, AwtKeyEvent.VK_NUMPAD3) -> {
            if (PlayerState.currentTrack != null) {
                PlayerState.seekToPosition(
                    PlayerState.player.duration.value
                        .div(10L)
                        .times(3),
                )
            }
            true
        }

        keyCodeMatches(keyCode, Key.NumPad4, AwtKeyEvent.VK_NUMPAD4) -> {
            if (PlayerState.currentTrack != null) {
                PlayerState.seekToPosition(
                    PlayerState.player.duration.value
                        .div(10L)
                        .times(4),
                )
            }
            true
        }

        keyCodeMatches(keyCode, Key.NumPad5, AwtKeyEvent.VK_NUMPAD5) -> {
            if (PlayerState.currentTrack != null) {
                PlayerState.seekToPosition(
                    PlayerState.player.duration.value
                        .div(10L)
                        .times(5),
                )
            }
            true
        }

        keyCodeMatches(keyCode, Key.NumPad6, AwtKeyEvent.VK_NUMPAD6) -> {
            if (PlayerState.currentTrack != null) {
                PlayerState.seekToPosition(
                    PlayerState.player.duration.value
                        .div(10L)
                        .times(6),
                )
            }
            true
        }

        keyCodeMatches(keyCode, Key.NumPad7, AwtKeyEvent.VK_NUMPAD7) -> {
            if (PlayerState.currentTrack != null) {
                PlayerState.seekToPosition(
                    PlayerState.player.duration.value
                        .div(10L)
                        .times(7),
                )
            }
            true
        }

        keyCodeMatches(keyCode, Key.NumPad8, AwtKeyEvent.VK_NUMPAD8) -> {
            if (PlayerState.currentTrack != null) {
                PlayerState.seekToPosition(
                    PlayerState.player.duration.value
                        .div(10L)
                        .times(8),
                )
            }
            true
        }

        keyCodeMatches(keyCode, Key.NumPad9, AwtKeyEvent.VK_NUMPAD9) -> {
            if (PlayerState.currentTrack != null) {
                PlayerState.seekToPosition(
                    PlayerState.player.duration.value
                        .div(10L)
                        .times(9),
                )
            }
            true
        }

        keyCodeMatches(keyCode, Key.N, AwtKeyEvent.VK_N) -> {
            PlayerState.skipNext()
            true
        }

        keyCodeMatches(keyCode, Key.P, AwtKeyEvent.VK_P) -> {
            PlayerState.skipPrevious()
            true
        }

        else -> {
            false
        }
    }
}

private fun isComposeModalActive(): Boolean =
    UiState.showSettings ||
        UiState.showSignIn ||
        UiState.showSwitchChannel ||
        UiState.showIntegrations ||
        UiState.showLogViewer ||
        UiState.showTokenLogin ||
        UiState.showFloatingSearch ||
        UiState.showAppearanceSettings ||
        UiState.showThemeSettings ||
        UiState.showSliderStyleDialog ||
        UiState.showPlayerBackgroundStyleDialog ||
        UiState.showLayoutDialog ||
        UiState.showPlayerSettings ||
        UiState.showContentSettings ||
        UiState.showLyricsSettings ||
        UiState.showPrivacySettings ||
        PlayerState.showAddToPlaylistSong != null ||
        PlayerState.showPlayerError

private fun keyCodeMatches(
    keyCode: Any,
    composeKey: Key,
    awtKeyCode: Int,
): Boolean =
    when (keyCode) {
        is Key -> keyCode == composeKey
        is Int -> keyCode == awtKeyCode
        else -> false
    }
