package com.metrolist.android.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackResourceTargetTest {
    private val target = ExoMusicPlayer.PlaybackTarget(index = 2, resourceKey = "resource-7")

    @Test
    fun chunkedRangeCapsKnownContentToOneChunk() {
        assertEquals(
            262_143L,
            resolveBoundedRangeEnd(
                start = 0L,
                requestedLength = null,
                contentLength = 5_000_000L,
                chunkSize = 262_144L,
                useRangeChunks = true,
            ),
        )
    }

    @Test
    fun singleRangeUsesFullKnownContent() {
        assertEquals(
            4_999_999L,
            resolveBoundedRangeEnd(
                start = 0L,
                requestedLength = null,
                contentLength = 5_000_000L,
                chunkSize = 1_048_576L,
                useRangeChunks = false,
            ),
        )
        assertNull(
            resolveBoundedRangeEnd(
                start = 5_000_000L,
                requestedLength = null,
                contentLength = 5_000_000L,
                chunkSize = 1_048_576L,
                useRangeChunks = false,
            ),
        )
    }

    @Test
    fun exactQueueOccurrenceAndResourceCanCommit() {
        assertTrue(
            playbackTargetMatches(
                expected = target,
                actualIndex = 2,
                actualResourceKey = "resource-7",
                songIdAtIndex = "song",
                expectedSongId = "song",
            ),
        )
    }

    @Test
    fun replacedResourceRejectsStaleCommit() {
        assertFalse(
            playbackTargetMatches(
                expected = target,
                actualIndex = 2,
                actualResourceKey = "resource-8",
                songIdAtIndex = "song",
                expectedSongId = "song",
            ),
        )
    }

    @Test
    fun duplicateSongAtDifferentQueueIndexRejectsCommit() {
        assertFalse(
            playbackTargetMatches(
                expected = target,
                actualIndex = 3,
                actualResourceKey = "resource-7",
                songIdAtIndex = "song",
                expectedSongId = "song",
            ),
        )
    }

    @Test
    fun removedOrChangedSongRejectsCommit() {
        assertFalse(
            playbackTargetMatches(
                expected = target,
                actualIndex = 2,
                actualResourceKey = "resource-7",
                songIdAtIndex = null,
                expectedSongId = "song",
            ),
        )
    }
}
