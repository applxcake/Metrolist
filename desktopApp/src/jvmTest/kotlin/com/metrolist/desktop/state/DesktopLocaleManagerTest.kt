package com.metrolist.desktop.state

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopLocaleManagerTest {
    @Test
    fun normalizesLegacyAndBcp47Values() {
        assertEquals(DesktopLocaleManager.SYSTEM, DesktopLocaleManager.normalize("SYSTEM_DEFAULT"))
        assertEquals(DesktopLocaleManager.SYSTEM, DesktopLocaleManager.normalize("system"))
        assertEquals("pt-BR", DesktopLocaleManager.normalize("pt_BR"))
    }

    @Test
    fun exposesOnlyBundledLanguagesAndSystem() {
        val tags = DesktopLocaleManager.languages().map(DesktopLanguage::tag)
        assertTrue(tags.first() == DesktopLocaleManager.SYSTEM, "First entry must be SYSTEM")
        assertTrue(Locale.ENGLISH.toLanguageTag() in tags, "Base resources must always be bundled")
        val allTags = DesktopLocaleManager.languages()
        assertTrue(allTags.first().isSystem, "First entry must be the system default")
        assertEquals(null, allTags.first().displayName)
    }

    @Test
    fun regionalAndUnsupportedSelectionsResolveToBundledOrSystemTags() {
        assertEquals("de", DesktopLocaleManager.selectionTag("de-DE"))
        assertEquals(DesktopLocaleManager.SYSTEM, DesktopLocaleManager.selectionTag("zz-ZZ"))
        assertTrue(DesktopLocaleManager.isBundled("de-DE"))
    }
}
