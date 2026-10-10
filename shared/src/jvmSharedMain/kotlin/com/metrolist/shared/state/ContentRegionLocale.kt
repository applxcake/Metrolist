package com.metrolist.shared.state

import com.metrolist.shared.settings.Settings
import java.util.Locale

fun GlobalYouTube.applyContentRegion(
    contentCountry: String,
    contentLanguage: String,
    systemLocale: Locale,
    settings: Settings = Settings.shared,
) {
    applyContentRegion(
        contentCountry = contentCountry,
        contentLanguage = contentLanguage,
        systemCountry = systemLocale.country.ifBlank { likelyContentCountry(systemLocale) },
        systemLanguage = systemLocale.language,
        settings = settings,
    )
}

// YouTube rejects an empty gl; use CLDR data for system locales without a region.
internal expect fun likelyContentCountry(locale: Locale): String
