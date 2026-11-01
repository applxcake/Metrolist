package com.metrolist.shared.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.ktx.toHct
import com.materialkolor.scheme.SchemeExpressive
import com.materialkolor.scheme.SchemeFruitSalad
import com.materialkolor.scheme.SchemeMonochrome
import com.materialkolor.scheme.SchemeNeutral
import com.materialkolor.scheme.SchemeRainbow
import com.materialkolor.scheme.SchemeTonalSpot
import com.materialkolor.scheme.SchemeVibrant
import com.materialkolor.toColorScheme
import com.metrolist.shared.settings.ThemePaletteStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ThemeColorSchemeTest {
    @Test
    fun everyStyleKeepsAllMaterialColorUtilitiesRoles() {
        for (seed in listOf(Color(0xFF765A00), Color(0xFFE07060), Color(0xFF198577), Color(0xFF6750A4), Color.Gray)) {
            for (dark in listOf(false, true)) {
                for (contrast in listOf(-1.0, 0.0, 0.5, 1.0)) {
                    for (style in ThemePaletteStyle.entries) {
                        val hct = seed.toHct()
                        val spec = ColorSpec.SpecVersion.SPEC_2025
                        val expected =
                            when (style) {
                                ThemePaletteStyle.TONAL_SPOT -> SchemeTonalSpot(hct, dark, contrast, spec)
                                ThemePaletteStyle.VIBRANT -> SchemeVibrant(hct, dark, contrast, spec)
                                ThemePaletteStyle.EXPRESSIVE -> SchemeExpressive(hct, dark, contrast, spec)
                                ThemePaletteStyle.RAINBOW -> SchemeRainbow(hct, dark, contrast, spec)
                                ThemePaletteStyle.FRUIT_SALAD -> SchemeFruitSalad(hct, dark, contrast, spec)
                                ThemePaletteStyle.MONOCHROME -> SchemeMonochrome(hct, dark, contrast, spec)
                                ThemePaletteStyle.NEUTRAL -> SchemeNeutral(hct, dark, contrast, spec)
                            }.toColorScheme()
                        val actual = themeColorScheme(seed, dark, style, contrast)
                        // ColorScheme has no value equality; toString includes every color role.
                        assertEquals(expected.toString(), actual.toString(), "$seed $style dark=$dark contrast=$contrast")
                    }
                }
            }
        }
    }

    @Test
    fun artworkRolesRespectMediumAndHighContrastInBothThemes() {
        for (dark in listOf(false, true)) {
            for (style in listOf(ThemePaletteStyle.TONAL_SPOT, ThemePaletteStyle.VIBRANT)) {
                val standard = themeColorScheme(Color(0xFF198577), dark, style, 0.0)
                for (contrast in listOf(0.5, 1.0)) {
                    val accessible = themeColorScheme(Color(0xFF198577), dark, style, contrast)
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
