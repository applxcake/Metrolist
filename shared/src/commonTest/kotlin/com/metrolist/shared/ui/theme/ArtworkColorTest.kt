package com.metrolist.shared.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ArtworkColorTest {
    @Test
    fun seedUsesTheSameGridForDifferentDecodeSizes() {
        fun seed(size: Int) =
            selectArtworkSeedColor(size, size) { x, _ ->
                when {
                    x < size / 2 -> 0xFFCC3311.toInt()
                    x < size * 3 / 4 -> 0xFF777777.toInt()
                    else -> 0x0000FF00
                }
            }

        assertEquals(Color(0xFFCC3311), seed(128))
        assertEquals(seed(128), seed(256))
    }

    @Test
    fun seedSkipsTransparencyAndUsesMaterialFallbackForUnscorableArt() {
        assertEquals(ArtworkFallbackSeedColor, selectArtworkSeedColor(1, 1) { _, _ -> 0x00FF0000 })
        assertEquals(ArtworkFallbackSeedColor, selectArtworkSeedColor(2, 2) { _, _ -> 0xFFFFFFFF.toInt() })
        assertEquals(ArtworkFallbackSeedColor, selectArtworkSeedColor(2, 2) { _, _ -> 0xFF000000.toInt() })
        assertEquals(
            Color(0xFFCC3311),
            selectArtworkSeedColor(2, 1) { x, _ ->
                if (x == 0) 0x00FFFFFF else 0xFFCC3311.toInt()
            },
        )
    }

    @Test
    fun brightnessIgnoresTransparentPixels() {
        assertTrue(isArtworkBright(listOf(0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt())))
        assertFalse(isArtworkBright(listOf(0x00FFFFFF, 0xFF101010.toInt())))
    }
}
