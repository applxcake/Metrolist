package com.metrolist.desktop.ui.theme

import androidx.compose.ui.graphics.Color
import com.metrolist.shared.ui.theme.DefaultThemeColor
import kotlin.test.Test
import kotlin.test.assertEquals

class ThemeColorPolicyTest {
    @Test
    fun disablingMaterialYouUsesSavedColorRegardlessOfArtworkSwitch() {
        for (artworkEnabled in listOf(false, true)) {
            assertEquals(
                Color(0xFF336699),
                resolveDesktopThemeSeedColor(
                    materialYouEnabled = false,
                    songArtworkColorsEnabled = artworkEnabled,
                    selectedThemeColor = 0xFF336699,
                    artworkSeedColor = Color.Red,
                ),
            )
        }
    }

    @Test
    fun artworkSwitchRestoresSavedColorAndCanReturnToTheCurrentArtwork() {
        fun seed(artworkEnabled: Boolean) =
            resolveDesktopThemeSeedColor(
                materialYouEnabled = true,
                songArtworkColorsEnabled = artworkEnabled,
                selectedThemeColor = 0xFF336699,
                artworkSeedColor = Color.Red,
            )

        assertEquals(Color.Red, seed(true))
        assertEquals(Color(0xFF336699), seed(false))
        assertEquals(Color.Red, seed(true))
    }

    @Test
    fun staticSeedSupportsLegacyArgbAndAnUnsetPreference() {
        assertEquals(
            Color(0xFF336699),
            resolveDesktopThemeSeedColor(
                materialYouEnabled = true,
                songArtworkColorsEnabled = false,
                selectedThemeColor = -13_408_615L,
                artworkSeedColor = Color.Red,
            ),
        )
        assertEquals(
            DefaultThemeColor,
            resolveDesktopThemeSeedColor(
                materialYouEnabled = true,
                songArtworkColorsEnabled = false,
                selectedThemeColor = 0L,
                artworkSeedColor = Color.Red,
            ),
        )
    }
}
