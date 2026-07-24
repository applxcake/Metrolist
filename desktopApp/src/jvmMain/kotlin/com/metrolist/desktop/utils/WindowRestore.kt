/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import java.awt.Component
import java.awt.MouseInfo
import java.awt.Point
import java.awt.Window
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.MouseMotionAdapter
import com.metrolist.shared.utils.OsUtil
import kotlin.math.roundToInt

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
            var restored = false

            detectDragGestures(
                onDragStart = {
                    restored = false
                    val mouseLocation = MouseInfo.getPointerInfo().location
                    dragStartX = mouseLocation.x - window.x
                    dragStartY = mouseLocation.y - window.y
                },
                onDrag = { change, _ ->
                    change.consume()
                    val mouseLocation = MouseInfo.getPointerInfo().location

                    if (isMaximized && !restored) {
                        restored = true
                        onRestoreFromMaximized()
                        dragStartX = window.width / 2
                        dragStartY = 20
                    }

                    window.setLocation(mouseLocation.x - dragStartX, mouseLocation.y - dragStartY)
                },
            )
        }
    }

    fun doubleClickModifier(onMaximize: () -> Unit): Modifier =
        Modifier.pointerInput(Unit) {
            detectTapGestures(
                onDoubleTap = {
                    onMaximize()
                },
                onPress = {
                    // Pass through pointer press events to underlying WindowDraggableArea
                    awaitRelease()
                },
            )
        }

    @Composable
    fun WindowDragHandle(
        window: Window,
        isMaximized: Boolean,
        onRestoreFromMaximized: () -> Unit,
        content: @Composable () -> Unit,
    ) {
        var titlebarHeight by remember { mutableStateOf(0) }
        // isDragging means the slop threshold has been exceeded and we are actively moving the window
        var isDragging by remember { mutableStateOf(false) }
        // isPressing means the button is held down but we haven't confirmed a drag yet
        var isPressing by remember { mutableStateOf(false) }
        var dragStartScreen by remember { mutableStateOf<Point?>(null) }
        var windowOriginOnDrag by remember { mutableStateOf<Point?>(null) }
        val isWayland = remember { WaylandScale.isWayland() }

        Box(
            modifier =
                Modifier.onGloballyPositioned { coordinates ->
                    titlebarHeight = coordinates.size.height
                },
        ) {
            content()
        }

        DisposableEffect(window) {
            val pressAdapter =
                object : MouseAdapter() {
                    override fun mousePressed(e: MouseEvent) {
                        if (e.button != MouseEvent.BUTTON1) return
                        if (e.y !in 0..<titlebarHeight) return
                        // Leave a generous dead zone for native macOS traffic light buttons.
                        // 120px covers the three buttons + a few px of slop regardless of notch.
                        if (OsUtil.isMac && com.metrolist.shared.settings.Settings.shared.enableSystemWindowFrame && e.x <= 120) return

                        if (isWayland) {
                            if (tryStartNativeMove(window)) return
                        }

                        if (isMaximized) {
                            onRestoreFromMaximized()
                            val pointer = MouseInfo.getPointerInfo()?.location ?: return
                            dragStartScreen = pointer
                            windowOriginOnDrag =
                                Point(
                                    pointer.x - (window.width * 0.5f).roundToInt(),
                                    pointer.y - 20,
                                )
                            isDragging = true
                        } else {
                            dragStartScreen = Point(e.xOnScreen, e.yOnScreen)
                            windowOriginOnDrag = Point(e.xOnScreen - e.getX(), e.yOnScreen - e.getY())
                            isPressing = true   // don't start drag until slop exceeded
                            isDragging = false
                        }
                    }

                    override fun mouseReleased(e: MouseEvent) {
                        if (e.button != MouseEvent.BUTTON1) return
                        isDragging = false
                        isPressing = false
                        dragStartScreen = null
                        windowOriginOnDrag = null
                    }
                }

            val moveAdapter =
                object : MouseMotionAdapter() {
                    override fun mouseDragged(e: MouseEvent) {
                        val current = MouseInfo.getPointerInfo()?.location ?: return
                        val start = dragStartScreen ?: return
                        val origin = windowOriginOnDrag ?: return

                        if (!isDragging) {
                            if (!isPressing) return
                            // Only commit to dragging once movement exceeds slop threshold.
                            // This prevents microscopic mouse jitter from moving the window
                            // and cancelling AppKit traffic-light click recognition.
                            val dx = current.x - start.x
                            val dy = current.y - start.y
                            val slopPx = if (OsUtil.isMac && com.metrolist.shared.settings.Settings.shared.enableSystemWindowFrame) 8 else 4
                            if (dx * dx + dy * dy < slopPx * slopPx) return
                            isDragging = true
                        }

                        window.setLocation(
                            origin.x + current.x - start.x,
                            origin.y + current.y - start.y,
                        )
                    }
                }

            window.addMouseListener(pressAdapter)
            window.addMouseMotionListener(moveAdapter)

            onDispose {
                window.removeMouseListener(pressAdapter)
                window.removeMouseMotionListener(moveAdapter)
            }
        }
    }

    private fun tryStartNativeMove(window: Window): Boolean {
        return try {
            val peer = Component::class.java.getMethod("getPeer").invoke(window) ?: return false
            peer::class.java.getMethod("startMove").invoke(peer)
            true
        } catch (_: Exception) {
            false
        }
    }
}
