package com.metrolist.shared.deviceconnect

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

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

    @Test
    fun rejectsDiscoveryAddressesOutsideTheLan() {
        assertNull(selectDeviceConnectHost(listOf("203.0.113.4", "127.0.0.1", "not-an-address")))
        assertTrue(isDeviceConnectLanHost("fd00::4"))
        assertTrue(isDeviceConnectLanHost("fe80::4%wlan0"))
        assertFalse(isDeviceConnectLanHost("2001:db8::4"))
        listOf(
            "fd00",
            "fd00:1",
            "fd00:::1",
            "fd00::1::2",
            "fd00:1:2:3:4:5:6:7:8",
            "fd00::12345",
            "fd00::1%]@example.com",
            "192.168.1.4%eth0",
        ).forEach {
            assertFalse(isDeviceConnectLanHost(it), it)
        }
        assertTrue(isDeviceConnectLanHost("fd00:1:2:3:4:5:6:7"))
    }
}
