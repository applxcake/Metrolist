/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import java.io.File
import com.metrolist.desktop.utils.XdgUtils

object WaylandScale {
    private val LOG_FILE = File(XdgUtils.getXdgDataHome(), "metrolist/wayland_scale.log")
    private var applied = false

    fun detectAndApply() {
        if (applied) return
        if (!isWayland()) return

        val scale = detectScale()
        if (scale > 1.0f) {
            applyScale(scale)
            applied = true
        }
    }

    fun isWayland(): Boolean {
        val sessionType = System.getenv("XDG_SESSION_TYPE")
        val waylandDisplay = System.getenv("WAYLAND_DISPLAY")
        return sessionType == "wayland" || waylandDisplay != null
    }

    fun main(args: Array<String>) {
        // Fix for oversized mouse cursors on Linux/Wayland HiDPI environments
        if (System.getProperty("os.name").contains("Linux", ignoreCase = true)) {
            // Force Java's underlying windowing toolkits to evaluate layout scales at 1:1
            System.setProperty("sun.java2d.uiScale", "1")

            // Ensure X11/GDK pointer scaling doesn't multiply the asset cursor size
            if (System.getenv("XCURSOR_SIZE") == null) {
                System.setProperty("GDK_SCALE", "1")
            }
        }
    }
    private fun detectScale(): Float {
        log("Starting scale detection...")
        
        // Try AWT and environment as fallbacks first for more immediate context
        getScaleFromAWT()?.let { 
            log("AWT detected: $it")
            return it 
        }
        getScaleFromEnv()?.let { 
            log("EnvVar detected: $it")
            return it 
        }

        // Try various Wayland compositors
        detectScaleFromKScreen()?.let { 
            log("KScreen detected: $it")
            return it 
        }
        detectScaleFromWlrRandr()?.let { 
            log("WlrRandr detected: $it")
            return it 
        }
        detectScaleFromSway()?.let { 
            log("Sway detected: $it")
            return it 
        }
        detectScaleFromHyprctl()?.let { 
            log("Hyprctl detected: $it")
            return it 
        }
        detectScaleFromGnome()?.let { 
            log("GNOME detected: $it")
            return it 
        }

        // Try X11 methods
        detectScaleFromXrandr()?.let { 
            log("Xrandr detected: $it")
            return it 
        }
        detectScaleFromXdpyinfo()?.let { 
            log("Xdpyinfo detected: $it")
            return it 
        }
        detectScaleFromKdeConfig()?.let { 
            log("KDE Config detected: $it")
            return it 
        }
        detectScaleFromGsettings()?.let { 
            log("GSettings detected: $it")
            return it 
        }

        // Try KDE Plasma config last
        readKWinConfigScale()?.let { 
            log("KWinConfigScale detected: $it")
            return it 
        }

        log("No scale detected, defaulting to 1.0f")
        return 1.0f
    }

    private fun detectScaleFromXrandr(): Float? {
        // Try to get scale from xrandr (common on X11)
        val output = runCommand("xrandr", "--query", "--verbose")
        return output?.let {
            // Look for lines with scale information
            val scaleRegex = Regex("""scale\s+(\d+\.?\d*)x(\d+\.?\d*)""")
            scaleRegex.find(it)?.groupValues?.get(1)?.toFloatOrNull()
        }
    }

    private fun detectScaleFromXdpyinfo(): Float? {
        // Try to get DPI from xdpyinfo and calculate scale
        val output = runCommand("xdpyinfo")
        return output?.let {
             val dpiRegex = Regex("""resolution\s*:\\s*(\d+)x(\d+)""")
             dpiRegex.find(it)?.let { match ->
                 val xDpi = match.groupValues[1].toIntOrNull() ?: 96
                 val yDpi = match.groupValues[2].toIntOrNull() ?: 96
                 // Standard DPI is 96, so scale is DPI/96
                 val scale = ((xDpi.coerceAtLeast(96) / 96.0).coerceAtLeast(1.0))
                 scale.toFloat()
             }
        }
    }

    private fun detectScaleFromKdeConfig(): Float? {
        // Check KDE scale via kdeglobals or kwinrc
        val kdeConfig = File(System.getProperty("user.home"), ".config/kdeglobals")
        return if (kdeConfig.exists()) {
            try {
                val content = kdeConfig.readText()
                val scaleRegex = Regex("""ScaleFactor\\s*=\\s*(\d+\.?\d*)""")
                scaleRegex.find(content)?.groupValues?.get(1)?.toFloatOrNull()
            } catch (e: Exception) {
                null
            }
        } else null
    }

    private fun detectScaleFromGsettings(): Float? {
        // Try GNOME scale via gsettings
        val output = runCommand("gsettings", "get", "org.gnome.desktop.interface", "text-scaling-factor")
        return output?.let { it.trim() }
                ?.removePrefix("'")
                ?.removeSuffix("'")
                ?.toFloatOrNull()
    }

    private fun readKWinConfigScale(): Float? =
        try {
            val kwinrc = File(System.getProperty("user.home"), ".config/kwinrc")
            if (kwinrc.exists()) {
                val content = kwinrc.readText()
                val scaleRegex = """^\s*Scale\s*=\s*(\d+)""".toRegex(RegexOption.MULTILINE)
                scaleRegex
                    .find(content)
                    ?.groupValues
                    ?.get(1)
                    ?.toFloatOrNull()
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }

    private fun runCommand(vararg cmd: String): String? =
        try {
            val process =
                ProcessBuilder(*cmd)
                    .redirectErrorStream(true)
                    .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            process.waitFor()
            output
        } catch (_: Exception) {
            null
        }

    private fun detectScaleFromKScreen(): Float? {
        val output =
            runCommand("/usr/bin/kscreen-doctor")
                ?: runCommand("kscreen-doctor")
        return output?.let {
            val scaleRegex = """Scale:\s*(\d+)""".toRegex()
            scaleRegex
                .findAll(it)
                .map { match -> match.groupValues[1].toFloatOrNull() }
                .filterNotNull()
                .maxOrNull()
        }
    }

    private fun detectScaleFromWlrRandr(): Float? {
        val output =
            runCommand("/usr/bin/wlr-randr")
                ?: runCommand("wlr-randr")
        return output?.let {
            val scaleRegex = """scale:\s*(\d+\.?\d*)""".toRegex()
            scaleRegex
                .findAll(it)
                .map { match -> match.groupValues[1].toFloatOrNull() }
                .filterNotNull()
                .maxOrNull()
        }
    }

    private fun detectScaleFromSway(): Float? {
        val output =
            runCommand("/usr/bin/swaymsg", "-t", "get_outputs")
                ?: runCommand("swaymsg", "-t", "get_outputs")
        return output?.let {
            val scaleRegex = """"scale"\s*:\s*(\d+\.?\d*)""".toRegex()
            scaleRegex
                .findAll(it)
                .map { match -> match.groupValues[1].toFloatOrNull() }
                .filterNotNull()
                .maxOrNull()
        }
    }

    private fun detectScaleFromHyprctl(): Float? {
        val output =
            runCommand("/usr/bin/hyprctl", "monitors")
                ?: runCommand("hyprctl", "monitors")
        return output?.let {
            val scaleRegex = """scale:\s*(\d+\.?\d*)""".toRegex()
            scaleRegex
                .findAll(it)
                .map { match -> match.groupValues[1].toFloatOrNull() }
                .filterNotNull()
                .maxOrNull()
        }
    }

    private fun detectScaleFromGnome(): Float? {
        val output =
            runCommand(
                "/usr/bin/gdbus",
                "call",
                "--session",
                "--dest",
                "org.gnome.Mutter.DisplayConfig",
                "--object-path",
                "/org/gnome/Mutter/DisplayConfig",
                "--method",
                "org.gnome.Mutter.DisplayConfig.GetCurrentState",
            )
        return output?.let {
            val scaleRegex = """'scale',\s*<(\d+)>""".toRegex()
            scaleRegex
                .findAll(it)
                .map { match -> match.groupValues[1].toFloatOrNull() }
                .filterNotNull()
                .maxOrNull()
        }
    }

    private fun getScaleFromAWT(): Float? =
        try {
            val toolkit = java.awt.Toolkit.getDefaultToolkit()
            val ge = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
            val gd = ge.defaultScreenDevice
            val transform = gd.defaultConfiguration.defaultTransform
            val scaleX = transform.scaleX.toFloat()
            if (scaleX > 0) scaleX else null
        } catch (_: Exception) {
            null
        }

    private fun getScaleFromEnv(): Float? {
        val envVars = listOf("GDK_SCALE", "XDG_SCALE", "QT_SCALE_FACTOR")
        for (env in envVars) {
            System.getenv(env)?.toFloatOrNull()?.let {
                if (it > 0) return it
            }
        }
        return null
    }

    private fun applyScale(scale: Float) {
        val scaleStr = scale.toString()
        System.setProperty("skiko.uiScale", scaleStr)
        System.setProperty("sun.java2d.uiScale", scaleStr)
        log("Applied Wayland scale: $scale")
    }

    private fun log(message: String) {
        try {
            LOG_FILE.parentFile?.mkdirs()
            LOG_FILE.appendText("[${System.currentTimeMillis()}] $message\n")
        } catch (_: Exception) {
        }
    }
}
