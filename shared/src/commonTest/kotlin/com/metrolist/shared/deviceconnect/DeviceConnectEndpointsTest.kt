package com.metrolist.shared.deviceconnect

import kotlin.test.Test
import kotlin.test.assertEquals

class DeviceConnectEndpointsTest {
    @Test
    fun spoofedAdvertisementCannotReplaceAuthenticatedEndpointAndFailedCandidatesRotate() {
        val endpoints = DeviceConnectEndpoints()
        val real = DiscoveredDevice("real", "device", "Device", "192.168.1.2", 4000)
        val spoof = real.copy(serviceName = "spoof", host = "192.168.1.3")
        endpoints.discover(spoof)
        endpoints.authenticated(
            DeviceConnectManager.PeerDevice(
                real.deviceId,
                real.deviceName,
                real.host,
                real.port,
                DeviceConnectManager.PeerState.CONNECTED,
                serviceName = real.serviceName,
            ),
        )
        endpoints.discover(spoof)
        assertEquals(real, endpoints.first(real.deviceId))
        endpoints.failed(real.deviceId, real.host, real.port)
        assertEquals(spoof, endpoints.first(real.deviceId))
        endpoints.failed(spoof.deviceId, spoof.host, spoof.port)
        assertEquals(real, endpoints.first(real.deviceId))
        endpoints.lost(spoof)
        assertEquals(real, endpoints.first(real.deviceId))
    }
}
