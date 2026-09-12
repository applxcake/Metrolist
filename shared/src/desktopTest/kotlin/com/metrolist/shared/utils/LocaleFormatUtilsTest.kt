package com.metrolist.shared.utils

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class LocaleFormatUtilsTest {
    @Test
    fun decimalFormattingUsesTheSystemLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("1,25", formatPlaybackSpeed(1.25))
            assertEquals("1,5 KB", formatFileSize(1536))
        } finally {
            Locale.setDefault(previous)
        }
    }
}
