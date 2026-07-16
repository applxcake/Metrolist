package com.metrolist.shared.ui.components.lyrics

import kotlin.test.Test
import kotlin.test.assertEquals

class LyricsTimingOffsetTest {
    @Test
    fun positiveOffsetDelaysLyricsAndSeek() {
        assertEquals(750L, lyricsPositionForOffset(1_000L, 250))
        assertEquals(1_250L, lyricsSeekPositionForOffset(1_000L, 250))
    }

    @Test
    fun negativeOffsetAdvancesLyricsAndClampsSeek() {
        assertEquals(1_250L, lyricsPositionForOffset(1_000L, -250))
        assertEquals(0L, lyricsSeekPositionForOffset(100L, -250))
    }

    @Test
    fun zeroOffsetLeavesTimingUnchanged() {
        assertEquals(1_000L, lyricsPositionForOffset(1_000L, 0))
        assertEquals(1_000L, lyricsSeekPositionForOffset(1_000L, 0))
    }
}
