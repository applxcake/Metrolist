package com.metrolist.shared.ui.components.lyrics.words

import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackTimestampProgressTest {
    @Test
    fun progressIsDerivedOnlyFromPlaybackTimestamp() {
        assertEquals(0f, playbackTimestampProgress(900L, 1_000L, 2_000L))
        assertEquals(0.5f, playbackTimestampProgress(1_500L, 1_000L, 2_000L))
        assertEquals(1f, playbackTimestampProgress(2_500L, 1_000L, 2_000L))
    }

    @Test
    fun zeroLengthSyllableCompletesAtItsTimestamp() {
        assertEquals(0f, playbackTimestampProgress(999L, 1_000L, 1_000L))
        assertEquals(1f, playbackTimestampProgress(1_000L, 1_000L, 1_000L))
        assertEquals(1f, playbackTimestampProgress(1_001L, 1_000L, 1_000L))
    }

    @Test
    fun negativeLengthSyllableCompletesAtItsStartTimestamp() {
        assertEquals(0f, playbackTimestampProgress(999L, 1_000L, 900L))
        assertEquals(1f, playbackTimestampProgress(1_000L, 1_000L, 900L))
    }

    @Test
    fun seekedTimestampRecomputesProgressInEitherDirection() {
        assertEquals(0.8f, playbackTimestampProgress(1_800L, 1_000L, 2_000L))
        assertEquals(0.2f, playbackTimestampProgress(1_200L, 1_000L, 2_000L))
    }
}
