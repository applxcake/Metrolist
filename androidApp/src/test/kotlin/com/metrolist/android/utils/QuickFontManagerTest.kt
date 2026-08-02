package com.metrolist.android.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickFontManagerTest {
    @Test
    fun registryContainsSupportedFontsAndLegacyGoogleSansNames() {
        assertEquals(
            listOf("google_sans", "lato", "roboto", "comic_neue"),
            QuickFontManager.fonts.map { it.id },
        )
        assertEquals(com.metrolist.android.R.string.app_font_google_sans, QuickFontManager.find("google_sans")?.labelRes)
        assertEquals("GoogleSans-Regular.ttf", QuickFontManager.find("google_sans")?.regularFileName)
        assertEquals("GoogleSans-Bold.ttf", QuickFontManager.find("google_sans")?.boldFileName)
        assertTrue(QuickFontManager.isSupportedId("comic_neue"))
    }

    @Test
    fun unknownIdIsNotSupported() {
        assertNull(QuickFontManager.find("google-sans"))
        assertTrue(!QuickFontManager.isSupportedId("unknown"))
    }

    @Test
    fun registryUsesPinnedTrustedTrueTypeAssets() {
        QuickFontManager.fonts.forEach { font ->
            assertTrue(font.regularUrl.startsWith("https://fonts.gstatic.com/"))
            assertTrue(font.regularUrl.endsWith(".ttf"))
            assertTrue(font.boldUrl.startsWith("https://fonts.gstatic.com/"))
            assertTrue(font.boldUrl.endsWith(".ttf"))
        }
    }
}
