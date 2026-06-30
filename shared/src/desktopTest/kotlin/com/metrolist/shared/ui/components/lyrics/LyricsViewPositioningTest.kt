package com.metrolist.shared.ui.components.lyrics

import com.metrolist.shared.model.LyricsEntry
import kotlin.test.Test
import kotlin.test.assertEquals

class LyricsViewPositioningTest {
    @Test
    fun firstLineCanBeCenteredOnViewportAnchor() {
        val items = listOf(
            LyricsListItem.Line(0, LyricsEntry(time = 1_000L, text = "first")),
            LyricsListItem.Line(1, LyricsEntry(time = 2_000L, text = "second")),
        )

        val offset = calculateLyricsTargetViewportOffset(
            processedItems = items,
            itemTopOffsets = mapOf(0 to 0f, 1 to 100f),
            itemHeights = mapOf(0 to 80, 1 to 120),
            activeListIndex = 0,
            focusedLineIndices = setOf(0),
            anchorY = 500f,
            fallbackHeightPx = 80f,
        )

        assertEquals(460f, offset)
    }

    @Test
    fun openingGapTargetsFirstLyricLine() {
        val items = listOf(
            LyricsListItem.Indicator(gapStartMs = 0L, gapEndMs = 5_000L, afterLineIndex = -1),
            LyricsListItem.Line(0, LyricsEntry(time = 5_000L, text = "first")),
            LyricsListItem.Line(1, LyricsEntry(time = 10_000L, text = "second")),
        )

        val index = calculateLyricsPlaybackListIndex(
            processedItems = items,
            predictiveLineIndex = 0,
            currentPosition = 2_000L,
            shouldFollowPlayback = true,
        )

        assertEquals(1, index)
    }

    @Test
    fun laterGapCanStillTargetGapIndicator() {
        val items = listOf(
            LyricsListItem.Line(0, LyricsEntry(time = 5_000L, text = "first")),
            LyricsListItem.Indicator(gapStartMs = 7_000L, gapEndMs = 10_000L, afterLineIndex = 0),
            LyricsListItem.Line(1, LyricsEntry(time = 10_000L, text = "second")),
        )

        val index = calculateLyricsPlaybackListIndex(
            processedItems = items,
            predictiveLineIndex = 1,
            currentPosition = 8_000L,
            shouldFollowPlayback = true,
        )

        assertEquals(1, index)
    }

    @Test
    fun activeLineIsCenteredOnViewportAnchor() {
        val items = listOf(
            LyricsListItem.Line(0, LyricsEntry(time = 1_000L, text = "first")),
            LyricsListItem.Line(1, LyricsEntry(time = 2_000L, text = "second")),
        )

        val offset = calculateLyricsTargetViewportOffset(
            processedItems = items,
            itemTopOffsets = mapOf(0 to 0f, 1 to 100f),
            itemHeights = mapOf(0 to 80, 1 to 120),
            activeListIndex = 1,
            focusedLineIndices = emptySet(),
            anchorY = 500f,
            fallbackHeightPx = 80f,
        )

        assertEquals(340f, offset)
    }

    @Test
    fun multipleFocusedLinesAreCenteredAsOneBlock() {
        val items = listOf(
            LyricsListItem.Line(0, LyricsEntry(time = 1_000L, text = "first")),
            LyricsListItem.Line(1, LyricsEntry(time = 2_000L, text = "second")),
        )

        val offset = calculateLyricsTargetViewportOffset(
            processedItems = items,
            itemTopOffsets = mapOf(0 to 0f, 1 to 100f),
            itemHeights = mapOf(0 to 80, 1 to 120),
            activeListIndex = 1,
            focusedLineIndices = setOf(0, 1),
            anchorY = 500f,
            fallbackHeightPx = 80f,
        )

        assertEquals(390f, offset)
    }

    @Test
    fun focusedBlockCenterReportsBeforeViewportAnchor() {
        val items = listOf(
            LyricsListItem.Line(0, LyricsEntry(time = 1_000L, text = "first")),
            LyricsListItem.Line(1, LyricsEntry(time = 2_000L, text = "second")),
        )

        val center = calculateLyricsTargetBlockCenter(
            processedItems = items,
            itemTopOffsets = mapOf(0 to 0f, 1 to 100f),
            itemHeights = mapOf(0 to 80, 1 to 120),
            activeListIndex = 0,
            focusedLineIndices = setOf(0),
            fallbackHeightPx = 80f,
        )

        assertEquals(40f, center)
    }

    @Test
    fun focusedBlockCenterReportsAfterViewportAnchor() {
        val items = listOf(
            LyricsListItem.Line(0, LyricsEntry(time = 1_000L, text = "first")),
            LyricsListItem.Line(1, LyricsEntry(time = 2_000L, text = "second")),
        )

        val center = calculateLyricsTargetBlockCenter(
            processedItems = items,
            itemTopOffsets = mapOf(0 to 0f, 1 to 100f),
            itemHeights = mapOf(0 to 80, 1 to 120),
            activeListIndex = 1,
            focusedLineIndices = setOf(1),
            fallbackHeightPx = 80f,
        )

        assertEquals(160f, center)
    }
}
