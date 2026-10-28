/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.api.lyrics

import com.metrolist.shared.api.musicvideo.MusicVideoMatcher
import io.ktor.client.HttpClient
import io.ktor.client.request.parameter
import io.ktor.client.request.prepareGet
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs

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
        val knownDuration = duration?.takeIf { it > 0 }
        val responseText =
            httpClient
                .prepareGet("$baseUrl/search") {
                    parameter("track_name", title)
                    parameter("artist_name", artist)
                    if (album != null) parameter("album_name", album)
                    if (knownDuration != null) parameter("duration", knownDuration / 1000)
                }.readLyricsText() ?: return null

        val response = json.decodeFromString<List<LrcLibResponse>>(responseText)
        val best =
            response
                .filter { candidate ->
                    !candidate.instrumental &&
                        MusicVideoMatcher.normalizeTitle(candidate.name) == MusicVideoMatcher.normalizeTitle(title) &&
                        MusicVideoMatcher.normalizeName(candidate.artistName) == MusicVideoMatcher.normalizeName(artist) &&
                        (knownDuration == null || abs(candidate.duration * 1000 - knownDuration) <= 10_000) &&
                        (!candidate.syncedLyrics.isNullOrBlank() || !candidate.plainLyrics.isNullOrBlank())
                }.sortedWith(
                    compareByDescending<LrcLibResponse> { candidate ->
                        !album.isNullOrBlank() &&
                            MusicVideoMatcher.normalizeTitle(candidate.albumName.orEmpty()) == MusicVideoMatcher.normalizeTitle(album)
                    }.thenBy { candidate -> knownDuration?.let { abs(candidate.duration * 1000 - it) } ?: 0f }
                        .thenByDescending { !it.syncedLyrics.isNullOrBlank() },
                ).firstOrNull() ?: return null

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
