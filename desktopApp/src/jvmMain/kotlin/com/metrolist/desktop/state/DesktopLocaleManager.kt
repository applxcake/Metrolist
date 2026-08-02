package com.metrolist.desktop.state

import java.util.Locale

data class DesktopLanguage(
    val tag: String,
    val displayName: String,
    val isSystem: Boolean = false,
)

object DesktopLocaleManager {
    const val SYSTEM = "SYSTEM"
    private val bundledTags = listOf("en", "de", "es")
    private val systemLocale = Locale.getDefault()

    fun normalize(value: String?): String {
        val raw = value.orEmpty().trim()
        if (raw.isEmpty() || raw.equals("SYSTEM", true) || raw.equals("SYSTEM_DEFAULT", true)) return SYSTEM
        val locale = Locale.forLanguageTag(raw.replace('_', '-'))
        return locale.toLanguageTag().takeIf { it.isNotBlank() && it != "und" } ?: SYSTEM
    }

    fun apply(value: String?) {
        val normalized = normalize(value)
        Locale.setDefault(if (normalized == SYSTEM) systemLocale else Locale.forLanguageTag(normalized))
    }

    fun languages(system: Locale = Locale.getDefault()): List<DesktopLanguage> =
        listOf(DesktopLanguage(SYSTEM, "System default", true)) +
            bundledTags.mapNotNull { tag ->
                val locale = Locale.forLanguageTag(tag)
                DesktopLanguage(tag, locale.getDisplayName(system))
            }

    fun displayName(
        value: String?,
        system: Locale = Locale.getDefault(),
    ): String {
        val normalized = normalize(value)
        if (normalized == SYSTEM) return "System default"
        val displayName = Locale.forLanguageTag(normalized).getDisplayName(system).ifBlank { normalized }
        return if (isBundled(normalized)) displayName else "$displayName (English fallback)"
    }

    fun isBundled(value: String?): Boolean {
        val normalized = normalize(value)
        return normalized != SYSTEM && Locale.forLanguageTag(normalized).language in bundledTags
    }

    fun selectionTag(value: String?): String {
        val normalized = normalize(value)
        if (normalized == SYSTEM) return SYSTEM
        val language = Locale.forLanguageTag(normalized).language
        return language.takeIf { it in bundledTags } ?: normalized
    }
}
