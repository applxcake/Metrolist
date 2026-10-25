package com.metrolist.android.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.materialkolor.PaletteStyle
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkColorSchemeTest {
    @Test
    fun artworkRolesRespectMediumAndHighContrastInBothThemes() {
        for (dark in listOf(false, true)) {
            for (style in listOf(PaletteStyle.TonalSpot, PaletteStyle.Vibrant)) {
                val standard = artworkColorScheme(Color(0xFF198577), dark, style, 0f)
                for (contrast in listOf(0.5f, 1f)) {
                    val accessible = artworkColorScheme(Color(0xFF198577), dark, style, contrast)
                    assertNotEquals(
                        listOf(standard.primary, standard.onPrimary, standard.primaryContainer, standard.onPrimaryContainer),
                        listOf(accessible.primary, accessible.onPrimary, accessible.primaryContainer, accessible.onPrimaryContainer),
                    )
                    assertTrue(
                        contrastRatio(accessible.primary, accessible.onPrimary) >= contrastRatio(standard.primary, standard.onPrimary),
                    )
                    assertTrue(contrastRatio(accessible.surface, accessible.onSurface) >= 4.5f)
                }
            }
        }
    }

    private fun contrastRatio(
        first: Color,
        second: Color,
    ): Float {
        val a = first.luminance()
        val b = second.luminance()
        return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    }
}
