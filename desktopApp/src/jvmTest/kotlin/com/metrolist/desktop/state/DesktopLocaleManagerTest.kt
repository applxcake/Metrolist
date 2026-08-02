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
    fun exposesOnlyBundledLanguagesAndSystem() {
        val tags = DesktopLocaleManager.languages().map(DesktopLanguage::tag)
        assertEquals(listOf("SYSTEM", "en", "de", "es"), tags)
        assertTrue(DesktopLocaleManager.displayName("fr").contains("fallback"))
        assertTrue(DesktopLocaleManager.isBundled("es-419"))
        assertEquals("es", DesktopLocaleManager.selectionTag("es-419"))
    }
}
