/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.input

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import java.awt.KeyboardFocusManager
import java.awt.KeyEventDispatcher
import java.awt.event.KeyEvent as AwtKeyEvent

@Composable
fun DesktopShortcutLayer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    DisposableEffect(Unit) {
        val dispatcher = installGlobalShortcutDispatcher()
        onDispose { dispatcher.close() }
    }

    Box(
        modifier = modifier.onPreviewKeyEvent(::handleComposeKeyEvent),
    ) {
        content()
    }
}

private fun installGlobalShortcutDispatcher(): AutoCloseable {
    val keyboardFocusManager = KeyboardFocusManager.getCurrentKeyboardFocusManager()
    val dispatcher = KeyEventDispatcher { event ->
        handleAwtKeyEvent(event)
    }

    keyboardFocusManager.addKeyEventDispatcher(dispatcher)

    return AutoCloseable {
        keyboardFocusManager.removeKeyEventDispatcher(dispatcher)
    }
}

private fun handleComposeKeyEvent(event: KeyEvent): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    return handleShortcut(
        ctrl = event.isCtrlPressed,
        meta = event.isMetaPressed,
        shift = event.isShiftPressed,
        keyCode = event.key,
        isSearchFocused = UiState.isSearchFocused,
    )
}

private fun handleAwtKeyEvent(event: AwtKeyEvent): Boolean {
    if (event.id != AwtKeyEvent.KEY_PRESSED) return false
    return handleShortcut(
        ctrl = event.isControlDown,
        meta = event.isMetaDown,
        shift = event.isShiftDown,
        keyCode = event.keyCode,
        isSearchFocused = UiState.isSearchFocused,
    )
}

private fun handleShortcut(
    ctrl: Boolean,
    meta: Boolean,
    shift: Boolean,
    keyCode: Any,
    isSearchFocused: Boolean,
): Boolean {
    if ((ctrl || meta) && shift && keyCodeMatches(keyCode, Key.L, AwtKeyEvent.VK_L)) {
        UiState.showLogViewer = true
        return true
    }

    if ((ctrl || meta) && keyCodeMatches(keyCode, Key.K, AwtKeyEvent.VK_K)) {
        UiState.showFloatingSearch = !UiState.showFloatingSearch
        return true
    }

    if ((ctrl || meta) && keyCodeMatches(keyCode, Key.Comma, AwtKeyEvent.VK_COMMA)) {
        UiState.showSettings = true
        return true
    }

    if (isSearchFocused) return false

    return when {
        keyCodeMatches(keyCode, Key.Spacebar, AwtKeyEvent.VK_SPACE) -> {
            PlayerState.togglePlay()
            true
        }

        keyCodeMatches(keyCode, Key.DirectionRight, AwtKeyEvent.VK_RIGHT) -> {
            PlayerState.skipNext()
            true
        }

        keyCodeMatches(keyCode, Key.DirectionLeft, AwtKeyEvent.VK_LEFT) -> {
            PlayerState.skipPrevious()
            true
        }

        keyCodeMatches(keyCode, Key.M, AwtKeyEvent.VK_M) -> {
            if (PlayerState.volume > 0f) {
                PlayerState.player.setVolume(0)
            } else {
                PlayerState.player.setVolume(50)
            }
            true
        }

        keyCodeMatches(keyCode, Key.S, AwtKeyEvent.VK_S) -> {
            PlayerState.shuffleEnabled = !PlayerState.shuffleEnabled
            true
        }

        keyCodeMatches(keyCode, Key.R, AwtKeyEvent.VK_R) -> {
            PlayerState.cycleRepeatMode()
            true
        }

        keyCodeMatches(keyCode, Key.F, AwtKeyEvent.VK_F) -> {
            PlayerState.isExpanded = !PlayerState.isExpanded
            true
        }

        keyCodeMatches(keyCode, Key.L, AwtKeyEvent.VK_L) -> {
            UiState.showLyricsDrawer = !UiState.showLyricsDrawer
            true
        }

        keyCodeMatches(keyCode, Key.Q, AwtKeyEvent.VK_Q) -> {
            UiState.showPersistentPlayerDrawer = !UiState.showPersistentPlayerDrawer
            true
        }

        keyCodeMatches(keyCode, Key.Equals, AwtKeyEvent.VK_EQUALS) ||
            keyCodeMatches(keyCode, Key.Plus, AwtKeyEvent.VK_ADD) -> {
            PlayerState.volume = (PlayerState.volume + 0.1f).coerceIn(0f, 1f)
            PlayerState.player.setVolume((PlayerState.volume * 100).toInt())
            true
        }

        keyCodeMatches(keyCode, Key.Minus, AwtKeyEvent.VK_MINUS) -> {
            PlayerState.volume = (PlayerState.volume - 0.1f).coerceIn(0f, 1f)
            PlayerState.player.setVolume((PlayerState.volume * 100).toInt())
            true
        }

        else -> false
    }
}

private fun keyCodeMatches(keyCode: Any, composeKey: Key, awtKeyCode: Int): Boolean =
    when (keyCode) {
        is Key -> keyCode == composeKey
        is Int -> keyCode == awtKeyCode
        else -> false
    }
