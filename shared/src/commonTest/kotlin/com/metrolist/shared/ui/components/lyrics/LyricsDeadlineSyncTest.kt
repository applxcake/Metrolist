package com.metrolist.shared.ui.components.lyrics

import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.WordTimestamp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LyricsDeadlineSyncTest {
    @Test
    fun vocalBoundariesDoNotUseTheScrollLead() {
        val lyrics = listOf(LyricsEntry(1_000, "First", endTime = 4_000), LyricsEntry(4_000, "Second", endTime = 8_000))
        val items = buildLyricsTimelineItems(lyrics.mapIndexed { index, entry -> LyricsListItem.Line(index, entry) }, lyrics)
        for (wordSync in listOf(false, true)) {
            val engine = LyricsSyncEngine(items, 0)
            assertEquals(emptyList(), engine.update(999, true, wordSync).activeLineIndices)
            assertEquals(listOf(0), engine.update(1_000, true, wordSync).activeLineIndices)
            val current = engine.update(3_999, true, wordSync, seekGeneration = 0)
            assertEquals(listOf(0), current.activeLineIndices)
            assertEquals(0, current.primaryLineIndex)
            assertEquals(listOf(1), engine.update(4_000, true, wordSync, seekGeneration = 0).activeLineIndices)
        }
    }

    @Test
    fun overlappingLinesHandOverAtTheNextStart() {
        val lyrics = listOf(LyricsEntry(1_000, "Held note", endTime = 4_200), LyricsEntry(4_000, "Next", endTime = 8_000))
        val items = buildLyricsTimelineItems(lyrics.mapIndexed { index, entry -> LyricsListItem.Line(index, entry) }, lyrics)
        for (wordSync in listOf(false, true)) {
            val engine = LyricsSyncEngine(items, 0)
            assertEquals(listOf(0), engine.update(3_999, true, wordSync).activeLineIndices)
            val next = engine.update(4_000, true, wordSync)
            assertEquals(listOf(1), next.activeLineIndices)
            assertEquals(1, next.primaryLineIndex)
            assertEquals(listOf(1), engine.update(4_199, true, wordSync).activeLineIndices)
        }
    }

    @Test
    fun aFinishedOverlappingLineStopsHighlightingWhileTheNextIsSung() {
        val lyrics =
            listOf(
                LyricsEntry(22_210, "Through every undefended door", endTime = 24_130),
                LyricsEntry(24_050, "You'll know that I was there", endTime = 25_750),
                LyricsEntry(25_750, "You'll see the writing on the wall", endTime = 27_737),
            )
        val items = buildLyricsTimelineItems(lyrics.mapIndexed { index, entry -> LyricsListItem.Line(index, entry) }, lyrics)
        for (wordSync in listOf(false, true)) {
            val engine = LyricsSyncEngine(items, 0)
            assertEquals(listOf(0), engine.update(24_049, true, wordSync).activeLineIndices)
            for (position in listOf(24_050L, 24_100L, 24_600L)) {
                val snapshot = engine.update(position, true, wordSync)
                assertEquals(listOf(1), snapshot.activeLineIndices, "At $position")
                assertEquals(1, snapshot.primaryLineIndex, "At $position")
            }
            assertEquals(listOf(2), engine.update(25_800, true, wordSync).activeLineIndices)
        }
    }

    @Test
    fun backgroundOverlapHandsOverAtTheNextStart() {
        val lyrics =
            listOf(
                LyricsEntry(
                    1_000,
                    "Lead",
                    endTime = 5_000,
                    words =
                        listOf(
                            WordTimestamp("Lead", 1.0, 4.5),
                            WordTimestamp("Echo", 2.0, 5.0, isBackground = true),
                        ),
                ),
                LyricsEntry(
                    4_000,
                    "Next",
                    endTime = 8_000,
                    words =
                        listOf(
                            WordTimestamp("Next", 4.0, 8.0),
                            WordTimestamp("Echo", 4.0, 6.0, isBackground = true),
                        ),
                ),
            )
        val items = buildLyricsTimelineItems(lyrics.mapIndexed { index, entry -> LyricsListItem.Line(index, entry) }, lyrics)
        val engine = LyricsSyncEngine(items, 0)
        assertEquals(listOf(0), engine.update(3_999, true, true).activeLineIndices)
        assertEquals(listOf(1), engine.update(4_001, true, true).activeLineIndices)
    }

    @Test
    fun anInferredGapCannotTruncateAnExplicitWordEnd() {
        val lyrics = listOf(LyricsEntry(1_000, "Held", endTime = 2_000, words = listOf(WordTimestamp("Held", 1.0, 5.0))))
        val items =
            buildLyricsTimelineItems(
                listOf(
                    LyricsListItem.Line(0, lyrics.single()),
                    LyricsListItem.Indicator(2_000 + LYRICS_GAP_START_LAG_MS, 10_000, 0),
                ),
                lyrics,
            )
        assertEquals(5_000L, items.first().endTimeMs)
    }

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
    fun anEarlierLongerLineDoesNotReturnAfterTheFinalLine() {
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
