/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.XdgUtils
import com.sun.jna.Library
import com.sun.jna.Native
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt

object WaylandScale {
    private const val MAX_COMMAND_OUTPUT_CHARS = 64 * 1_024
    private val TRUSTED_EXECUTABLE_DIRECTORIES = listOf("/usr/bin", "/bin", "/usr/local/bin")
    private val LOG_FILE: File = File(XdgUtils.getXdgCacheHome(), "metrolist/wayland_scale.log")
    private var applied = false
    private val probeBudget = ThreadLocal<ProbeBudget>()
    private val monitorCache = AtomicReference<List<Monitor>>(emptyList())
    private val fallbackScale = AtomicReference<Float?>(null)
    private var watcherThread: Thread? = null
    private val refreshRequested = Semaphore(0)
    private val outputPattern = Regex("""Output:.*?(?=Output:|\z)""", RegexOption.DOT_MATCHES_ALL)
    private val geometryPattern = Regex("""Geometry:\s*(-?\d+),(-?\d+)\s+(\d+)x(\d+)""")
    private val scalePattern = Regex("""Scale:\s*([\d.]+)""")

    fun requestMonitorRefresh() {
        if (watcherThread != null && refreshRequested.availablePermits() == 0) refreshRequested.release()
    }

    interface LibC : Library {
        fun setenv(
            name: String,
            value: String,
            overwrite: Int,
        ): Int
    }

    fun detectAndApply() {
        if (applied) return
        if (!isWayland()) return
        if (Settings.shared.disableWaylandScaleFix) {
            log("Wayland scale fix disabled by settings")
            applied = true
            return
        }

        val forceScale =
            System.getProperty("metrolist.forceScale")?.toFloatOrNull()
                ?: System.getenv("METROLIST_FORCE_SCALE")?.toFloatOrNull()

        // Wakefield (Native Wayland) support - Experimental
        val useWakefield =
            System.getProperty("metrolist.useWakefield") == "true" || System.getenv("METROLIST_USE_WAKEFIELD") == "1"
        if (useWakefield) {
            System.setProperty("awt.toolkit.name", "WLToolkit")
            System.setProperty("jdk.gtk.version", "3")
            System.setProperty("sun.java2d.uiScale.enabled", "true")
            if (forceScale != null) System.setProperty("sun.java2d.uiScale", forceScale.toString())
            applied = true
            return
        }

        if (System.getenv("XCURSOR_SIZE") == null) {
            System.setProperty("GDK_SCALE", "1")
        }

        val scale =
            withProbeBudget {
                applyCursorTheme()
                forceScale ?: detectScale()
            }
        if (scale != null && scale in 0.1f..10.0f) {
            System.setProperty("sun.java2d.uiScale", if (forceScale == null) "1" else scale.toString())
            fallbackScale.set(scale)
            System.setProperty("skiko.uiScale", scale.toString())
            applied = true
            log("Applied Wayland scale: $scale")
        } else {
            log("Wayland scale could not be detected")
        }

        // Keep monitor discovery off the AWT event thread.
        startMonitorWatcher()
    }

    fun isWayland(): Boolean {
        val sessionType = System.getenv("XDG_SESSION_TYPE")
        val waylandDisplay = System.getenv("WAYLAND_DISPLAY")
        return sessionType == "wayland" || waylandDisplay != null
    }

    fun ensureDisplay(): Boolean {
        System.setProperty("java.awt.headless", "false")

        val currentDisplay = System.getenv("DISPLAY")
        if (!currentDisplay.isNullOrBlank()) {
            System.setProperty("DISPLAY", currentDisplay)
            return true
        }

        if (System.getProperty("metrolist.useWakefield") == "true" || System.getenv("METROLIST_USE_WAKEFIELD") == "1") return true
        val detectedDisplay =
            resolveSessionDisplay(
                runtimeDirectory = System.getenv("XDG_RUNTIME_DIR")?.takeIf(String::isNotBlank)?.let(::File),
                canConnect = { runCommand("xdpyinfo", "-display", it) != null },
            ) ?: return false
        try {
            val libc = Native.load("c", LibC::class.java) as LibC
            if (libc.setenv("DISPLAY", detectedDisplay, 1) != 0) return false
        } catch (e: Throwable) {
            log("Failed to set native DISPLAY: ${e.message}")
            return false
        }
        System.setProperty("DISPLAY", detectedDisplay)
        updateJavaEnv("DISPLAY", detectedDisplay)
        log("Ensured DISPLAY=$detectedDisplay")
        return true
    }

    internal fun resolveSessionDisplay(
        runtimeDirectory: File?,
        canConnect: (String) -> Boolean,
    ): String? {
        // A session-provided display is authoritative; global X sockets may belong to another login.
        val display =
            runtimeDirectory
                ?.resolve("x11-display")
                ?.takeIf(File::isFile)
                ?.let { runCatching { it.readText().trim() }.getOrNull() } ?: return null
        return display.takeIf { Regex(":\\d+(?:\\.\\d+)?").matches(it) && canConnect(it) }
    }

    internal fun <T> withProbeBudget(
        timeoutMillis: Long = 2_000L,
        block: () -> T,
    ): T {
        probeBudget.set(ProbeBudget(timeoutMillis))
        return try {
            block()
        } finally {
            probeBudget.remove()
        }
    }

    private fun updateJavaEnv(
        name: String,
        value: String,
    ) {
        try {
            val processEnvClass = Class.forName("java.lang.ProcessEnvironment")
            val theEnvironmentField = processEnvClass.getDeclaredField("theEnvironment")
            theEnvironmentField.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            val env = theEnvironmentField.get(null) as MutableMap<String, String>
            env[name] = value

            val theCaseInsensitiveEnvironmentField =
                runCatching { processEnvClass.getDeclaredField("theCaseInsensitiveEnvironment") }.getOrNull()
            if (theCaseInsensitiveEnvironmentField != null) {
                theCaseInsensitiveEnvironmentField.isAccessible = true
                @Suppress("UNCHECKED_CAST")
                val cienv = theCaseInsensitiveEnvironmentField.get(null) as MutableMap<String, String>
                cienv[name] = value
            }
        } catch (_: Throwable) {
        }
    }

    internal data class Monitor(
        val x: Int,
        val y: Int,
        val w: Int,
        val h: Int,
        val scale: Float,
    )

    /**
     * Instantly returns the scale for the given coordinates from the background cache.
     */
    fun getWindowScale(
        windowX: Int,
        windowY: Int,
        windowWidth: Int,
        windowHeight: Int,
    ): Float? {
        if (Settings.shared.disableWaylandScaleFix) return null

        val forceScale =
            System.getProperty("metrolist.forceScale")?.toFloatOrNull()
                ?: System.getenv("METROLIST_FORCE_SCALE")?.toFloatOrNull()
        if (forceScale != null) return forceScale.takeIf { it in 0.1f..10.0f }

        if (!isWayland()) return null

        return monitorForWindow(monitorCache.get(), windowX, windowY, windowWidth, windowHeight)?.scale ?: fallbackScale.get()
    }

    internal fun monitorForWindow(
        monitors: List<Monitor>,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
    ): Monitor? =
        monitors
            .map { monitor ->
                val overlapWidth = (minOf(x.toLong() + width, monitor.x.toLong() + monitor.w) - maxOf(x, monitor.x)).coerceAtLeast(0)
                val overlapHeight = (minOf(y.toLong() + height, monitor.y.toLong() + monitor.h) - maxOf(y, monitor.y)).coerceAtLeast(0)
                monitor to overlapWidth * overlapHeight
            }.filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?.first

    private fun startMonitorWatcher() {
        if (watcherThread != null) return

        watcherThread =
            Thread({
                while (!Thread.interrupted()) {
                    try {
                        refreshMonitorCache()
                        if (refreshRequested.tryAcquire(30, TimeUnit.SECONDS)) {
                            // Coalesce drag/focus events without forking a process for every event.
                            Thread.sleep(2000)
                            refreshRequested.drainPermits()
                        }
                    } catch (e: InterruptedException) {
                        break
                    } catch (_: Exception) {
                    }
                }
            }, "WaylandMonitorWatcher").apply {
                isDaemon = true
                start()
            }
    }

    fun refreshMonitorCache() {
        val desktop = System.getenv("XDG_CURRENT_DESKTOP")?.lowercase() ?: ""
        if (desktop.contains("gnome")) {
            queryGnomeState()?.let { updateMonitorCache(parseGnomeMonitors(it)) }
            return
        }
        if (desktop.contains("kde") || desktop.contains("plasma")) {
            updateMonitorCache(parseKScreenMonitors(runCommand("kscreen-doctor", "-o").orEmpty()))
            return
        }
        val json =
            if (desktop.contains("hyprland")) {
                runCommand("hyprctl", "monitors", "-j")
            } else if (desktop.contains("sway")) {
                runCommand("swaymsg", "-t", "get_outputs")
            } else {
                null
            }

        if (json != null) {
            runCatching { parseJsonMonitors(json, desktop.contains("sway")) }.getOrNull()?.let(::updateMonitorCache)
        }
    }

    internal fun parseJsonMonitors(
        output: String,
        sway: Boolean,
    ): List<Monitor> =
        Json.parseToJsonElement(output).jsonArray.mapNotNull { element ->
            val monitor = element as? JsonObject ?: return@mapNotNull null
            if (monitor["disabled"]?.jsonPrimitive?.booleanOrNull == true ||
                monitor["active"]?.jsonPrimitive?.booleanOrNull == false
            ) {
                return@mapNotNull null
            }
            val geometry = if (sway) monitor["rect"] as? JsonObject ?: return@mapNotNull null else monitor
            val scale =
                monitor["scale"]?.jsonPrimitive?.floatOrNull?.takeIf { it.isFinite() && it > 0f }
                    ?: return@mapNotNull null
            val x = geometry["x"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            val y = geometry["y"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            var width = geometry["width"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            var height = geometry["height"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            if (!sway) {
                if ((monitor["transform"]?.jsonPrimitive?.intOrNull ?: 0) % 2 != 0) {
                    val previousWidth = width
                    width = height
                    height = previousWidth
                }
                width = (width / scale).roundToInt()
                height = (height / scale).roundToInt()
            }
            if (width <= 0 || height <= 0) return@mapNotNull null
            Monitor(x, y, width, height, scale)
        }

    internal fun parseKScreenMonitors(output: String): List<Monitor> =
        outputPattern
            .findAll(output)
            .mapNotNull { match ->
                val geometry =
                    geometryPattern
                        .find(match.value)
                        ?.groupValues
                        ?: return@mapNotNull null
                val scale =
                    scalePattern
                        .find(match.value)
                        ?.groupValues
                        ?.get(1)
                        ?.toFloatOrNull()
                        ?: return@mapNotNull null
                Monitor(
                    x = geometry[1].toInt(),
                    y = geometry[2].toInt(),
                    w = geometry[3].toInt(),
                    h = geometry[4].toInt(),
                    scale = scale,
                )
            }.toList()

    private fun updateMonitorCache(monitors: List<Monitor>) {
        if (monitors.isEmpty()) return
        monitorCache.set(monitors)
        fallbackScale.set(monitors.maxOf { it.scale })
    }

    internal fun resolveCursorSettings(
        environment: Map<String, String>,
        query: (String) -> String?,
        readConfig: () -> String?,
    ): Pair<String?, Int?> {
        val needsTheme = environment["XCURSOR_THEME"].isNullOrBlank()
        val needsSize = environment["XCURSOR_SIZE"].isNullOrBlank()
        if (!needsTheme && !needsSize) return null to null
        val alreadyProbed = environment["METROLIST_CURSOR_CONFIGURED"] == "1"
        var theme = if (needsTheme && !alreadyProbed) query("cursor-theme")?.trim()?.removeSurrounding("'") else null
        var size = if (needsSize && !alreadyProbed) query("cursor-size")?.trim()?.toIntOrNull()?.takeIf { it > 0 } else null
        if ((needsTheme && theme.isNullOrBlank()) || (needsSize && size == null)) {
            val config = readConfig().orEmpty()
            if (needsTheme && theme.isNullOrBlank()) {
                theme =
                    Regex("""(?m)^[\t ]*cursorTheme[\t ]*=[\t ]*(.*)$""")
                        .find(config)
                        ?.groupValues
                        ?.get(1)
                        ?.trim()
            }
            if (needsSize && size == null) {
                size =
                    Regex("""(?m)^[\t ]*cursorSize[\t ]*=[\t ]*(\d+)[\t ]*$""")
                        .find(config)
                        ?.groupValues
                        ?.get(1)
                        ?.toIntOrNull()
                        ?.takeIf { it > 0 }
            }
        }
        return theme?.takeIf(String::isNotBlank) to size
    }

    private fun applyCursorTheme() {
        try {
            val (theme, size) =
                resolveCursorSettings(
                    environment = System.getenv(),
                    query = { runCommand("gsettings", "get", "org.gnome.desktop.interface", it) },
                    readConfig = {
                        val configHome =
                            System.getenv("XDG_CONFIG_HOME")?.takeIf(String::isNotBlank)?.let(::File)
                                ?: File(System.getProperty("user.home"), ".config")
                        File(configHome, "kcminputrc").takeIf(File::isFile)?.readText()
                    },
                )
            if (theme == null && size == null) return
            val libc = Native.load("c", LibC::class.java) as LibC
            if (theme != null) {
                libc.setenv("XCURSOR_THEME", theme, 1)
                libc.setenv("GDK_CURSOR_THEME", theme, 1)
            }
            if (size != null) libc.setenv("XCURSOR_SIZE", size.toString(), 1)
        } catch (_: Throwable) {
        }
    }

    private fun detectScale(): Float? {
        val desktop = System.getenv("XDG_CURRENT_DESKTOP")?.lowercase() ?: ""
        if (desktop.contains("gnome")) {
            detectScaleFromGnome()?.let { return it }
        }

        val envVars = listOf("GDK_SCALE", "GDK_DPI_SCALE", "XDG_SCALE", "QT_SCALE_FACTOR")
        for (env in envVars) {
            System.getenv(env)?.toFloatOrNull()?.let { if (it > 0) return it }
        }

        if (desktop.contains("hyprland")) {
            detectScaleFromHyprland()?.let { return it }
        } else if (desktop.contains("kde") || desktop.contains("plasma")) {
            detectScaleFromKScreen()?.let { return it }
        } else if (desktop.contains("sway")) {
            detectScaleFromSway()?.let { return it }
        }

        detectScaleFromGsettings()?.let { return it }
        detectScaleFromWlrRandr()?.let { return it }

        return null
    }

    internal fun detectScaleFromHyprland(query: () -> String? = { runCommand("hyprctl", "monitors", "-j") }): Float? {
        val monitors = query()?.let { runCatching { parseJsonMonitors(it, sway = false) }.getOrNull() } ?: return null
        updateMonitorCache(monitors)
        return monitors.maxOfOrNull { it.scale }
    }

    private fun detectScaleFromGsettings(): Float? =
        runCommand("gsettings", "get", "org.gnome.desktop.interface", "scaling-factor")
            ?.trim()
            ?.removePrefix("uint32 ")
            ?.toFloatOrNull()
            ?.takeIf { it > 0f }

    private fun detectScaleFromKScreen(): Float? =
        runCommand("kscreen-doctor", "-o")?.let {
            Regex("""Scale:\s*([\d.]+)""")
                .findAll(it)
                .mapNotNull { m -> m.groupValues[1].toFloatOrNull() }
                .maxOrNull()
        }

    private fun detectScaleFromWlrRandr(): Float? =
        runCommand("wlr-randr")?.let {
            Regex("""scale:\s*([\d.]+)""")
                .findAll(it)
                .mapNotNull { m -> m.groupValues[1].toFloatOrNull() }
                .maxOrNull()
        }

    private fun detectScaleFromSway(): Float? =
        runCommand("swaymsg", "-t", "get_outputs")?.let {
            Regex(""""scale"\s*:\s*([\d.]+)""")
                .findAll(it)
                .mapNotNull { m -> m.groupValues[1].toFloatOrNull() }
                .maxOrNull()
        }

    internal fun detectScaleFromGnome(
        query: (String, List<String>) -> String? = { command, arguments -> runCommand(command, *arguments.toTypedArray()) },
    ): Float? = queryGnomeState(query)?.let(::parseGnomeScale)

    private fun queryGnomeState(
        query: (String, List<String>) -> String? = { command, arguments ->
            runCommand(command, *arguments.toTypedArray())
        },
    ): String? =
        query(
            "gdbus",
            listOf(
                "call",
                "--session",
                "--dest",
                "org.gnome.Mutter.DisplayConfig",
                "--object-path",
                "/org/gnome/Mutter/DisplayConfig",
                "--method",
                "org.gnome.Mutter.DisplayConfig.GetCurrentState",
            ),
        )

    internal fun parseGnomeScale(output: String): Float? {
        // GetCurrentState stores the active scale in each logical monitor tuple, not in a 'scale' property.
        val logicalMonitor = Regex("""\(\s*-?\d+,\s*-?\d+,\s*([\d.]+),\s*(?:uint32\s+)?\d+,\s*(true|false),\s*\[""")
        val scales =
            logicalMonitor
                .findAll(output)
                .mapNotNull { match ->
                    val scale = match.groupValues[1].toFloatOrNull()?.takeIf { it in 0.1f..10.0f }
                    scale?.let { it to (match.groupValues[2] == "true") }
                }.toList()
        return scales.firstOrNull { it.second }?.first ?: scales.singleOrNull()?.first
    }

    internal fun parseGnomeMonitors(output: String): List<Monitor> {
        val physicalHeader = Regex("""\(\s*\(\s*'([^']+)'\s*,\s*'[^']*'\s*,\s*'[^']*'\s*,\s*'[^']*'\s*\)\s*,\s*\[""")
        val mode = Regex("""\(\s*'[^']+'\s*,\s*(\d+),\s*(\d+),\s*[\d.]+,\s*[\d.]+,\s*\[[^]]*],\s*\{([^}]*)}""")
        val headers = physicalHeader.findAll(output).toList()
        val dimensions =
            headers
                .mapIndexedNotNull { index, header ->
                    val block = output.substring(header.range.last + 1, headers.getOrNull(index + 1)?.range?.first ?: output.length)
                    val current =
                        mode.findAll(block).firstOrNull { Regex("""'is-current':\s*<true>""").containsMatchIn(it.groupValues[3]) }
                            ?: return@mapIndexedNotNull null
                    val width = current.groupValues[1].toIntOrNull() ?: return@mapIndexedNotNull null
                    val height = current.groupValues[2].toIntOrNull() ?: return@mapIndexedNotNull null
                    header.groupValues[1] to (width to height)
                }.toMap()
        val logical = Regex("""\(\s*(-?\d+),\s*(-?\d+),\s*([\d.]+),\s*(?:uint32\s+)?(\d+),\s*(?:true|false),\s*\[\s*\(\s*'([^']+)'""")
        val physicalLayout = Regex("""'layout-mode':\s*<(?:uint32\s+)?2>""").containsMatchIn(output)
        return logical
            .findAll(output)
            .mapNotNull { match ->
                val x = match.groupValues[1].toIntOrNull() ?: return@mapNotNull null
                val y = match.groupValues[2].toIntOrNull() ?: return@mapNotNull null
                val scale = match.groupValues[3].toFloatOrNull()?.takeIf { it in 0.1f..10f } ?: return@mapNotNull null
                val transform = match.groupValues[4].toIntOrNull() ?: return@mapNotNull null
                val (width, height) = dimensions[match.groupValues[5]] ?: return@mapNotNull null
                val divisor = if (physicalLayout) 1f else scale
                val w = ((if (transform % 2 == 0) width else height) / divisor).roundToInt()
                val h = ((if (transform % 2 == 0) height else width) / divisor).roundToInt()
                Monitor(x, y, w, h, scale).takeIf { w > 0 && h > 0 }
            }.toList()
    }

    internal fun runCommand(
        command: String,
        vararg arguments: String,
    ): String? {
        val budget = probeBudget.get() ?: ProbeBudget()
        if (budget.remainingNanos() == 0L) return null
        val executable =
            TRUSTED_EXECUTABLE_DIRECTORIES
                .asSequence()
                .map { File(it, command) }
                .firstOrNull { it.isFile && it.canExecute() } ?: return null
        return try {
            val process = ProcessBuilder(executable.absolutePath, *arguments).redirectErrorStream(true).start()
            val output = StringBuilder()
            val readerThread =
                Thread {
                    val _ =
                        runCatching {
                            process.inputStream.bufferedReader().use { reader ->
                                val buffer = CharArray(1_024)
                                while (true) {
                                    val count = reader.read(buffer)
                                    if (count < 0) break
                                    val remaining = MAX_COMMAND_OUTPUT_CHARS - output.length
                                    if (remaining > 0) output.appendRange(buffer, 0, minOf(count, remaining))
                                }
                            }
                        }
                }.apply {
                    isDaemon = true
                    start()
                }

            if (!process.waitFor(budget.remainingNanos(), TimeUnit.NANOSECONDS)) {
                process.destroyForcibly()
                readerThread.join(100)
                null
            } else {
                readerThread.join(100)
                if (readerThread.isAlive) {
                    null
                } else if (process.exitValue() == 0) {
                    output.toString()
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun log(message: String) {
        try {
            LOG_FILE.parentFile?.mkdirs()
            LOG_FILE.appendText("[${System.currentTimeMillis()}] $message\n")
        } catch (_: Exception) {
        }
    }
}

private class ProbeBudget(
    timeoutMillis: Long = 2_000L,
) {
    private val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis)

    fun remainingNanos(): Long = (deadline - System.nanoTime()).coerceAtLeast(0L)
}
