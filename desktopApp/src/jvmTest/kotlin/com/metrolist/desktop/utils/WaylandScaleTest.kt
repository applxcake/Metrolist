package com.metrolist.desktop.utils

import kotlin.test.Test
import kotlin.test.assertEquals

class WaylandScaleTest {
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

    @Test
    fun ensureDisplaySetsHeadlessPropertyAndReturnsTrue() {
        val result = WaylandScale.ensureDisplay()
        assertEquals(true, result)
        assertEquals("false", System.getProperty("java.awt.headless"))
    }
}
