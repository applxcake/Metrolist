package com.metrolist.shared.youtube.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.InetAddress
import java.net.SocketException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class JvmPlaybackNetworkMonitorTest {
    @Test
    fun showingTheAppDetectsReconnectionWithoutActivePlayback(): Unit =
        runBlocking {
            val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
            var connected = false
            val monitor =
                JvmPlaybackNetworkMonitor(scope, pollIntervalMs = 10, snapshot = {
                    PlaybackNetworkState("foreground-test", connected)
                })
            try {
                monitor.setPlaybackActive(false)
                monitor.start()
                withTimeout(5_000) { PlaybackNetworkStateStore.state.first { it.scope == "foreground-test" && !it.connected } }
                connected = true
                monitor.setForegroundActive(true)
                withTimeout(5_000) { PlaybackNetworkStateStore.state.first { it.scope == "foreground-test" && it.connected } }
            } finally {
                monitor.stop()
                scope.cancel()
            }
        }

    @Test
    fun anActiveBridgeWithoutAServiceRouteIsOffline() {
        val bridge = InetAddress.getByName("192.0.2.1")
        val wifi = InetAddress.getByName("192.0.2.2")
        val service = InetAddress.getByName("198.51.100.1")
        val hosts = listOf("music.youtube.com")
        assertFalse(hasPlaybackRoute(hosts, setOf(bridge), { listOf(service) }, { throw SocketException("No route") }))
        assertFalse(hasPlaybackRoute(hosts, setOf(bridge), { listOf(service) }, { wifi }))
        assertTrue(hasPlaybackRoute(hosts, setOf(bridge, wifi), { listOf(service) }, { wifi }))
    }

    @Test
    fun routeChecksTryEachAddressAndSupportALocalProxy() {
        val wifi = InetAddress.getByName("192.0.2.2")
        val ipv4 = InetAddress.getByName("198.51.100.1")
        val ipv6 = InetAddress.getByName("2001:db8::1")
        assertTrue(
            hasPlaybackRoute(listOf("music.youtube.com"), setOf(wifi), { listOf(ipv6, ipv4) }) {
                if (it == ipv6) throw SocketException("IPv6 unavailable")
                wifi
            },
        )
        val loopback = InetAddress.getLoopbackAddress()
        assertTrue(hasPlaybackRoute(listOf("localhost"), setOf(wifi), { listOf(loopback) }, { loopback }))
        assertFalse(hasPlaybackRoute(listOf("music.youtube.com"), setOf(wifi), { error("DNS unavailable") }, { wifi }))
    }

    @Test
    fun idleMonitorBacksOffAndActivationTakesAnImmediateSnapshot(): Unit =
        runBlocking {
            val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
            val attempts = AtomicInteger()
            val monitor =
                JvmPlaybackNetworkMonitor(scope, pollIntervalMs = 10, snapshot = {
                    PlaybackNetworkState("idle-test-${attempts.incrementAndGet()}")
                })
            try {
                monitor.setPlaybackActive(false)
                monitor.start()
                withTimeout(5_000) { PlaybackNetworkStateStore.state.first { it.scope == "idle-test-1" } }
                delay(100)
                assertEquals(1, attempts.get())
                monitor.setPlaybackActive(true)
                withTimeout(5_000) { PlaybackNetworkStateStore.state.first { it.scope != "idle-test-1" } }
            } finally {
                monitor.stop()
                scope.cancel()
            }
        }

    @Test
    fun retriesAfterSnapshotFailure() {
        runBlocking {
            val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
            val attempts = AtomicInteger()
            val initialState = PlaybackNetworkState("network-initial")
            val recoveredState = PlaybackNetworkState("network-recovered")
            PlaybackNetworkStateStore.publish(initialState)
            val monitor =
                JvmPlaybackNetworkMonitor(scope, pollIntervalMs = 10, snapshot = {
                    if (attempts.incrementAndGet() == 1) {
                        throw SocketException("GetIfTable2 failed")
                    }
                    recoveredState
                })
            try {
                monitor.start()
                withTimeout(5_000) { PlaybackNetworkStateStore.state.first { it == recoveredState } }
            } finally {
                monitor.stop()
                scope.cancel()
            }
        }
    }
}
