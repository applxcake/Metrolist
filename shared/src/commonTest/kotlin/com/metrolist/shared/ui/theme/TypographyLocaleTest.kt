package com.metrolist.shared.ui.theme

import androidx.compose.ui.text.intl.LocaleList
import com.metrolist.shared.state.GlobalYouTube
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class TypographyLocaleTest {
    @Test
    fun resolvesConfiguredAndSystemLocales() {
        val systemLocales = LocaleList("fr-FR,de-DE")

        assertSame(systemLocales, resolveAppLocaleList(GlobalYouTube.SYSTEM, systemLocales))
        assertEquals("ja-JP", resolveAppLocaleList("ja-JP", systemLocales)[0].toLanguageTag())
    }
}
