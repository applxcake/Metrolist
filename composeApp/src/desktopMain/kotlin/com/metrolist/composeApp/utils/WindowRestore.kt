/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.utils

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import java.awt.MouseInfo
import java.awt.Window

object WindowRestore {
    @Composable
    fun dragModifier(
        window: Window,
        windowState: WindowState,
        isMaximized: Boolean,
        onRestoreFromMaximized: () -> Unit,
    ): Modifier {
        val density = LocalDensity.current.density
        return Modifier.pointerInput(window, windowState, isMaximized) {
            var dragStartX = 0
            var dragStartY = 0

            detectDragGestures(
                onDragStart = {
                    val mouseLocation = MouseInfo.getPointerInfo().location
                    dragStartX = mouseLocation.x - window.x
                    dragStartY = mouseLocation.y - window.y
                },
                onDrag = { change, _ ->
                    change.consume()
                    val mouseLocation = MouseInfo.getPointerInfo().location

                    if (isMaximized) {
                        onRestoreFromMaximized()
                        // When restoring from maximized, we heuristic the drag start
                        // to avoid jumping to the corner.
                        dragStartX = window.width / 2
                        dragStartY = 24
                    }

                    val newX = mouseLocation.x - dragStartX
                    val newY = mouseLocation.y - dragStartY

                    // Manually set AWT location to bypass Compose's potential clamping
                    window.setLocation(newX, newY)
                    
                    // Sync back to WindowState in Dp so Compose internal state is consistent.
                    // If Compose tries to clamp this, we've already set the AWT location,
                    // but it might snap back on next frame if clamping is enforced.
                    windowState.position = WindowPosition((newX / density).dp, (newY / density).dp)
                },
            )
        }
    }
}
