package com.metrolist.shared.api.lyrics

import com.metrolist.shared.model.LyricsProvider

/**
 * Registry for managing lyrics providers.
 * Maps provider names to their implementations and provides
 * utilities for serialization/deserialization of provider order.
 *
 * Persisted [lyricsProviderOrder] stores **user-configurable** providers only (canonical enum [LyricsProvider.name]).
 * [LyricsProvider.alwaysLastFallbacks] are stripped from stored order and not shown in settings.
 * Fixed fallbacks are tried after enabled user sources (see [LyricsProvider.preferredProvidersForFetch]).
 */
object LyricsProviderRegistry {
    fun getProviderNames(): List<String> = LyricsProvider.entries.filter { it != LyricsProvider.AUTO }.map { it.name }

    fun userConfigurableProviderNames(): List<String> = LyricsProvider.userConfigurable.map { it.name }

    fun deserializeProviderOrder(orderString: String): List<String> {
        if (orderString.isBlank()) {
            return getDefaultProviderOrder()
        }
        val names = userConfigurableProviderNames().toSet()
        return orderString.split(",").map { it.trim() }.filter { it in names }
    }

    fun serializeProviderOrder(providers: List<String>): String {
        val names = userConfigurableProviderNames().toSet()
        return providers.filter { it in names }.joinToString(",")
    }

    fun getDefaultProviderOrder(): List<String> = LyricsProvider.userConfigurable.map { it.name }

    /**
     * Order shown in lyrics settings: user CSV normalized, then any missing user-configurable names appended.
     */
    fun normalizedProviderOrder(orderCsv: String): List<String> {
        val parsed = LyricsProvider.parseUserOrderFromStoredCsv(orderCsv).map { it.name }
        val names = userConfigurableProviderNames().toSet()
        val missing = userConfigurableProviderNames().filter { it !in parsed.toSet() }
        return missing.filter { it == LyricsProvider.DINGALING.name } +
            parsed.filter { it in names } +
            missing.filter { it != LyricsProvider.DINGALING.name }
    }
}
