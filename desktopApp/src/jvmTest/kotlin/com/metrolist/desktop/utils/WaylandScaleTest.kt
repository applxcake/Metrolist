package com.metrolist.desktop.utils

import java.io.File
import java.nio.file.Files
import kotlin.system.measureTimeMillis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WaylandScaleTest {
    @Test
    fun stalledStartupProbeExhaustsBudgetAndSkipsLaterCommands() {
        if (!File("/bin/sh").canExecute()) return
        val directory = Files.createTempDirectory("scale-budget").toFile()
        val marker = File(directory, "must-not-execute")
        try {
            val elapsed =
                measureTimeMillis {
                    WaylandScale.withProbeBudget(100L) {
                        assertNull(WaylandScale.runCommand("sh", "-c", "exec sleep 30"))
                        assertNull(WaylandScale.runCommand("touch", marker.absolutePath))
                    }
                }
            assertFalse(marker.exists())
            assertTrue(elapsed < 2_000L, "Startup probes exceeded their total budget: $elapsed ms")
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun displayRecoveryUsesOnlyVerifiedSessionData() {
        val directory = Files.createTempDirectory("session-display").toFile()
        try {
            directory.resolve("X11").mkdir()
            directory.resolve("X11/X0").writeText("")
            assertNull(WaylandScale.resolveSessionDisplay(directory) { error("no session display") })
            directory.resolve("x11-display").writeText(":1\n")
            assertEquals(":1", WaylandScale.resolveSessionDisplay(directory) { it == ":1" })
            assertNull(WaylandScale.resolveSessionDisplay(directory) { false })
            directory.resolve("x11-display").writeText("remote:0")
            assertNull(WaylandScale.resolveSessionDisplay(directory) { error("invalid session display") })
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun gnomeMonitorsUseActiveModeScaleGeometryAndRotation() {
        val output =
            """
            (uint32 7, [
              (('eDP-1', 'ACME', 'Panel', '1'), [('small', 1280, 800, 60.0, 1.0, [1.0], {}),
                ('native', 2880, 1800, 60.0, 2.0, [1.0, 1.5, 2.0], {'is-current': <true>})], {}),
              (('DP-1', 'ACME', 'Display', '2'), [('native', 3840, 2160, 60.0, 2.0, [1.0, 2.0], {'is-current': <true>})], {})],
              [(0, 0, 1.5, uint32 0, true, [('eDP-1', 'ACME', 'Panel', '1')], {}),
               (-1080, -100, 2.0, uint32 1, false, [('DP-1', 'ACME', 'Display', '2')], {})],
              {'layout-mode': <uint32 1>})
            """.trimIndent()
        assertEquals(
            listOf(WaylandScale.Monitor(0, 0, 1920, 1200, 1.5f), WaylandScale.Monitor(-1080, -100, 1080, 1920, 2f)),
            WaylandScale.parseGnomeMonitors(output),
        )
        assertEquals(2160, WaylandScale.parseGnomeMonitors(output.replace("'layout-mode': <uint32 1>", "'layout-mode': <uint32 2>"))[1].w)
        assertEquals(emptyList(), WaylandScale.parseGnomeMonitors("GDBus.Error: unavailable"))
    }

    @Test
    fun scaleFollowsLargestWindowIntersectionIncludingNegativeCoordinates() {
        val left = WaylandScale.Monitor(-1920, 0, 1920, 1080, 1f)
        val right = WaylandScale.Monitor(0, 0, 1920, 1080, 2f)
        val monitors = listOf(left, right)
        assertEquals(right, WaylandScale.monitorForWindow(monitors, -100, 0, 800, 600))
        assertEquals(left, WaylandScale.monitorForWindow(monitors, -700, 0, 800, 600))
        assertNull(WaylandScale.monitorForWindow(monitors, 0, -1000, 800, 600))
    }

    @Test
    fun hyprlandStartupProbesBeforeTheWatcherPopulatesItsCache() {
        assertEquals(
            1.5f,
            WaylandScale.detectScaleFromHyprland {
                """[{"x":0,"y":0,"width":2880,"height":1800,"scale":1.5}]"""
            },
        )
        assertNull(WaylandScale.detectScaleFromHyprland { "[]" })
        assertNull(WaylandScale.detectScaleFromHyprland { "invalid" })
        assertNull(WaylandScale.detectScaleFromHyprland { null })
    }

    @Test
    fun gnomeProbeReadsActiveLogicalMonitorScale() {
        val output =
            """
            (uint32 7, [(('eDP-1', 'ACME', 'Panel', '1'), [('2880x1800@60', 2880, 1800, 60.0, 2.0, [1.0, 1.5, 2.0], {'is-current': <true>})], {})],
            [(0, 0, 1.5, uint32 0, true, [('eDP-1', 'ACME', 'Panel', '1')], @a{sv} {}),
             (1920, 0, 2.0, uint32 0, false, [('DP-1', 'ACME', 'Display', '2')], @a{sv} {})],
            {'layout-mode': <uint32 1>})
            """.trimIndent()

        assertEquals(
            1.5f,
            WaylandScale.detectScaleFromGnome { command, arguments ->
                assertEquals("gdbus", command)
                assertEquals(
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
                    arguments,
                )
                output
            },
        )
    }

    @Test
    fun gnomeProbeFailureDoesNotInventOneXScale() {
        assertNull(WaylandScale.detectScaleFromGnome { _, _ -> null })
        assertNull(WaylandScale.parseGnomeScale("(uint32 7, [], [], {'layout-mode': <uint32 1>})"))
        assertNull(WaylandScale.parseGnomeScale("[(0, 0, 0.0, uint32 0, true, [], {})]"))
        assertNull(WaylandScale.parseGnomeScale("[(0, 0, 1.5, uint32 0, false, [], {}), (1920, 0, 2.0, uint32 0, false, [], {})]"))
        assertNull(WaylandScale.parseGnomeScale("GDBus.Error: monitor query failed"))
    }

    @Test
    fun configuredCursorNeedsNoProbesOrConfigReads() {
        assertEquals(
            null to null,
            WaylandScale.resolveCursorSettings(
                mapOf("XCURSOR_THEME" to "UserTheme", "XCURSOR_SIZE" to "32"),
                query = { error("Unexpected cursor query") },
                readConfig = { error("Unexpected config read") },
            ),
        )
    }

    @Test
    fun launcherProbeIsNotRepeatedAndKdeConfigIsReadOnce() {
        var reads = 0
        assertEquals(
            "KdeTheme" to 28,
            WaylandScale.resolveCursorSettings(
                mapOf("METROLIST_CURSOR_CONFIGURED" to "1"),
                query = { error("Launcher already probed") },
                readConfig = {
                    reads++
                    "[Mouse]\ncursorTheme=KdeTheme\ncursorSize=28\n"
                },
            ),
        )
        assertEquals(1, reads)
    }

    @Test
    fun emptyThemeAndMalformedSizeDoNotBecomeCursorOverrides() {
        assertEquals(
            null to null,
            WaylandScale.resolveCursorSettings(
                mapOf("METROLIST_CURSOR_CONFIGURED" to "1"),
                query = { error("Launcher already probed") },
                readConfig = { "cursorTheme=\ncursorSize=24invalid\n" },
            ),
        )
    }

    @Test
    fun onlyMissingCursorSettingIsQueried() {
        val queries = mutableListOf<String>()
        assertEquals(
            null to 24,
            WaylandScale.resolveCursorSettings(
                mapOf("XCURSOR_THEME" to "UserTheme"),
                query = {
                    queries += it
                    "24"
                },
                readConfig = { error("Unexpected config read") },
            ),
        )
        assertEquals(listOf("cursor-size"), queries)
    }

    @Test
    fun parsesNestedSwayGeometryAndScaledRotatedHyprlandOutputs() {
        assertEquals(
            listOf(WaylandScale.Monitor(-1920, 0, 1920, 1080, 2f)),
            WaylandScale.parseJsonMonitors(
                """[{"active":true,"scale":2,"current_mode":{"width":3840,"height":2160},"rect":{"x":-1920,"y":0,"width":1920,"height":1080}},{"active":false}]""",
                sway = true,
            ),
        )
        assertEquals(
            listOf(WaylandScale.Monitor(1920, -100, 1080, 1920, 2f)),
            WaylandScale.parseJsonMonitors(
                """[{"x":1920,"y":-100,"width":3840,"height":2160,"scale":2,"transform":1,"nested":{"x":99,"width":1}},{"disabled":true}]""",
                sway = false,
            ),
        )
    }

    @Test
    fun parsesKdeMonitorGeometryAndScale() {
        val output =
            """
            Output: 1 eDP-1 enabled connected priority 1 Panel
              Geometry: 0,0 1920x1080
              Scale: 1
            Output: 2 DP-1 enabled connected priority 2 DisplayPort
              Geometry: 1920,-120 2560x1440
              Scale: 1.25
            """.trimIndent()

        assertEquals(
            listOf(
                WaylandScale.Monitor(0, 0, 1920, 1080, 1.0f),
                WaylandScale.Monitor(1920, -120, 2560, 1440, 1.25f),
            ),
            WaylandScale.parseKScreenMonitors(output),
        )
    }

    @Test
    fun ignoresDisconnectedOutputsWithoutGeometry() {
        val output =
            """
            Output: 1 HDMI-A-1 disabled disconnected priority 0
            Output: 2 eDP-1 enabled connected priority 1 Panel
              Geometry: 0,0 2880x1800
              Scale: 2
            """.trimIndent()

        assertEquals(
            listOf(WaylandScale.Monitor(0, 0, 2880, 1800, 2.0f)),
            WaylandScale.parseKScreenMonitors(output),
        )
    }
}
