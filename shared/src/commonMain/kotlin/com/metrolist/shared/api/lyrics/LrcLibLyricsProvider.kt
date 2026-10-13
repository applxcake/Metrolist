/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import kotlinx.serialization.Serializable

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
    private val baseUrl = "https://lrclib.net/api"

    suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Long?,
        album: String? = null,
    ): String? =
        try {
            val response: List<LrcLibResponse> =
                httpClient
                    .get("$baseUrl/search") {
                        parameter("track_name", title)
                        parameter("artist_name", artist)
                        if (album != null) parameter("album_name", album)
                        if (duration != null) parameter("duration", duration / 1000)
                    }.body()

            val best = response.firstOrNull() ?: return null

            val synced = best.syncedLyrics?.takeIf { it.isNotBlank() }
            if (synced != null) {
                lrcToMlx(synced, title, artist)
            } else {
                val plain = best.plainLyrics?.takeIf { it.isNotBlank() } ?: return null
                MlxBuilder()
                    .meta("LrcLib")
                    .song(title = title, artist = artist)
                    .apply { plain.lines().forEach { line -> if (line.isNotBlank()) unsyncedLine(line.trim()) } }
                    .build()
            }
        } catch (_: Exception) {
            null
        }
}
