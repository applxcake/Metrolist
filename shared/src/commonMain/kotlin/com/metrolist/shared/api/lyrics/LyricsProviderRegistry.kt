package com.metrolist.shared.api.lyrics

import com.metrolist.shared.model.LyricsProvider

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

    fun normalizedProviderOrder(orderCsv: String): List<String> {
        val parsed = LyricsProvider.parseUserOrderFromStoredCsv(orderCsv).map { it.name }
        val names = userConfigurableProviderNames().toSet()
        return parsed.filter { it in names } +
            userConfigurableProviderNames().filter { it !in parsed.toSet() }
    }
}
