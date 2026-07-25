/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import com.metrolist.shared.utils.OsUtil
import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import java.awt.Window
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.SwingUtilities

object MacWindowUtils {
    private const val NS_WINDOW_STYLE_MASK_FULLSCREEN = 1L shl 14

    fun isNativeFullscreen(window: Window): Boolean {
        if (!OsUtil.isMac || !window.isDisplayable) return false
        return runCatching {
            val componentPointer = Native.getComponentPointer(window)
            val objectiveC = NativeLibrary.getInstance("/usr/lib/libobjc.A.dylib")
            val selector = objectiveC.getFunction("sel_registerName")
            val sendMessage = objectiveC.getFunction("objc_msgSend")
            val windowSelector = selector.invokePointer(arrayOf("window"))
            val nativeWindow = sendMessage.invokePointer(arrayOf(componentPointer, windowSelector)) ?: return@runCatching false
            val styleMaskSelector = selector.invokePointer(arrayOf("styleMask"))
            val styleMask = sendMessage.invokeLong(arrayOf(nativeWindow, styleMaskSelector))
            styleMask and NS_WINDOW_STYLE_MASK_FULLSCREEN != 0L
        }.getOrDefault(false)
    }

    /**
     * Intercepts physical hardware clicks (mouse button press / physical trackpad
     * depression) in the native macOS traffic-light zone and calls the appropriate
     * action directly from Java.
     *
     * Works across both non-notch (e.g. M1 Air) and notch MacBooks (MacBook Pro 14"/16", M2/M3 Air).
     */
    fun installTrafficLightFocusFix(
        window: Window,
        onClose: () -> Unit,
        onMinimize: () -> Unit,
        onMaximize: () -> Unit,
    ): () -> Unit {
        if (!OsUtil.isMac) return {}

        var pressX = -1
        var pressY = -1
        var lastActionMs = 0L

        val adapter =
            object : MouseAdapter() {
                override fun mousePressed(e: MouseEvent) {
                    if (e.button != MouseEvent.BUTTON1) return
                    pressX = e.x
                    pressY = e.y
                }

                override fun mouseReleased(e: MouseEvent) {
                    if (e.button != MouseEvent.BUTTON1) return
                    val px = pressX
                    val py = pressY
                    pressX = -1
                    pressY = -1

                    if (px < 0 || py < 0) return

                    // Titlebar height is 48dp. On notch MacBooks, traffic lights and AWT coordinate Y
                    // can land up to ~48px from top.
                    if (py !in 0..48 || e.y !in 0..48) return

                    // Slop guard: allow up to 12 px drag movement for physical clicks (12² = 144)
                    val dx = (e.x - px).toLong()
                    val dy = (e.y - py).toLong()
                    if (dx * dx + dy * dy > 144L) return

                    // Debounce guard
                    val now = System.currentTimeMillis()
                    if (now - lastActionMs < 400L) return

                    // Determine which traffic-light button was hit
                    val midX = (px + e.x) / 2
                    when {
                        midX in 0..28 -> {
                            lastActionMs = now
                            SwingUtilities.invokeLater(onClose)
                        }

                        midX in 29..52 -> {
                            lastActionMs = now
                            SwingUtilities.invokeLater(onMinimize)
                        }

                        midX in 53..90 -> {
                            lastActionMs = now
                            SwingUtilities.invokeLater(onMaximize)
                        }
                    }
                }
            }

        window.addMouseListener(adapter)
        return { window.removeMouseListener(adapter) }
    }
}
