package com.metrolist.shared.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ArtworkColorTest {
    @Test
    fun seedPrefersPopulatedSaturatedArtworkColor() {
        val pixels = List(20) { 0xFFCC3311.toInt() } + List(5) { 0xFF777777.toInt() }

        assertEquals(Color(0xFFCC3311), selectArtworkSeedColor(pixels))
    }

    @Test
    fun brightnessIgnoresTransparentPixels() {
        assertTrue(isArtworkBright(listOf(0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt())))
        assertFalse(isArtworkBright(listOf(0x00FFFFFF, 0xFF101010.toInt())))
    }
}
