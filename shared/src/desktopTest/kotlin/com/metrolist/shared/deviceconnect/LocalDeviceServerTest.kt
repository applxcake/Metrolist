package com.metrolist.shared.deviceconnect

import java.net.ServerSocket
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LocalDeviceServerTest {
    @Test
    fun startsOnAnEphemeralPortAndReleasesIt() {
        val server = LocalDeviceServer()
        val port = server.start(0) {}
        assertTrue(port > 0)

        server.stop()

        ServerSocket(port).use { assertTrue(it.isBound) }
    }

    @Test
    fun startsOnTheRequestedPortAndReleasesIt() {
        val requestedPort = ServerSocket(0).use { it.localPort }
        val server = LocalDeviceServer()
        val port = server.start(requestedPort) {}
        assertEquals(requestedPort, port)

        server.stop()

        ServerSocket(port).use { assertTrue(it.isBound) }
    }
}
