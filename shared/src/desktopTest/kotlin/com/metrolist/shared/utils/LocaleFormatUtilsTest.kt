package com.metrolist.shared.utils

import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.file_size_unit_byte
import com.metrolist.shared.generated.resources.file_size_unit_gigabyte
import com.metrolist.shared.generated.resources.file_size_unit_kilobyte
import com.metrolist.shared.generated.resources.file_size_unit_megabyte
import com.metrolist.shared.generated.resources.file_size_unit_terabyte
import com.metrolist.shared.generated.resources.home
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.getString
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class LocaleFormatUtilsTest {
    @Test
    fun canonicalLanguageCodesResolveBundledTranslations() =
        runTest {
            val previous = Locale.getDefault()
            try {
                for ((tag, translatedHome) in listOf("id-ID" to "Beranda", "he-IL" to "בית")) {
                    Locale.setDefault(Locale.forLanguageTag(tag))
                    assertEquals(translatedHome, getString(Res.string.home), tag)
                }
            } finally {
                Locale.setDefault(previous)
            }
        }

    @Test
    fun decimalFormattingUsesTheSystemLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("1,25", formatPlaybackSpeed(1.25))
            assertEquals("+1,25", formatPlaybackPitch(1.25f))
            assertEquals("-0,05", formatPlaybackPitch(-0.05f))
            assertEquals(1.53f, parseTempoPitchInput("1,53", 0.5f..2f))
            assertEquals(-1.5f, parseTempoPitchInput("-1,5", -12f..12f))
            assertEquals("1,5\u00a0KB", formatFileSize(1536, FileSizeUnits("B", "KB", "MB", "GB", "TB")))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun fileSizeUnitsResolveFromTheResourceLocale() =
        runTest {
            val previous = Locale.getDefault()
            try {
                Locale.setDefault(Locale.FRANCE)
                val units =
                    FileSizeUnits(
                        getString(Res.string.file_size_unit_byte),
                        getString(Res.string.file_size_unit_kilobyte),
                        getString(Res.string.file_size_unit_megabyte),
                        getString(Res.string.file_size_unit_gigabyte),
                        getString(Res.string.file_size_unit_terabyte),
                    )
                assertEquals(FileSizeUnits("o", "ko", "Mo", "Go", "To"), units)
                assertEquals("1,5\u00a0Mo", formatFileSize(1536L * 1024, units))
            } finally {
                Locale.setDefault(previous)
            }
        }
}
