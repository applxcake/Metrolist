package com.metrolist.shared.playlistimport

import com.metrolist.shared.network.bodyAsTextLimited
import com.metrolist.shared.network.createHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.time.Duration.Companion.milliseconds

object SpotifyUrlPlaylistImporter {
    private const val UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
    private const val MAX_EMBED_HTML_BYTES = 4 * 1024 * 1024

    private val httpClient: HttpClient by lazy { createHttpClient() }
    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

    fun canHandle(url: String): Boolean {
        val lower = url.lowercase().trim()
        return lower.contains("open.spotify.com") || lower.startsWith("spotify:playlist:") || lower.startsWith("spotify:album:")
    }

    suspend fun loadPlaylist(
        urlOrUri: String,
        onProgress: (loaded: Int, total: Int?) -> Unit = { _, _ -> },
    ): Result<ImportedPlaylistData> {
        return try {
            val (type, id) =
                parseUrl(urlOrUri)
                    ?: return Result.failure(IllegalArgumentException("Invalid Spotify URL or URI"))

            loadFromEmbed(type, id, onProgress)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseUrl(input: String): Pair<String, String>? {
        val trimmed = input.trim()

        val playlistRegex = Regex("""open\.spotify\.com/(?:[a-z]{2}/)?playlist/([a-zA-Z0-9]+)""")
        playlistRegex.find(trimmed)?.let {
            return "playlist" to it.groupValues[1]
        }

        val albumRegex = Regex("""open\.spotify\.com/(?:[a-z]{2}/)?album/([a-zA-Z0-9]+)""")
        albumRegex.find(trimmed)?.let {
            return "album" to it.groupValues[1]
        }

        val uriRegex = Regex("""spotify:(playlist|album):([a-zA-Z0-9]+)""")
        uriRegex.find(trimmed)?.let {
            return it.groupValues[1] to it.groupValues[2]
        }

        if (trimmed.matches(Regex("""^[a-zA-Z0-9]{22}$"""))) {
            return "playlist" to trimmed
        }

        return null
    }

    private suspend fun loadFromEmbed(
        type: String,
        id: String,
        onProgress: (loaded: Int, total: Int?) -> Unit,
    ): Result<ImportedPlaylistData> {
        val embedUrl = "https://open.spotify.com/embed/$type/$id"
        val response =
            withTimeout(15_000.milliseconds) {
                httpClient.get(embedUrl) {
                    header("User-Agent", UA)
                    header("Accept", "text/html")
                }
            }
        val html = response.bodyAsTextLimited(MAX_EMBED_HTML_BYTES)
        if (!response.status.isSuccess() || html.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Spotify $type not found (HTTP ${response.status.value})"))
        }

        val scriptMatch =
            Regex("""<script id="__NEXT_DATA__"[^>]*>(.*?)</script>""").find(html)
                ?: return Result.failure(IllegalStateException("Could not parse Spotify embed payload"))

        val nextData = scriptMatch.groupValues[1]
        val root = json.parseToJsonElement(nextData).jsonObject

        val entity =
            root["props"]
                ?.jsonObject
                ?.get("pageProps")
                ?.jsonObject
                ?.get("state")
                ?.jsonObject
                ?.get("data")
                ?.jsonObject
                ?.get("entity")
                ?.jsonObject
                ?: return Result.failure(IllegalStateException("Spotify metadata not found in embed"))

        val title =
            entity["name"]?.jsonPrimitive?.content
                ?: entity["title"]?.jsonPrimitive?.content
                ?: "Spotify Playlist"

        val trackList = entity["trackList"]?.jsonArray ?: JsonArray(emptyList())
        val tracks = mutableListOf<PlaylistImportManager.CsvTrack>()

        for (item in trackList) {
            val trackObj = item.jsonObject
            val trackTitle = trackObj["title"]?.jsonPrimitive?.content?.trim() ?: continue
            val artistName = trackObj["subtitle"]?.jsonPrimitive?.content?.trim() ?: ""
            tracks += PlaylistImportManager.CsvTrack(trackTitle, artistName, null)
        }

        onProgress(tracks.size, tracks.size)

        if (tracks.isEmpty()) {
            return Result.failure(IllegalStateException("No playable tracks found in this Spotify $type"))
        }

        return Result.success(
            ImportedPlaylistData(
                title = title,
                tracks = tracks,
                source = "Spotify",
            ),
        )
    }
}
