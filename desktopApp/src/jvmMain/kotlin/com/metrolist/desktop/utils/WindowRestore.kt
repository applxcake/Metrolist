/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.OsUtil
import java.awt.Component
import java.awt.Point
import java.awt.Window
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.MouseMotionAdapter
import kotlin.math.roundToInt

object WindowRestore {
    @Composable
    fun WindowDragHandle(
        window: Window,
        isMaximized: Boolean,
        onRestoreFromMaximized: () -> Unit,
        content: @Composable () -> Unit,
    ) {
        var titlebarHeight by remember { mutableStateOf(0) }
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
            if (OsUtil.isMac && Settings.shared.enableSystemWindowFrame) {
                return@DisposableEffect onDispose {}
            }

            var isDragging = false
            var isPressing = false
            var dragStartScreen: Point? = null
            var windowOriginOnDrag: Point? = null

            val pressAdapter =
                object : MouseAdapter() {
                    override fun mousePressed(e: MouseEvent) {
                        if (e.button != MouseEvent.BUTTON1) return
                        if (e.y !in 0..<titlebarHeight) return
                        // Leave a generous dead zone for native macOS traffic light buttons.
                        // 120px covers the three buttons + a few px of slop regardless of notch.
                        if (OsUtil.isMac && Settings.shared.enableSystemWindowFrame && e.x <= 120) return

                        if (isWayland) {
                            if (tryStartNativeMove(window)) return
                        }

                        dragStartScreen = Point(e.xOnScreen, e.yOnScreen)
                        windowOriginOnDrag = Point(window.x, window.y)
                        isPressing = true // don't start drag until slop exceeded
                        isDragging = false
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
                        var start = dragStartScreen ?: return

                        if (!isDragging) {
                            if (!isPressing) return
                            // Only commit to dragging once movement exceeds slop threshold.
                            // This prevents microscopic mouse jitter from moving the window
                            // and cancelling AppKit traffic-light click recognition or button presses.
                            val dx = e.xOnScreen - start.x
                            val dy = e.yOnScreen - start.y
                            val slopPx =
                                if (OsUtil.isMac && Settings.shared.enableSystemWindowFrame) {
                                    8
                                } else {
                                    4
                                }
                            if (dx * dx + dy * dy < slopPx * slopPx) return

                            if (isMaximized) {
                                onRestoreFromMaximized()
                                val newStart = Point(e.xOnScreen, e.yOnScreen)
                                dragStartScreen = newStart
                                start = newStart
                                windowOriginOnDrag =
                                    Point(
                                        e.xOnScreen - (window.width * 0.5f).roundToInt(),
                                        e.yOnScreen - 20,
                                    )
                            }
                            isDragging = true
                        }

                        val origin = windowOriginOnDrag ?: return
                        window.setLocation(
                            origin.x + (e.xOnScreen - start.x),
                            origin.y + (e.yOnScreen - start.y),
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
