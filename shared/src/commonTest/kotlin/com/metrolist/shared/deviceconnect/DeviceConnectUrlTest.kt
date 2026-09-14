package com.metrolist.shared.deviceconnect

import kotlin.test.Test
import kotlin.test.assertEquals

class DeviceConnectUrlTest {
    @Test
    fun formatsIpv4Host() {
        assertEquals("ws://192.168.1.20:8765/connect", deviceConnectWebSocketUrl("192.168.1.20", 8765))
    }

    @Test
    fun bracketsIpv6Host() {
        assertEquals("ws://[2001:db8::20]:8765/connect", deviceConnectWebSocketUrl("2001:db8::20", 8765))
    }

    @Test
    fun encodesIpv6ScopeZone() {
        assertEquals("ws://[fe80::20%25wlan0]:8765/connect", deviceConnectWebSocketUrl("fe80::20%wlan0", 8765))
    }

    @Test
    fun prefersHostOnSameLanPrefix() {
        assertEquals(
            "192.168.1.44",
            selectDeviceConnectHost(listOf("10.8.0.44", "192.168.1.44"), localHost = "192.168.1.20"),
        )
    }

    @Test
    fun fallsBackWhenNoLanPrefixMatches() {
        assertEquals(
            "10.8.0.44",
            selectDeviceConnectHost(listOf("10.8.0.44", "172.16.0.44"), localHost = "192.168.1.20"),
        )
    }
}
