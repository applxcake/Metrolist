package com.metrolist.android.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeColorPolicyTest {
    @Test
    fun customColorOverridesSystemPaletteOnlyWhenArtworkColorsAreOff() {
        val custom = resolveThemeColorPolicy(true, false, true, true)
        assertFalse(custom.useSystemDynamicColors)
        assertFalse(custom.useSongArtworkColors)
        assertTrue(resolveThemeColorPolicy(true, false, true, false).useSystemDynamicColors)
        val artwork = resolveThemeColorPolicy(true, true, true, true)
        assertTrue(artwork.useSongArtworkColors)
        assertFalse(artwork.useSystemDynamicColors)
        assertFalse(resolveThemeColorPolicy(true, false, false, false).useSystemDynamicColors)
        assertFalse(resolveThemeColorPolicy(false, false, true, false).useSystemDynamicColors)
    }
}
