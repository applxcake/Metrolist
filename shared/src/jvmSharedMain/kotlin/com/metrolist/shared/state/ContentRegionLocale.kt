package com.metrolist.shared.state

import com.metrolist.shared.settings.Settings
import java.util.Locale

actual val contentCountryCodes: Set<String> by lazy { Locale.getISOCountries().toSet() }

fun GlobalYouTube.applyContentRegion(
    contentCountry: String,
    contentLanguage: String,
    systemLocale: Locale,
    settings: Settings = Settings.shared,
) {
    applyContentRegion(
        contentCountry = contentCountry,
        contentLanguage = contentLanguage,
        systemCountry =
            systemLocale.country.takeIf { it in contentCountryCodes }
                ?: likelyContentCountry(
                    Locale
                        .Builder()
                        .setLocale(systemLocale)
                        .setRegion("")
                        .build(),
                ),
        systemLanguage = systemLocale.language,
        settings = settings,
    )
}

// YouTube requires a country in gl; infer it from CLDR when the system region is missing or a macroregion.
internal expect fun likelyContentCountry(locale: Locale): String
