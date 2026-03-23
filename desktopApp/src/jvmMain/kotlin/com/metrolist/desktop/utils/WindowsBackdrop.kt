package com.metrolist.desktop.utils

import com.metrolist.desktop.state.BackgroundVisualStyle
import com.sun.jna.Memory
import com.sun.jna.NativeLibrary
import com.sun.jna.Native
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinNT.HRESULT
import java.awt.Window

object WindowsBackdrop {
    private interface DwmApiLib : com.sun.jna.Library {
        fun DwmSetWindowAttribute(hwnd: HWND, dwAttribute: Int, pvAttribute: Memory, cbAttribute: Int): HRESULT
    }

    private val dwmApi: DwmApiLib? = runCatching {
        NativeLibrary.getInstance("dwmapi")
        Native.load("dwmapi", DwmApiLib::class.java)
    }.getOrNull()

    private const val DWMWA_USE_IMMERSIVE_DARK_MODE = 20
    private const val DWMWA_SYSTEMBACKDROP_TYPE = 38

    private const val BACKDROP_AUTO = 0
    private const val BACKDROP_NONE = 1
    private const val BACKDROP_MAINWINDOW = 2      // Mica
    private const val BACKDROP_TRANSIENTWINDOW = 3 // Acrylic-like

    fun apply(window: Window, acrylicPreferred: Boolean) {
        if (!isWindows()) return

        runCatching {
            val handle = Native.getComponentPointer(window) ?: return
            val hwnd = HWND(handle)

            // Ensure dark-compatible caption rendering for M3 dark surfaces.
            setIntAttribute(hwnd, DWMWA_USE_IMMERSIVE_DARK_MODE, 1)

            val backdrop = if (acrylicPreferred) {
                BACKDROP_TRANSIENTWINDOW
            } else {
                BACKDROP_MAINWINDOW
            }
            setIntAttribute(hwnd, DWMWA_SYSTEMBACKDROP_TYPE, backdrop)
        }
    }

    fun clear(window: Window) {
        if (!isWindows()) return
        runCatching {
            val handle = Native.getComponentPointer(window) ?: return
            setIntAttribute(HWND(handle), DWMWA_SYSTEMBACKDROP_TYPE, BACKDROP_NONE)
        }
    }

    /** Syncs DWM backdrop with [BackgroundVisualStyle] (Windows only; no-op elsewhere). */
    fun applyForStyle(window: Window, style: BackgroundVisualStyle) {
        when (style) {
            BackgroundVisualStyle.MATERIAL_EXPRESSIVE -> clear(window)
            BackgroundVisualStyle.GRADIENT_ACRYLIC -> apply(window, acrylicPreferred = true)
            BackgroundVisualStyle.NATIVE_MICA -> apply(window, acrylicPreferred = false)
        }
    }

    private fun setIntAttribute(hwnd: HWND, attribute: Int, value: Int) {
        val mem = Memory(4)
        mem.setInt(0, value)
        dwmApi?.DwmSetWindowAttribute(hwnd, attribute, mem, 4)
    }

    private fun isWindows(): Boolean {
        val name = System.getProperty("os.name") ?: return false
        return name.contains("Windows", ignoreCase = true)
    }
}

