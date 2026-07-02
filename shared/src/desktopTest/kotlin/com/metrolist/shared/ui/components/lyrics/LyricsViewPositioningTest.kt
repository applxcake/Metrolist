package com.metrolist.shared.ui.components.lyrics

import com.metrolist.shared.model.LyricsEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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

    @Test
    fun activeRetimedLineLookupStopsBeforeInactiveHistory() {
        val retimed = listOf(
            RetimedEntry(LyricsEntry(time = 1_000L, text = "first"), 2_000L, 2_000L),
            RetimedEntry(LyricsEntry(time = 3_000L, text = "second"), 4_000L, 4_000L),
            RetimedEntry(LyricsEntry(time = 5_000L, text = "third"), 8_000L, 8_000L),
        )

        val active = findActiveRetimedLineIndices(
            retimedLyrics = retimed,
            adjustedEndMaxByIndex = buildAdjustedEndMaxByIndex(retimed),
            positionMs = 6_000L,
        )

        assertEquals(listOf(2), active)
    }

    @Test
    fun activeRetimedLineLookupKeepsOverlappingLines() {
        val retimed = listOf(
            RetimedEntry(LyricsEntry(time = 1_000L, text = "first"), 6_000L, 6_000L),
            RetimedEntry(LyricsEntry(time = 2_000L, text = "second"), 6_000L, 6_000L),
            RetimedEntry(LyricsEntry(time = 7_000L, text = "third"), 8_000L, 8_000L),
        )

        val active = findActiveRetimedLineIndices(
            retimedLyrics = retimed,
            adjustedEndMaxByIndex = buildAdjustedEndMaxByIndex(retimed),
            positionMs = 3_000L,
        )

        assertEquals(listOf(0, 1), active)
    }

    @Test
    fun renderWindowClampsAroundAnchor() {
        assertEquals(0..18, calculateRenderedLyricsItemIndices(40, 0, 12, 18))
        assertEquals(8..38, calculateRenderedLyricsItemIndices(40, 20, 12, 18))
        assertEquals(27..39, calculateRenderedLyricsItemIndices(40, 39, 12, 18))
    }

    @Test
    fun renderWindowIsEmptyWithoutItems() {
        assertTrue(calculateRenderedLyricsItemIndices(0, 0, 12, 18).isEmpty())
    }

    @Test
    fun viewportAnchorUsesMeasuredItemCenters() {
        val anchor = calculateLyricsViewportAnchorIndex(
            itemCount = 3,
            itemTopOffsets = mapOf(0 to 0f, 1 to 60f, 2 to 220f),
            itemHeights = mapOf(0 to 40, 1 to 140, 2 to 40),
            viewportCenterY = 145f,
            fallbackHeightPx = 80f,
        )

        assertEquals(1, anchor)
    }

    @Test
    fun viewportAnchorFallsBackForUnmeasuredItems() {
        val anchor = calculateLyricsViewportAnchorIndex(
            itemCount = 4,
            itemTopOffsets = mapOf(0 to 0f, 1 to 80f, 2 to 160f, 3 to 240f),
            itemHeights = emptyMap(),
            viewportCenterY = 205f,
            fallbackHeightPx = 80f,
        )

        assertEquals(2, anchor)
    }
}
