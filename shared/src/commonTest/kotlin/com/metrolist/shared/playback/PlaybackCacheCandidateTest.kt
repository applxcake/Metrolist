package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaybackCacheCandidateTest {
    @Test
    fun cacheRequiresAConsistentPlayingSongResourceAndPosition() {
        val songA = SongItem("a", "a", null, emptyList(), null)
        val songB = SongItem("b", "b", null, emptyList(), null)
        val resourceA = resource("a")
        val resourceB = resource("b")
        val current = PlaybackCacheCandidate(2L, songB, 0L, 10_000L, resourceB, isPlaying = true)

        assertFalse(PlaybackCacheCandidate(2L, songB, 7_499L, 10_000L, resourceA, isPlaying = true).canCacheAgainst(current))
        assertFalse(
            PlaybackCacheCandidate(
                2L,
                songB,
                7_499L,
                10_000L,
                resourceB,
                isPlaying = true,
            ).canCacheAgainst(current.copy(positionMs = 7_499L)),
        )
        assertFalse(
            PlaybackCacheCandidate(
                2L,
                songB,
                7_500L,
                10_000L,
                resourceB,
                isPlaying = false,
            ).canCacheAgainst(current.copy(positionMs = 7_500L)),
        )
        assertFalse(
            PlaybackCacheCandidate(
                2L,
                songA,
                7_500L,
                10_000L,
                resourceA,
                isPlaying = true,
            ).canCacheAgainst(current.copy(positionMs = 7_500L)),
        )
        assertTrue(
            PlaybackCacheCandidate(
                2L,
                songB,
                7_500L,
                10_000L,
                resourceB,
                isPlaying = true,
            ).canCacheAgainst(current.copy(positionMs = 7_500L)),
        )
        assertFalse(
            PlaybackCacheCandidate(2L, songB, 9_000L, 0L, resourceB, isPlaying = true).canCacheAgainst(
                current.copy(positionMs = 9_000L, durationMs = 0L),
            ),
        )
        assertFalse(
            PlaybackCacheCandidate(2L, songB, 7_500L, 10_000L, resourceB, isPlaying = true).canCacheAgainst(
                current.copy(positionMs = 7_500L, durationMs = 12_000L),
            ),
        )
    }

    @Test
    fun thresholdRequiresKnownDurationAndRoundsUpToTheNextMillisecond() {
        assertFalse(hasReachedPlaybackCacheThreshold(10_000L, 0L))
        assertFalse(hasReachedPlaybackCacheThreshold(10_000L, -1L))
        assertFalse(hasReachedPlaybackCacheThreshold(7_499L, 10_000L))
        assertTrue(hasReachedPlaybackCacheThreshold(7_500L, 10_000L))
        assertTrue(hasReachedPlaybackCacheThreshold(9_000L, 10_000L))
        assertFalse(hasReachedPlaybackCacheThreshold(7_500L, 10_001L))
        assertTrue(hasReachedPlaybackCacheThreshold(7_501L, 10_001L))
        assertFalse(hasReachedPlaybackCacheThreshold(Long.MAX_VALUE / 2, Long.MAX_VALUE))
        assertTrue(hasReachedPlaybackCacheThreshold(Long.MAX_VALUE, Long.MAX_VALUE))
    }

    @Test
    fun cacheUsesOutgoingTrackWhileCrossfadeIsActive() {
        val outgoing = 1L to SongItem("outgoing", "outgoing", null, emptyList(), null)
        val incoming = 2L to SongItem("incoming", "incoming", null, emptyList(), null)

        assertEquals(outgoing, selectPlaybackCacheInstance(incoming, outgoing, isCrossfading = true))
        assertEquals(incoming, selectPlaybackCacheInstance(incoming, outgoing, isCrossfading = false))
        assertEquals(null, selectPlaybackCacheInstance(incoming, null, isCrossfading = true))
    }

    private fun resource(videoId: String) =
        PlaybackResource(
            videoId = videoId,
            url = "https://audio.example/$videoId",
            headers = emptyMap(),
            loudnessDb = null,
            expiresAt = null,
        )
}
