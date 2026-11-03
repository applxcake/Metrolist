package com.metrolist.shared.playback

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackNetworkRecoveryTest {
    @Test
    fun offlinePlaybackWaitsAndResumesAtTheLatestPosition() =
        runTest {
            var connected = false
            var position = 6_274L
            var reconnecting = false
            var attempts = 0
            val recovery =
                async {
                    PlaybackNetworkRecovery.recover(
                        { true },
                        { connected },
                        { true },
                        { position },
                        { reconnecting = it },
                        testScheduler.timeSource,
                    ) {
                        attempts++
                        assertEquals(16_274L, position)
                        true
                    }
                }
            runCurrent()
            repeat(40) {
                position += 250L
                advanceTimeBy(250L)
            }
            runCurrent()
            assertFalse(reconnecting)
            advanceTimeBy(90_000L)
            runCurrent()
            assertTrue(reconnecting)
            assertEquals(0, attempts)
            assertFalse(recovery.isCompleted)
            connected = true
            advanceTimeBy(500L)
            assertTrue(recovery.await())
            assertEquals(1, attempts)
            assertFalse(reconnecting)
        }

    @Test
    fun pausedPlaybackCanWaitIndefinitelyAndRemainsPausedAfterReconnect() =
        runTest {
            var connected = false
            var playing = true
            var reconnecting = false
            val recovery =
                async {
                    PlaybackNetworkRecovery.recover(
                        { true },
                        { connected },
                        { playing },
                        { 6_274L },
                        { reconnecting = it },
                        testScheduler.timeSource,
                    ) {
                        assertFalse(playing)
                        true
                    }
                }
            advanceTimeBy(90_000L)
            playing = false
            advanceTimeBy(600_000L)
            runCurrent()
            assertFalse(reconnecting)
            assertFalse(recovery.isCompleted)
            connected = true
            advanceTimeBy(500L)
            assertTrue(recovery.await())
        }

    @Test
    fun unusableNetworkExhaustsOnlyAfterTwoMinutesOfStalledPlayback() =
        runTest {
            var reconnecting = false
            val recovery =
                async {
                    PlaybackNetworkRecovery.recover(
                        { true },
                        { false },
                        { true },
                        { 6_274L },
                        { reconnecting = it },
                        testScheduler.timeSource,
                    ) { error("No route must not consume resolver attempts") }
                }
            advanceTimeBy(119_999L)
            assertFalse(recovery.isCompleted)
            assertTrue(reconnecting)
            advanceTimeBy(1L)
            assertFalse(recovery.await())
            assertFalse(reconnecting)
        }

    @Test
    fun routeAloneDoesNotProveConnectivityAndFailedRequestsBackOff() =
        runTest {
            val attempts = mutableListOf<Long>()
            val recovery =
                async {
                    PlaybackNetworkRecovery.recover(
                        { true },
                        { true },
                        { true },
                        { 0L },
                        {},
                        testScheduler.timeSource,
                    ) {
                        attempts += testScheduler.currentTime
                        false
                    }
                }
            advanceTimeBy(119_999L)
            assertFalse(recovery.isCompleted)
            assertTrue(attempts.size in 5..20)
            assertTrue(attempts.zipWithNext().all { (a, b) -> b - a >= 1_000L })
            assertFalse(recovery.await())
        }

    @Test
    fun trackChangesAndCancellationStopPendingRetries() =
        runTest {
            for (cancel in listOf(false, true)) {
                var current = true
                var cancelledAttempt = false
                var reconnecting = false
                val recovery =
                    async {
                        PlaybackNetworkRecovery.recover(
                            { current },
                            { true },
                            { true },
                            { 0L },
                            { reconnecting = it },
                            testScheduler.timeSource,
                        ) {
                            try {
                                awaitCancellation()
                            } finally {
                                cancelledAttempt = true
                            }
                        }
                    }
                advanceTimeBy(1_500L)
                assertTrue(reconnecting)
                if (cancel) {
                    recovery.cancelAndJoin()
                } else {
                    current = false
                    advanceTimeBy(250L)
                    assertFalse(recovery.await())
                }
                assertTrue(cancelledAttempt)
                assertFalse(reconnecting)
            }
        }

    @Test
    fun successfulHandoffCanReplaceThePlaybackInstance() =
        runTest {
            var current = true
            assertTrue(
                PlaybackNetworkRecovery.recover(
                    { current },
                    { true },
                    { true },
                    { 0L },
                    {},
                    testScheduler.timeSource,
                ) {
                    current = false
                    true
                },
            )
        }

    @Test
    fun cancelledResolverFlightRetriesWithoutCancellingPlaybackRecovery() =
        runTest {
            var attempts = 0
            assertTrue(
                PlaybackNetworkRecovery.recover(
                    { true },
                    { true },
                    { true },
                    { 0L },
                    {},
                    testScheduler.timeSource,
                ) {
                    if (++attempts == 1) throw CancellationException("Network scope changed")
                    true
                },
            )
            assertEquals(2, attempts)
        }

    @Test
    fun stalledRequestsHaveADeadlineWithoutEndingRecoveryImmediately() =
        runTest {
            var attempts = 0
            val recovery =
                async {
                    PlaybackNetworkRecovery.recover(
                        { true },
                        { true },
                        { true },
                        { 0L },
                        {},
                        testScheduler.timeSource,
                    ) {
                        attempts++
                        awaitCancellation()
                    }
                }
            advanceTimeBy(95_000L)
            assertFalse(recovery.isCompleted)
            assertTrue(attempts >= 3)
            assertFalse(recovery.await())
        }
}
