package com.metrolist.shared.playback

import com.metrolist.shared.youtube.playback.PlaybackEventLog
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class TokenlessStreamRenewalTest {
    private val tokenless =
        PlaybackResource(
            "song",
            "https://example.test/audio",
            emptyMap(),
            null,
            null,
            clientName = "VISIONOS",
            profileId = "VISIONOS_0_1__nopo",
        )

    @Test
    fun renewalTracksMediaWindowsPauseSeekAndNewResource() =
        runTest {
            val resources = MutableStateFlow<PlaybackResource?>(tokenless)
            val positions = MutableStateFlow(0L)
            var active = true
            var renewals = 0
            val job =
                launch {
                    TokenlessStreamRenewal.observe(resources, positions, { active }) {
                        renewals++
                        true
                    }
                }
            runCurrent()
            positions.value = 44_000L
            runCurrent()
            assertEquals(0, renewals)
            active = false
            positions.value = 45_000L
            runCurrent()
            assertEquals(0, renewals)
            active = true
            positions.value = 45_001L
            runCurrent()
            assertEquals(1, renewals)
            positions.value = 90_001L
            runCurrent()
            assertEquals(2, renewals)
            positions.value = 10_000L
            runCurrent()
            positions.value = 55_000L
            runCurrent()
            assertEquals(3, renewals)
            resources.value = tokenless.copy(profileId = "WEB_REMIX__po")
            runCurrent()
            positions.value = 200_000L
            runCurrent()
            assertEquals(3, renewals)
            job.cancelAndJoin()
            assertFalse(TokenlessStreamRenewal.needsRenewal(tokenless.copy(clientName = "local")))
            assertFalse(TokenlessStreamRenewal.needsRenewal(tokenless.copy(url = "https://example.test/live/1")))
        }

    @Test
    fun seekingBackDoesNotPostponeRenewalPastTheSessionCutoff() =
        runTest {
            val resources = MutableStateFlow<PlaybackResource?>(tokenless)
            val positions = MutableStateFlow(0L)
            var renewed = false
            val job =
                launch {
                    TokenlessStreamRenewal.observe(resources, positions, { true }) {
                        renewed = true
                        true
                    }
                }
            runCurrent()
            positions.value = 44_000L
            runCurrent()
            positions.value = 0L
            runCurrent()
            positions.value = 1_000L
            runCurrent()
            assertTrue(renewed)
            job.cancelAndJoin()
        }

    @Test
    fun successfulAlternativeStopsFallbackAndFailedAttemptsKeepPlayback() =
        runTest {
            for (succeeds in listOf(true, false)) {
                var resolves = 0
                val result =
                    TokenlessStreamRenewal.renew(
                        tokenless,
                        { 45_000L },
                        { true },
                        resolve = { _, _ ->
                            resolves++
                            tokenless.copy(profileId = "WEB_REMIX__po")
                        },
                        replace = { succeeds },
                    )
                assertEquals(succeeds, result)
                assertEquals(if (succeeds) 1 else 2, resolves)
            }
        }

    @Test
    fun fullyEndingTrackDoesNotRenew() =
        runTest {
            val resource = MutableStateFlow<PlaybackResource?>(tokenless.copy(durationSeconds = 60L))
            val position = MutableStateFlow(0L)
            val job =
                launch {
                    TokenlessStreamRenewal.observe(resource, position, { true }) { error("Track ends before the cutoff") }
                }
            runCurrent()
            position.value = 45_000L
            runCurrent()
            position.value = 59_000L
            runCurrent()
            job.cancelAndJoin()
        }

    @Test
    fun changingTracksCancelsPendingRenewalAndFailuresBackOff() =
        runTest {
            val resources = MutableStateFlow<PlaybackResource?>(tokenless)
            val positions = MutableStateFlow(0L)
            var calls = 0
            var cancelled = false
            val job =
                launch {
                    TokenlessStreamRenewal.observe(resources, positions, { true }) {
                        calls++
                        if (calls == 1) {
                            false
                        } else {
                            try {
                                awaitCancellation()
                            } finally {
                                cancelled = true
                            }
                        }
                    }
                }
            runCurrent()
            positions.value = 45_000L
            runCurrent()
            assertEquals(1, calls)
            advanceTimeBy(TokenlessStreamRenewal.RETRY_DELAY_MS - 1)
            runCurrent()
            assertEquals(1, calls)
            advanceTimeBy(1)
            runCurrent()
            assertEquals(2, calls)
            resources.value = null
            runCurrent()
            assertTrue(cancelled)
            job.cancelAndJoin()
        }

    @Test
    fun triesOtherClientsBeforeFreshTokenlessAndPreservesCurrentPosition() =
        runTest {
            for (failPreparation in listOf(false, true)) {
                PlaybackEventLog.clear()
                val overrides = mutableListOf<String?>()
                val replacements = mutableListOf<PlaybackResource>()
                var position = 45_000L
                val fresh = tokenless.copy(url = "https://example.test/fresh")
                assertTrue(
                    TokenlessStreamRenewal.renew(
                        tokenless,
                        { position },
                        { true },
                        resolve = { override, excluded ->
                            assertEquals(if (override == null) setOf(tokenless.profileId) else emptySet(), excluded)
                            overrides += override
                            if (override == null) {
                                if (failPreparation) {
                                    tokenless.copy(profileId = "WEB_REMIX__po")
                                } else {
                                    delay(TokenlessStreamRenewal.RESOLVE_TIMEOUT_MS + 1)
                                    error("must time out")
                                }
                            } else {
                                fresh
                            }
                        },
                        replace = { replacement ->
                            replacements += replacement
                            position = 51_000L
                            replacement === fresh
                        },
                    ),
                )
                assertEquals(listOf(null, "VISIONOS_0_1"), overrides)
                assertEquals(fresh, replacements.last())
                assertEquals(51_000L, position)
                val events = PlaybackEventLog.events.value
                assertEquals(2, events.count { it.message == "Proactive tokenless stream re-resolution started." })
                assertEquals(fresh.profileId, events.last().profileId)
                assertEquals("51000", events.last().details["positionMs"])
                PlaybackEventLog.clear()
            }
        }

    @Test
    fun staleResultsAndCancellationNeverReplacePlayback() =
        runTest {
            var current = true
            var replaced = false
            assertFalse(
                TokenlessStreamRenewal.renew(
                    tokenless,
                    { 45_000L },
                    { current },
                    resolve = { _, _ ->
                        current = false
                        tokenless
                    },
                    replace = {
                        replaced = true
                        true
                    },
                ),
            )
            assertFalse(replaced)
            var calls = 0
            try {
                TokenlessStreamRenewal.renew(tokenless, { 45_000L }, { true }, resolve = { _, _ ->
                    calls++
                    throw CancellationException()
                }, replace = { error("cancelled") })
                error("cancellation swallowed")
            } catch (_: CancellationException) {
                assertEquals(1, calls)
            }
        }
}
