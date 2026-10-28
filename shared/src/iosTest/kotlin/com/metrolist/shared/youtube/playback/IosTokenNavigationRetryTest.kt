package com.metrolist.shared.youtube.playback

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class IosTokenNavigationRetryTest {
    @Test
    fun retriesBackOffDeduplicateResetOnSuccessAndStopAfterDisposal() =
        runTest {
            val retry = IosTokenNavigationRetry(backgroundScope)
            var reloads = 0
            for (delay in listOf(1000L, 2000L, 4000L, 8000L, 16000L, 30000L, 30000L)) {
                val previous = reloads
                retry.failed { reloads++ }
                retry.failed { error("Duplicate navigation retry") }
                runCurrent()
                advanceTimeBy(delay - 1)
                assertEquals(previous, reloads)
                advanceTimeBy(1)
                runCurrent()
                assertEquals(previous + 1, reloads)
            }
            retry.ready()
            retry.failed { reloads++ }
            runCurrent()
            advanceTimeBy(1000)
            runCurrent()
            assertEquals(8, reloads)
            retry.failed { error("Disposed navigation retry") }
            retry.close()
            advanceTimeBy(30_000)
            runCurrent()
            retry.failed { error("Disposed navigation retry") }
        }
}
