package com.metrolist.shared.youtube.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.SocketException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals

class JvmPlaybackNetworkMonitorTest {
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
