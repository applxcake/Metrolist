package com.metrolist.shared.ui.components.lyrics

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import com.metrolist.shared.model.LyricsEntry
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LyricsImageTest {
    @Test
    fun longPressAddsOnceAndLimitFeedbackClearsAfterDeselectionOrCancel() {
        val selection = LyricsSelectionState()
        selection.select(3)
        selection.select(3)
        assertEquals(setOf(3), selection.selectedIndices)
        assertTrue(selection.isActive)
        listOf(0, 1, 2, 4, 5).forEach(selection::select)
        assertEquals(setOf(0, 1, 2, 3, 4), selection.selectedIndices)
        assertTrue(selection.limitReached)
        selection.toggle(3)
        assertFalse(selection.limitReached)
        selection.select(5)
        assertTrue(5 in selection.selectedIndices)
        selection.clear()
        assertFalse(selection.isActive)
        assertFalse(selection.limitReached)
        selection.select(1)
        selection.toggle(1)
        assertFalse(selection.isActive)
    }

    @Test
    fun contentScaleReservesSpaceBetweenHeaderLyricsAndFooterAcrossSliderRange() {
        val normal = lyricsImageLayout(1f)
        assertEquals(284f, normal.lyricsWidth)
        assertEquals(146f, normal.lyricsHeight)
        for (step in 60..135) {
            val layout = lyricsImageLayout(step / 100f)
            assertTrue(layout.lyricsWidth > 0 && layout.lyricsHeight > 0)
            assertTrue(layout.padding + layout.artworkSize < layout.lyricsTop)
            assertTrue(layout.lyricsTop + layout.lyricsHeight < layout.footerTop)
            assertTrue(layout.footerTop + 44f * layout.contentScale <= 340f - layout.padding + 0.001f)
        }
        assertEquals(lyricsImageLayout(0.6f), lyricsImageLayout(-1f))
        assertEquals(lyricsImageLayout(1.35f), lyricsImageLayout(3f))
    }

    @Test
    fun textScaleGrowsShortLyricsAndShrinksWhenThereIsNoRoom() {
        val automatic = fitLyricsImageText(300f, 1f) { it * 3f }
        val smaller = fitLyricsImageText(300f, 0.5f) { it * 3f }
        val larger = fitLyricsImageText(300f, 2f) { it * 3f }
        assertEquals(50f, automatic.fontSize, 0.01f)
        assertEquals(25f, smaller.fontSize, 0.01f)
        assertEquals(100f, larger.fontSize, 0.01f)
        for (content in listOf(0.6f, 1f, 1.35f)) {
            val available = lyricsImageLayout(content).lyricsHeight
            for (textScale in listOf(0.5f, 1f, 2f)) {
                // Simulate line wrapping with discontinuous increases in measured height.
                fun height(size: Float) = ceil(size / 5f) * size * 1.2f
                val fit = fitLyricsImageText(available, textScale, ::height)
                assertTrue(height(fit.fontSize) * fit.drawScale <= available + 0.001f)
            }
        }
    }

    @Test
    fun extremeTextStillFitsEvenAtMinimumFontSize() {
        val fit = fitLyricsImageText(100f, 2f) { 1000f + it * 100f }
        assertTrue(fit.fontSize > 0 && fit.drawScale > 0 && fit.drawScale < 1)
        assertTrue((1000f + fit.fontSize * 100f) * fit.drawScale <= 100.001f)
    }

    @Test
    fun selectionLimitsLinesButAllowsDeselectionAndPreservesSongOrder() {
        var selected = emptySet<Int>()
        listOf(5, 3, 1, 4, 2, 6).forEach { selected = toggleLyricsShareLine(selected, it) }
        assertEquals(setOf(1, 2, 3, 4, 5), selected)
        selected = toggleLyricsShareLine(selected, 3)
        selected = toggleLyricsShareLine(selected, 6)
        val lines = (0..6).map { LyricsEntry(it.toLong(), "Line $it") }
        assertEquals("Line 1\nLine 2\nLine 4\nLine 5\nLine 6", selectedLyricsText(lines, selected))
        assertEquals("", selectedLyricsText(lines, emptySet()))
    }

    @Test
    fun sharingKeepsDuplicateLinesAndUnicodeWithoutTimingOrTranslation() {
        val lines =
            listOf(
                LyricsEntry(0, ""),
                LyricsEntry(10, "再见 🌙", translatedText = "Goodbye"),
                LyricsEntry(20, "再见 🌙"),
                LyricsEntry(30, "   "),
            )
        assertEquals("再见 🌙\n再见 🌙", selectedLyricsText(lines, setOf(3, 2, 1, 0, 100)))
    }

    @Test
    fun paletteIgnoresTransparentAndNeutralColorsAndRanksPopulation() {
        val red = 0xFFFF0000.toInt()
        val blue = 0xFF0000FF.toInt()
        val pixels = IntArray(100) { red } + IntArray(10) { blue } + intArrayOf(0x00FF00FF, -1, 0xFF000000.toInt())
        val colors = lyricsArtworkPalette(pixels)
        assertEquals(Color(red), colors.first())
        assertTrue(Color(blue) in colors)
        assertTrue(Color.White !in colors && Color.Black !in colors)
        assertTrue(lyricsArtworkPalette(intArrayOf(0, -1, 0xFF000000.toInt())).isEmpty())
    }

    @Test
    fun blurPreservesUniformColorAndAveragesNeighborsAtClampedEdges() {
        val red = 0xFFFF0000.toInt()
        val blue = 0xFF0000FF.toInt()
        assertContentEquals(IntArray(6) { red }, blurLyricsArtwork(IntArray(6) { red }, 3, 2, 3))
        assertContentEquals(intArrayOf(0xFFAA0055.toInt(), 0xFF5500AA.toInt()), blurLyricsArtwork(intArrayOf(red, blue), 2, 1, 1))
        assertContentEquals(intArrayOf(red, blue), blurLyricsArtwork(intArrayOf(red, blue), 1, 2, 0))
        assertFailsWith<IllegalArgumentException> { blurLyricsArtwork(intArrayOf(red), 0, 1, 1) }
    }

    @Test
    fun shareStyleRoundTripsAndFallsBackOnInvalidStoredData() {
        val style =
            LyricsImageStyle(
                background = LyricsImageBackground.GRADIENT,
                backgroundColor = Color(0xFF123456),
                textColor = Color.Black,
                secondaryColor = Color.Black.copy(alpha = 0.7f),
                alignment = TextAlign.Left,
                textScale = 1.4f,
                contentScale = 0.8f,
            )
        val restored = decodeLyricsImageStyle(style.encodeForStorage(), TextAlign.Right)
        assertEquals(LyricsImageBackground.GRADIENT, restored.background)
        assertEquals(Color(0xFF123456), restored.backgroundColor)
        assertEquals(1.4f, restored.textScale)
        assertEquals(0.8f, restored.contentScale)
        assertEquals(TextAlign.Right, restored.alignment)
        assertEquals(LyricsImageStyle(alignment = TextAlign.Center), decodeLyricsImageStyle("", TextAlign.Center))
        assertEquals(LyricsImageStyle(alignment = TextAlign.Center), decodeLyricsImageStyle("{\"background\":\"NOPE\"}", TextAlign.Center))
        val outOfRange = style.copy(textScale = 9f, contentScale = 0.1f).encodeForStorage()
        assertEquals(2f, decodeLyricsImageStyle(outOfRange, TextAlign.Center).textScale)
        assertEquals(0.6f, decodeLyricsImageStyle(outOfRange, TextAlign.Center).contentScale)
    }
}
