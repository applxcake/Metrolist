package com.metrolist.desktop.window

import java.awt.Point
import java.awt.Rectangle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DesktopWindowGeometryTest {
    @Test
    fun restoresSecondMonitorPositionAndRejectsDisconnectedOrMalformedPositions() {
        val primary = Rectangle(0, 0, 1920, 1080)
        val secondary = Rectangle(-2560, -100, 2560, 1440)
        assertEquals(Point(-2000, 100), restoreWindowPosition("-2000,100", listOf(primary, secondary)))
        assertNull(restoreWindowPosition("-2000,100", listOf(primary)))
        for (value in listOf("", "1", "1,2,3", "NaN,0", "0,2147483648", "1919,1079")) {
            assertNull(restoreWindowPosition(value, listOf(primary)))
        }
    }
}
