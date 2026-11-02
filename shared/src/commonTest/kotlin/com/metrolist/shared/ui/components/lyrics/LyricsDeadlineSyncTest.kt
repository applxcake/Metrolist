package com.metrolist.shared.ui.components.lyrics

import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.WordTimestamp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LyricsDeadlineSyncTest {
    @Test
    fun sparseUpdatesPreserveLineLeadsOverlapsAndHolds() {
        for (lyrics in listOf(
            listOf(LyricsEntry(1_000, "First", endTime = 4_000), LyricsEntry(4_000, "Second", endTime = 8_000)),
            listOf(LyricsEntry(1_000, "First", endTime = 4_000), LyricsEntry(4_600, "Second", endTime = 8_000)),
            listOf(LyricsEntry(1_000, "First", endTime = 4_000), LyricsEntry(3_800, "Second", endTime = 8_000)),
            listOf(
                LyricsEntry(1_000, "First", endTime = 6_000),
                LyricsEntry(3_000, "Second", endTime = 5_000),
                LyricsEntry(5_000, "Third", endTime = 8_000),
            ),
            listOf(
                LyricsEntry(
                    1_000,
                    "First",
                    endTime = 6_000,
                    words = listOf(WordTimestamp("First", 1.0, 3.5), WordTimestamp("(Echo)", 3.5, 6.0, isBackground = true)),
                ),
                LyricsEntry(3_000, "Second", endTime = 8_000),
            ),
        )) {
            val processed = lyrics.mapIndexed { index, entry -> LyricsListItem.Line(index, entry) }
            assertMatchesFrequentUpdates(lyrics, processed)
        }
    }

    @Test
    fun finalOverlappingGroupHoldsUntilItsLatestEndPlus800ms() {
        val lyrics = listOf(LyricsEntry(1_000, "First", endTime = 10_000), LyricsEntry(3_000, "Last", endTime = 5_000))
        val processed = lyrics.mapIndexed { index, entry -> LyricsListItem.Line(index, entry) }
        assertMatchesFrequentUpdates(lyrics, processed)
    }

    @Test
    fun sparseUpdatesPreserveIntroAndInstrumentalGaps() {
        val lyrics = listOf(LyricsEntry(8_000, "First", endTime = 10_000), LyricsEntry(18_000, "Second", endTime = 21_000))
        val processed =
            listOf(
                LyricsListItem.Indicator(0, 8_000 - LYRICS_GAP_END_LEAD_MS, -1),
                LyricsListItem.Line(0, lyrics[0]),
                LyricsListItem.Indicator(10_000 + LYRICS_GAP_START_LAG_MS, 18_000 - LYRICS_GAP_END_LEAD_MS, 0),
                LyricsListItem.Line(1, lyrics[1]),
            )
        assertMatchesFrequentUpdates(lyrics, processed)
    }

    @Test
    fun actualSeeksStillResetSparseSyncEvenAtTheSamePosition() {
        val lyrics = listOf(LyricsEntry(1_000, "First", endTime = 4_000), LyricsEntry(4_000, "Second", endTime = 8_000))
        val items = buildLyricsTimelineItems(lyrics.mapIndexed { index, entry -> LyricsListItem.Line(index, entry) }, lyrics)
        val engine = LyricsSyncEngine(items, 0)
        assertFalse(engine.update(0, true, false, seekGeneration = 0).isSeek)
        assertFalse(engine.update(3_500, true, false, seekGeneration = 0).isSeek)
        val seek = engine.update(1_500, true, false, seekGeneration = 1)
        assertTrue(seek.isSeek)
        assertEquals(listOf(0), seek.activeLineIndices)
        assertTrue(engine.update(1_500, true, false, seekGeneration = 2).isSeek)
    }

    private fun assertMatchesFrequentUpdates(
        lyrics: List<LyricsEntry>,
        processed: List<LyricsListItem>,
    ) {
        val items = buildLyricsTimelineItems(processed, lyrics)
        val firstLine = processed.indexOfFirst { it is LyricsListItem.Line }
        val frequent = LyricsSyncEngine(items, firstLine)
        val sparse = LyricsSyncEngine(items, firstLine)
        val deadlines = buildLineLyricsDeadlines(items, lyrics)
        var actual = sparse.update(0, true, false, seekGeneration = 0)
        val finalPosition = items.maxOf { it.endTimeMs } + 2_000
        for (position in 0L..finalPosition) {
            val expected = frequent.update(position, true, false)
            if (position in deadlines) actual = sparse.update(position, true, false, seekGeneration = 0)
            assertEquals(expected, actual, "At $position for $lyrics")
        }
    }
}
