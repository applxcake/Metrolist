package com.metrolist.desktop.state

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
    fun convertsAndroidResourceQualifiersToLanguageTags() {
        assertEquals("pt-BR", DesktopLocaleManager.languageTagFromValuesDirectory("values-pt-rBR"))
        assertEquals("sr-Latn", DesktopLocaleManager.languageTagFromValuesDirectory("values-b+sr+Latn"))
        assertEquals("de", DesktopLocaleManager.languageTagFromValuesDirectory("values-de"))
    }

    @Test
    fun discoversLanguagesFromSharedResources() {
        val bundledLanguages = DesktopLocaleManager.languages().filterNot(DesktopLanguage::isSystem)

        assertTrue(bundledLanguages.isNotEmpty())
        assertTrue(bundledLanguages.any { '-' in it.tag })
    }
}
