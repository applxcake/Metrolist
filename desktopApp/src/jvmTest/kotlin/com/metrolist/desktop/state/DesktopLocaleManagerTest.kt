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
        assertTrue(tags.first() == DesktopLocaleManager.SYSTEM, "First entry must be SYSTEM")
        assertTrue("en" in tags, "en must always be bundled")
        val allTags = DesktopLocaleManager.languages()
        assertTrue(allTags.first().isSystem, "First entry must be the system default")
    }
}
