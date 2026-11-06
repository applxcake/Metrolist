package com.metrolist.desktop.ui.components

import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FullscreenArtworkSizeTest {
    @Test
    fun artworkUsesTheHeightLeftByControlsAtSmallAndLargeWindows() {
        val cases =
            listOf(
                IntSize(752, 420) to IntSize(140, 140),
                IntSize(432, 356) to IntSize(76, 76),
                IntSize(1232, 672) to IntSize(392, 392),
                IntSize(1872, 1032) to IntSize(752, 752),
                IntSize(3792, 2112) to IntSize(1832, 1832),
            )
        for ((viewport, expected) in cases) {
            assertEquals(expected, fullscreenArtworkSize(viewport.width, viewport.height, 280, 1f))
        }
    }

    @Test
    fun lyricsAndQueuePanesLimitWidthWithoutAnExtraArtworkReduction() {
        assertEquals(IntSize(140, 140), fullscreenArtworkSize(352, 420, 280, 1f))
        assertEquals(IntSize(752, 752), fullscreenArtworkSize(912, 1032, 280, 1f))
        assertEquals(IntSize(432, 432), fullscreenArtworkSize(432, 1032, 280, 1f))
        assertEquals(IntSize(232, 232), fullscreenArtworkSize(432, 672, 440, 1f))
    }

    @Test
    fun videoAspectRatioFitsWithinBothDimensions() {
        val ratio = 16f / 9f
        assertEquals(IntSize(640, 360), fullscreenArtworkSize(640, 1032, 280, ratio))
        val size = fullscreenArtworkSize(1232, 672, 280, ratio)
        assertEquals(392, size.height)
        assertTrue(size.width <= 1232)
        assertEquals(ratio, size.width.toFloat() / size.height, 0.01f)
    }

    @Test
    fun controlsCanScrollWhenTheyExceedTheViewport() {
        assertEquals(IntSize.Zero, fullscreenArtworkSize(752, 300, 340, 1f))
        assertEquals(IntSize.Zero, fullscreenArtworkSize(752, 0, 340, 1f))
    }
}
