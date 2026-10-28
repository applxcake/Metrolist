package com.metrolist.android.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.ktx.toHct
import org.junit.Assert.assertEquals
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

    @Test
    fun noStyleTintsSurfacesMoreThanTonalSpot() {
        val seed = Color(0xFFE07060)
        for (dark in listOf(false, true)) {
            val tonalSpot = artworkColorScheme(seed, dark, PaletteStyle.TonalSpot, 0f)
            // ColorScheme has no equals; its toString lists every role.
            assertEquals(
                dynamicColorScheme(
                    seedColor = seed,
                    isDark = dark,
                    style = PaletteStyle.TonalSpot,
                    specVersion = ColorSpec.SpecVersion.SPEC_2025,
                ).toString(),
                tonalSpot.toString(),
            )
            for (style in PaletteStyle.entries) {
                val scheme = artworkColorScheme(seed, dark, style, 0f)
                val untouched =
                    dynamicColorScheme(seedColor = seed, isDark = dark, style = style, specVersion = ColorSpec.SpecVersion.SPEC_2025)
                assertEquals(untouched.primary, scheme.primary)
                assertEquals(untouched.tertiaryContainer, scheme.tertiaryContainer)
                assertTrue(
                    "$style dark=$dark",
                    scheme.surfaceContainer.toHct().chroma <= tonalSpot.surfaceContainer.toHct().chroma + 0.5 &&
                        scheme.surfaceVariant.toHct().chroma <= tonalSpot.surfaceVariant.toHct().chroma + 0.5,
                )
            }
        }
    }

    @Test
    fun wallpaperStylesKeepSystemSurfacesAndGeneratedAccents() {
        val wallpaperSeed = Color(0xFFE07060)
        for (dark in listOf(false, true)) {
            val system =
                dynamicColorScheme(
                    seedColor = Color(0xFF204A87),
                    isDark = dark,
                    style = PaletteStyle.TonalSpot,
                    specVersion = ColorSpec.SpecVersion.SPEC_2025,
                )
            for (style in PaletteStyle.entries.filter { it != PaletteStyle.TonalSpot }) {
                val result = wallpaperColorScheme(wallpaperSeed, dark, style, 0f, system)
                val styled = artworkColorScheme(wallpaperSeed, dark, style, 0f)
                assertEquals(system.background, result.background)
                assertEquals(system.surface, result.surface)
                assertEquals(system.surfaceContainer, result.surfaceContainer)
                assertEquals(system.surfaceContainerHighest, result.surfaceContainerHighest)
                assertEquals(system.surfaceVariant, result.surfaceVariant)
                assertEquals(system.onSurface, result.onSurface)
                assertEquals(system.outline, result.outline)
                assertEquals(styled.primary, result.primary)
                assertEquals(styled.tertiaryContainer, result.tertiaryContainer)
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
