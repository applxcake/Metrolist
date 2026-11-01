package com.metrolist.shared.ui.components.lyrics

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import com.metrolist.shared.model.LyricsEntry
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LyricsImageTest {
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
