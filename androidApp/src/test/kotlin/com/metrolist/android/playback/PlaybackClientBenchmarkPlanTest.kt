package com.metrolist.android.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackClientBenchmarkPlanTest {
    @Test
    fun probesUseStableIdsInRequestedOrder() {
        assertEquals(
            listOf("p44RM_ZQGgE", "1-iKwZKc7Ok", "5QBLlknVo7E"),
            playbackClientBenchmarkProbes.map { it.song.id },
        )
        assertEquals(true, playbackClientBenchmarkProbes[1].isKidsContent)
        assertEquals(true, playbackClientBenchmarkProbes[2].song.isExplicit)
        assertEquals(true, playbackClientBenchmarkProbes[2].isAgeRestricted)
    }

    @Test
    fun selectionRoundTripUsesCatalogOrderAndDropsUnknownIds() {
        val selection = parsePlaybackClientBenchmarkSelection("ANDROID_VR_SABR,unknown,WEB_REMIX,ANDROID_VR_SABR")

        assertEquals(setOf("ANDROID_VR_SABR", "WEB_REMIX"), selection)
        assertEquals("WEB_REMIX,ANDROID_VR_SABR", serializePlaybackClientBenchmarkSelection(selection))
        assertEquals(6, playbackClientBenchmarkCaseCount(selection))
        assertEquals(4, playbackClientBenchmarkNotTestedCaseCount(totalCases = 6, completedCases = 2))
        assertEquals(0, playbackClientBenchmarkNotTestedCaseCount(totalCases = 6, completedCases = 8))
    }

    @Test
    fun seekTargetsMatchBenchmarkContractAndStayInBounds() {
        assertEquals(40_000L, playbackClientBenchmarkBackSeekTarget(70_000L))
        assertEquals(0L, playbackClientBenchmarkBackSeekTarget(20_000L))
        assertEquals(80_000L, playbackClientBenchmarkForwardSeekTarget(40_000L, 96_000L))
        assertEquals(94_000L, playbackClientBenchmarkForwardSeekTarget(80_000L, 96_000L))
        assertTrue(PLAYBACK_CLIENT_BENCHMARK_PLAY_MS == 70_000L)
    }

    @Test
    fun resultPassesOnlyAfterEveryStageWithoutObservedFailures() {
        val clean =
            PlaybackClientBenchmarkResult(
                clientId = "ANDROID_VR_SABR",
                videoId = "p44RM_ZQGgE",
                ready = true,
                playedFor70Seconds = true,
                seekBackSucceeded = true,
                seekForwardSucceeded = true,
            )

        assertTrue(clean.passed)
        assertFalse(
            clean
                .copy(
                    failures =
                        listOf(
                            PlaybackClientBenchmarkFailure(
                                kind = PlaybackClientBenchmarkFailureKind.PLAYER_ERROR,
                                mediaId = "p44RM_ZQGgE",
                                errorCode = 2004,
                                causeClass = "InvalidResponseCodeException",
                            ),
                        ),
                ).passed,
        )
        assertFalse(clean.copy(seekForwardSucceeded = false).passed)
        assertFalse(clean.copy(terminalFailure = "TimeoutCancellationException").passed)
    }
}
