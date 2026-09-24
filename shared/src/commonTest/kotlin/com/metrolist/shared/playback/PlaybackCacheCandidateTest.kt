package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaybackCacheCandidateTest {
    @Test
    fun cacheRequiresAConsistentPlayingSongResourceAndPosition() {
        val songA = SongItem("a", "a", null, emptyList(), null)
        val songB = SongItem("b", "b", null, emptyList(), null)
        val resourceA = resource("a")
        val resourceB = resource("b")
        val current = PlaybackCacheCandidate(2L, songB, 0L, resourceB, isPlaying = true)

        assertFalse(PlaybackCacheCandidate(2L, songB, 2_000L, resourceA, isPlaying = true).canCacheAgainst(current))
        assertFalse(PlaybackCacheCandidate(2L, songB, 2_000L, resourceB, isPlaying = true).canCacheAgainst(current))
        assertFalse(PlaybackCacheCandidate(2L, songB, 2_000L, resourceB, isPlaying = false).canCacheAgainst(current))
        assertFalse(PlaybackCacheCandidate(2L, songA, 2_000L, resourceA, isPlaying = true).canCacheAgainst(current))
        assertTrue(
            PlaybackCacheCandidate(2L, songB, 2_000L, resourceB, isPlaying = true).canCacheAgainst(current.copy(positionMs = 2_000L)),
        )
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
