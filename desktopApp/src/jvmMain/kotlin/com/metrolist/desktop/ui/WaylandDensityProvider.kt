/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.window.WindowScope
import com.metrolist.desktop.utils.WaylandScale
import kotlinx.coroutines.delay
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent

@Composable
fun WindowScope.WaylandDensityProvider(
    content: @Composable () -> Unit,
) {
    // Only override density on Wayland. On X11/Windows/macOS the compositor
    // and skiko.uiScale already handle HiDPI; forcing Density(1f) would shrink the UI.
    if (!WaylandScale.isWayland()) {
        content()
        return
    }

    var scale by remember { mutableFloatStateOf(1.0f) }
    val window = window // access the AWT window from WindowScope

    // Cache scale to avoid redundant recompositions
    LaunchedEffect(window) {
        // Initial detection
        scale = WaylandScale.getWindowScale(window.x, window.y)
    }

    DisposableEffect(window) {
        val listener =
            object : ComponentAdapter() {
                override fun componentMoved(e: ComponentEvent) {
                    // Instantly check scale when moved
                    val newScale = WaylandScale.getWindowScale(window.x, window.y)
                    if (newScale != scale) {
                        scale = newScale
                    }
                }

                override fun componentResized(e: ComponentEvent) {
                    val newScale = WaylandScale.getWindowScale(window.x, window.y)
                    if (newScale != scale) {
                        scale = newScale
                    }
                }
            }

        window.addComponentListener(listener)
        onDispose {
            window.removeComponentListener(listener)
        }
    }

    // Faster polling (200ms) for smoother transitions during dragging
    // Compositors sometimes "swallow" move events during active drag
    LaunchedEffect(Unit) {
        while (true) {
            delay(200)
            val newScale = WaylandScale.getWindowScale(window.x, window.y)
            if (newScale != scale) {
                scale = newScale
            }
        }
    }

    val density = Density(density = scale, fontScale = 1.0f)
    CompositionLocalProvider(LocalDensity provides density) {
        content()
    }
}
