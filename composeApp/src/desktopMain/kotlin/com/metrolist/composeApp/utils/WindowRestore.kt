/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.utils

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import java.awt.MouseInfo
import java.awt.Window

object WindowRestore {
    fun dragModifier(
        window: Window,
        isMaximized: Boolean,
        onRestoreFromMaximized: () -> Unit,
    ): Modifier {
        if (!isMaximized) return Modifier

        return Modifier.pointerInput(isMaximized) {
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
                        dragStartX = window.width / 2
                        dragStartY = 20
                    }

                    window.setLocation(mouseLocation.x - dragStartX, mouseLocation.y - dragStartY)
                },
            )
        }
    }
}