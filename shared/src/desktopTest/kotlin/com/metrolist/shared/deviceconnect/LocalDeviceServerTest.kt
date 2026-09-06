package com.metrolist.shared.deviceconnect

import java.net.ServerSocket
import kotlin.test.Test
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
}
