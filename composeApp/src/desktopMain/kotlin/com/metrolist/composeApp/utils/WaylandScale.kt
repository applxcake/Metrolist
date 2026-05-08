/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.utils

import java.io.File

object WaylandScale {
    private val LOG_FILE = File(System.getProperty("user.home"), ".metrolist/wayland_scale.log")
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

    private fun isWayland(): Boolean {
        val sessionType = System.getenv("XDG_SESSION_TYPE")
        val waylandDisplay = System.getenv("WAYLAND_DISPLAY")
        return sessionType == "wayland" || waylandDisplay != null
    }

    private fun detectScale(): Float {
        readKWinConfigScale()?.let { return it }

        detectScaleFromKScreen()?.let { return it }

        detectScaleFromWlrRandr()?.let { return it }

        detectScaleFromSway()?.let { return it }

        detectScaleFromHyprctl()?.let { return it }

        detectScaleFromGnome()?.let { return it }

        getScaleFromAWT()?.let { return it }

        getScaleFromEnv()?.let { return it }

        return 1.0f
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
