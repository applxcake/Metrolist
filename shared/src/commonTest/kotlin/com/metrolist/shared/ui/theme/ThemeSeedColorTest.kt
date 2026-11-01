package com.metrolist.shared.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ThemeSeedColorTest {
    @Test
    fun legacySignedArgbSeedKeepsItsRgbValue() {
        assertEquals(Color(0xFF336699.toInt()), parseThemeSeedColor(-13_408_615L))
    }

    @Test
    fun malformedSeedValuesRemainFinite() {
        listOf(Long.MIN_VALUE, Long.MAX_VALUE).forEach { value ->
            val color = parseThemeSeedColor(value)
            assertFalse(color.red.isNaN())
            assertFalse(color.green.isNaN())
            assertFalse(color.blue.isNaN())
        }
    }

    @Test
    fun disablingMaterialYouAlwaysUsesTheSavedPalette() {
        for (artworkEnabled in listOf(false, true)) {
            assertEquals(Color(0xFF336699), resolveThemeSeedColor(false, artworkEnabled, 0xFF336699, Color.Red))
        }
        assertEquals(DefaultThemeColor, resolveThemeSeedColor(false, false, 0L, Color.Red))
    }

    @Test
    fun materialYouUsesArtworkThenTheDefaultSeedInsteadOfTheSavedPalette() {
        assertEquals(Color.Red, resolveThemeSeedColor(true, true, 0xFF336699, Color.Red))
        assertEquals(DefaultThemeColor, resolveThemeSeedColor(true, true, 0xFF336699, null))
        assertEquals(DefaultThemeColor, resolveThemeSeedColor(true, false, 0xFF336699, Color.Red))
    }
}
