/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.deviceconnect

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeviceDiscoveryDesktopTest {
    @Test
    fun removedInterfaceRecordFallsBackToAnotherRecordForTheSameDevice() {
        val removed = DiscoveredDevice("service", "device", "", "192.0.2.1", 40_000)
        val replacement = removed.copy(host = "198.51.100.1")
        val unrelated = removed.copy(deviceId = "other", host = "203.0.113.1")

        assertEquals(replacement, desktopDiscoveryReplacement(removed, listOf(unrelated, replacement)))
        assertNull(desktopDiscoveryReplacement(removed, listOf(unrelated)))
    }
}
