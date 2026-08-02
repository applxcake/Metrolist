package com.metrolist.android.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeColorPolicyTest {
    @Test
    fun songArtworkOverridesSystemColors() {
        assertEquals(
            ThemeColorPolicy(useSystemDynamicColors = false, useSongArtworkColors = true),
            resolveThemeColorPolicy(
                materialYouEnabled = true,
                songArtworkColorsEnabled = true,
                supportsSystemDynamicColors = true,
            ),
        )
    }

    @Test
    fun systemColorsAreFallbackWhenArtworkColorsAreDisabled() {
        assertEquals(
            ThemeColorPolicy(useSystemDynamicColors = true, useSongArtworkColors = false),
            resolveThemeColorPolicy(
                materialYouEnabled = true,
                songArtworkColorsEnabled = false,
                supportsSystemDynamicColors = true,
            ),
        )
    }

    @Test
    fun disablingMaterialYouUsesStaticColors() {
        assertEquals(
            ThemeColorPolicy(useSystemDynamicColors = false, useSongArtworkColors = false),
            resolveThemeColorPolicy(
                materialYouEnabled = false,
                songArtworkColorsEnabled = true,
                supportsSystemDynamicColors = true,
            ),
        )
    }
}
