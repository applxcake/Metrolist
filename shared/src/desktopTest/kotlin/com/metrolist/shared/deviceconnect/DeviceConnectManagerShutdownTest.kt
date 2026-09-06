package com.metrolist.shared.deviceconnect

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class DeviceConnectManagerShutdownTest {
    @Test
    fun releasesEnabledDesktopManagerPromptly() {
        val manager = DeviceConnectManager()
        val elapsed =
            runBlocking {
                manager.enable(Unit)
                var released = false
                try {
                    manager.loopbackTest()
                    val connected =
                        withTimeoutOrNull(10_000) {
                            manager.state.first { state ->
                                state.peers.any { it.state == DeviceConnectManager.PeerState.CONNECTED }
                            }
                        }
                    assertTrue(
                        connected != null,
                        manager.state.value.log
                            .joinToString("\n") { it.message },
                    )
                    measureTime {
                        manager.release()
                        released = true
                    }
                } finally {
                    if (!released) manager.release()
                }
            }

        assertTrue(elapsed < 5.seconds, "Device Connect release took $elapsed")
    }
}
