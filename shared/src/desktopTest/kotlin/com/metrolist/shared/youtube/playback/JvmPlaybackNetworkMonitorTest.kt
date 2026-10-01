package com.metrolist.shared.youtube.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.SocketException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test

class JvmPlaybackNetworkMonitorTest {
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
