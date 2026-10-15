package com.metrolist.android.playback

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QueuePlaybackResolveDeadlineTest {
    @Test
    fun initialResolveIsBoundedByTheWholeQueueDeadline() =
        runTest {
            var resolveStarted = false

            val result =
                withQueuePlaybackResolveDeadline(
                    deadlineAtMs = 30_000L,
                    nowMs = { 0L },
                ) {
                    resolveStarted = true
                    delay(55_000L)
                    "resolved"
                }

            assertTrue(resolveStarted)
            assertNull(result)
            assertEquals(30_000L, testScheduler.currentTime)
        }

    @Test
    fun retryUsesOnlyTheTimeRemainingFromTheOriginalDeadline() =
        runTest {
            var nowMs = 0L
            withQueuePlaybackResolveDeadline(30_000L, { nowMs }) {
                delay(20_000L)
                nowMs = 20_000L
            }

            val result =
                withQueuePlaybackResolveDeadline(30_000L, { nowMs }) {
                    delay(20_000L)
                    "resolved"
                }

            assertNull(result)
            assertEquals(30_000L, testScheduler.currentTime)
        }
}
