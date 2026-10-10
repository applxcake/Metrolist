package com.metrolist.shared.api.lyrics

import com.metrolist.shared.api.lyrics.LyricsUtils.lyricsPositionForOffset
import com.metrolist.shared.api.lyrics.LyricsUtils.lyricsSeekPositionForOffset
import kotlin.test.Test
import kotlin.test.assertEquals

class LyricsTimingTest {
    private val lines = LyricsUtils.parseLyrics("[00:01.00]First\n[00:02.00]Second")

    @Test
    fun positiveOffsetAdvancesLineSelectionAndNegativeOffsetDelaysIt() {
        assertEquals(0, LyricsUtils.findCurrentLineIndex(lines, lyricsPositionForOffset(1_500, 0)))
        assertEquals(1, LyricsUtils.findCurrentLineIndex(lines, lyricsPositionForOffset(1_500, 500)))
        assertEquals(0, LyricsUtils.findCurrentLineIndex(lines, lyricsPositionForOffset(2_000, -500)))
        assertEquals(-1, LyricsUtils.findCurrentLineIndex(lines, lyricsPositionForOffset(0, -500)))
    }

    @Test
    fun seekingToALineInvertsThePlaybackOffset() {
        for (offset in listOf(-500, 0, 500)) {
            val seekPosition = lyricsSeekPositionForOffset(lines[1].time, offset)
            assertEquals(2_000L - offset, seekPosition)
            val lyricsPosition = lyricsPositionForOffset(seekPosition, offset)
            assertEquals(lines[1].time, lyricsPosition)
            assertEquals(1, LyricsUtils.findCurrentLineIndex(lines, lyricsPosition))
        }
    }

    @Test
    fun seekingAnAdvancedLineBeforeTrackStartClampsToZero() {
        assertEquals(0L, lyricsSeekPositionForOffset(lines[0].time, 1_500))
        assertEquals(0, LyricsUtils.findCurrentLineIndex(lines, lyricsPositionForOffset(0, 1_500)))
    }
}
