package com.metrolist.shared.api.lyrics

/**
 * Registry for managing lyrics providers.
 * Maps provider names to their implementations and provides
 * utilities for serialization/deserialization of provider order.
 */
object LyricsProviderRegistry {
    fun getProviderNames(): List<String> =
        listOf(
            "BetterLyrics",
            "SimpMusic",
            "LrcLib",
            "KuGou",
            "LyricsPlus",
            "YouTubeSubtitle",
            "YouTube",
        )

    fun deserializeProviderOrder(orderString: String): List<String> {
        if (orderString.isBlank()) {
            return getDefaultProviderOrder()
        }
        val providerNames = getProviderNames()
        return orderString.split(",").map { it.trim() }.filter { it in providerNames }
    }

    fun serializeProviderOrder(providers: List<String>): String {
        val providerNames = getProviderNames()
        return providers.filter { it in providerNames }.joinToString(",")
    }

    fun getDefaultProviderOrder(): List<String> =
        listOf(
            "BetterLyrics",
            "SimpMusic",
            "LrcLib",
            "KuGou",
            "LyricsPlus",
            "YouTubeSubtitle",
            "YouTube",
        )

    /**
     * Get ordered providers from enum list.
     */
    fun getOrderedProviders(providerNames: List<String>): List<String> {
        val validNames = getProviderNames()
        return providerNames.filter { it in validNames }
    }
}
