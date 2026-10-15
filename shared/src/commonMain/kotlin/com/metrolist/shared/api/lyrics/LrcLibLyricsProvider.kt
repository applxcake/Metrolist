/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.request.parameter
import io.ktor.client.request.prepareGet
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class LrcLibResponse(
    val id: Long,
    val name: String,
    val artistName: String,
    val albumName: String? = null,
    val duration: Float,
    val instrumental: Boolean,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null,
)

class LrcLibLyricsProvider(
    private val httpClient: HttpClient,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val baseUrl = "https://lrclib.net/api"

    suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Long?,
        album: String? = null,
    ): String? {
        val responseText =
            httpClient
                .prepareGet("$baseUrl/search") {
                    parameter("track_name", title)
                    parameter("artist_name", artist)
                    if (album != null) parameter("album_name", album)
                    if (duration != null) parameter("duration", duration / 1000)
                }.readLyricsText() ?: return null

        val response = json.decodeFromString<List<LrcLibResponse>>(responseText)
        val best = response.firstOrNull() ?: return null

        val synced = best.syncedLyrics?.takeIf { it.isNotBlank() }
        return if (synced != null) {
            lrcToMlx(synced, title, artist)
        } else {
            val plain = best.plainLyrics?.takeIf { it.isNotBlank() } ?: return null
            MlxBuilder()
                .meta("LrcLib")
                .song(title = title, artist = artist)
                .apply { plain.lines().forEach { line -> if (line.isNotBlank()) unsyncedLine(line.trim()) } }
                .build()
        }
    }
}
