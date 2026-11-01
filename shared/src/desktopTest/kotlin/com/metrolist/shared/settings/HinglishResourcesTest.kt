package com.metrolist.shared.settings

import com.metrolist.shared.constants.AppLanguageKey
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.animated_cover_resolution_desc
import com.metrolist.shared.generated.resources.song_count
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class HinglishResourcesTest {
    @Test
    fun legacySelectionLoadsHinglishStringsAndHindiPluralRules() =
        runTest {
            val previousLocale = Locale.getDefault()
            try {
                val settings = Settings(MapSettings(AppLanguageKey to "hin"))
                Locale.setDefault(Locale.forLanguageTag(settings.appLanguage))

                assertEquals(
                    "Ek hi resolution wale clips apne original resolution ka istemal karte hain.",
                    getString(Res.string.animated_cover_resolution_desc),
                )
                assertEquals("0 gaana", getPluralString(Res.plurals.song_count, 0, 0))
                assertEquals("1 gaana", getPluralString(Res.plurals.song_count, 1, 1))
                assertEquals("2 gaane", getPluralString(Res.plurals.song_count, 2, 2))
            } finally {
                Locale.setDefault(previousLocale)
            }
        }
}
