package com.metrolist.shared.utils

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class SystemCountryTest {
    @Test
    fun appDisplayLanguageDoesNotReplaceSystemRegion() {
        val original = Locale.getDefault()
        val originalSystem = SystemLocale.current
        try {
            SystemLocale.current = Locale.forLanguageTag("pl-PL")
            Locale.setDefault(Locale.forLanguageTag("de"))
            assertEquals("PL", systemCountryCode())
            assertEquals("pl-PL", SystemLocale.current.toLanguageTag())
        } finally {
            Locale.setDefault(original)
            SystemLocale.current = originalSystem
        }
    }
}
