package com.metrolist.shared.ui.components

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaylistCollageDetectionTest {
    @Test
    fun recognizesSpotifyMosaicUrls() {
        assertTrue(isKnownGeneratedCollageUrl("https://mosaic.scdn.co/640/playlist.jpg"))
    }

    @Test
    fun detectsFourQuadrantPlaylistCollages() {
        val colors = intArrayOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF0000.toInt(), 0xFF0000FF.toInt())

        assertTrue(
            isFourTileCollage(64, 64) { x, y ->
                colors[(if (y >= 32) 2 else 0) + if (x >= 32) 1 else 0]
            },
        )
    }

    @Test
    fun keepsContinuousPhotosAsPlaylistCovers() {
        assertFalse(
            isFourTileCollage(64, 64) { x, y ->
                val red = x * 255 / 63
                val green = y * 255 / 63
                (0xFF shl 24) or (red shl 16) or (green shl 8) or 0x20
            },
        )
    }
}
