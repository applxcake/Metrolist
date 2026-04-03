/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.lyrics

import android.content.Context
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.regex.Pattern

object LyricsHelper {

    suspend fun getLyrics(
        context: Context,
        videoId: String,
        title: String,
        artist: String,
        duration: Int,
        album: String? = null,
        preferredProviders: List<String> = LyricsProviderRegistry.getDefaultProviderOrder()
    ): List<LyricsEntry> {
        val providers = LyricsProviderRegistry.getOrderedProviders(
            LyricsProviderRegistry.serializeProviderOrder(preferredProviders)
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
        preferredProviders: List<String> = LyricsProviderRegistry.getDefaultProviderOrder()
    ): List<List<LyricsEntry>> = coroutineScope {
        val providers = LyricsProviderRegistry.getOrderedProviders(
            LyricsProviderRegistry.serializeProviderOrder(preferredProviders)
        ).filter { it.isEnabled(context) }

        val results = mutableListOf<List<LyricsEntry>>()

        // Get lyrics from all providers concurrently
        val jobs = providers.map { provider ->
            async {
                try {
                    val lyricsText = provider.getLyrics(videoId, title, artist, duration, album).getOrNull()
                    if (!lyricsText.isNullOrBlank()) {
                        parseLyrics(lyricsText)
                    } else null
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

    fun parseLyrics(lyricsText: String): List<LyricsEntry> {
        val entries = mutableListOf<LyricsEntry>()

        // Add head entry
        entries.add(LyricsEntry.HEAD_LYRICS_ENTRY)

        val lines = lyricsText.trim().lines()

        for (line in lines) {
            if (line.isBlank()) continue

            val timeMatch = timePattern.matcher(line)
            if (timeMatch.find()) {
                // Parse time-synced lyrics [mm:ss.xx]
                val minutes = timeMatch.group(1)?.toIntOrNull() ?: 0
                val seconds = timeMatch.group(2)?.toIntOrNull() ?: 0
                val centiseconds = timeMatch.group(3)?.toIntOrNull() ?: 0

                val timeMs = (minutes * 60 + seconds) * 1000L + centiseconds * 10
                val text = line.substring(timeMatch.end()).trim()

                entries.add(LyricsEntry(
                    time = timeMs,
                    text = text
                ))
            } else {
                // Plain text lyrics without timing
                entries.add(LyricsEntry(
                    time = entries.size * 1000L, // Fake timing for plain lyrics
                    text = line.trim()
                ))
            }
        }

        return entries.sorted()
    }

    private val timePattern = Pattern.compile("""\[(\d{1,2}):(\d{2})\.(\d{2})\]""")
}