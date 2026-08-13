package com.metrolist.android.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackResourceTargetTest {
    private val target = ExoMusicPlayer.PlaybackTarget(index = 2, resourceKey = "resource-7")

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
