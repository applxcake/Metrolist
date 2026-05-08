/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.lyrics

import android.content.Context
import com.metrolist.shared.model.LyricsEntry
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

object LyricsHelper {
    suspend fun getLyrics(
        context: Context,
        videoId: String,
        title: String,
        artist: String,
        duration: Int,
        album: String? = null,
        preferredProviders: List<String> = LyricsProviderRegistry.getDefaultProviderOrder(),
    ): List<LyricsEntry> {
        val providers =
            LyricsProviderRegistry
                .getOrderedProviders(
                    LyricsProviderRegistry.serializeProviderOrder(preferredProviders),
                ).filter { it.isEnabled(context) }

        for (provider in providers) {
            try {
                val lyricsText = provider.getLyrics(videoId, title, artist, duration, album).getOrNull()
                if (!lyricsText.isNullOrBlank()) {
                    return parseLyrics(lyricsText)
                }
            } catch (e: Exception) {
                // Continue to next provider
                continue
            }
        }

        return emptyList()
    }

    suspend fun getAllLyrics(
        context: Context,
        videoId: String,
        title: String,
        artist: String,
        duration: Int,
        album: String? = null,
        preferredProviders: List<String> = LyricsProviderRegistry.getDefaultProviderOrder(),
    ): List<List<LyricsEntry>> =
        coroutineScope {
            val providers =
                LyricsProviderRegistry
                    .getOrderedProviders(
                        LyricsProviderRegistry.serializeProviderOrder(preferredProviders),
                    ).filter { it.isEnabled(context) }

            val results = mutableListOf<List<LyricsEntry>>()

            // Get lyrics from all providers concurrently
            val jobs =
                providers.map { provider ->
                    async {
                        try {
                            val lyricsText = provider.getLyrics(videoId, title, artist, duration, album).getOrNull()
                            if (!lyricsText.isNullOrBlank()) {
                                parseLyrics(lyricsText)
                            } else {
                                null
                            }
                        } catch (e: Exception) {
                            null
                        }
                    }
                }

            jobs.forEach { job ->
                val lyrics = job.await()
                if (lyrics != null && lyrics.isNotEmpty()) {
                    results.add(lyrics)
                }
            }

            return@coroutineScope results
        }

    fun parseLyrics(lyricsText: String): List<LyricsEntry> =
        com.metrolist.shared.api.lyrics.LyricsUtils
            .parseLyrics(lyricsText)
}
