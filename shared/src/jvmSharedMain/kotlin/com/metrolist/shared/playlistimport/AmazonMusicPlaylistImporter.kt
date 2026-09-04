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
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.time.Duration.Companion.milliseconds

object AmazonMusicPlaylistImporter {
    private const val UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
    private const val MAX_RESPONSE_BYTES = 4 * 1024 * 1024

    private val httpClient: HttpClient by lazy { createHttpClient() }
    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

    fun canHandle(url: String): Boolean {
        val lower = url.lowercase().trim()
        return lower.contains("music.amazon.")
    }

    suspend fun loadPlaylist(
        urlOrId: String,
        onProgress: (loaded: Int, total: Int?) -> Unit = { _, _ -> },
    ): Result<ImportedPlaylistData> {
        return try {
            val (type, asin) =
                parseUrl(urlOrId)
                    ?: return Result.failure(IllegalArgumentException("Invalid Amazon Music URL"))

            when (type) {
                Type.PLAYLIST -> loadPlaylistTracks(asin, urlOrId, onProgress)
                Type.ALBUM -> loadAlbumTracks(asin, onProgress)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private enum class Type { PLAYLIST, ALBUM }

    private fun parseUrl(input: String): Pair<Type, String>? {
        val trimmed = input.trim()

        val playlistRegex =
            Regex(
                """music\.amazon\.[a-z.]+/(?:user-?playlists|playlists)/(?:[A-Z0-9]{10,}|[a-f0-9-]+)""",
                RegexOption.IGNORE_CASE,
            )
        playlistRegex.find(trimmed)?.let {
            val asin = it.value.substringAfterLast('/')
            return Type.PLAYLIST to asin
        }

        val albumRegex = Regex("""music\.amazon\.[a-z.]+/albums/([A-Z0-9]{10,})""", RegexOption.IGNORE_CASE)
        albumRegex.find(trimmed)?.let {
            return Type.ALBUM to it.groupValues[1]
        }

        val asinInline = Regex("""B0[A-Z0-9]{8}""").find(trimmed)
        if (asinInline != null) {
            return Type.ALBUM to asinInline.value
        }

        return null
    }

    private suspend fun loadPlaylistTracks(
        asin: String,
        originalUrl: String,
        onProgress: (loaded: Int, total: Int?) -> Unit,
    ): Result<ImportedPlaylistData> {
        val response =
            withTimeout(15_000.milliseconds) {
                httpClient.get(originalUrl) {
                    header("User-Agent", UA)
                }
            }
        val html = response.bodyAsTextLimited(MAX_RESPONSE_BYTES)
        if (!response.status.isSuccess() || html.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Amazon Music playlist not found (HTTP ${response.status.value})"))
        }

        val tracks = mutableListOf<PlaylistImportManager.CsvTrack>()

        val jsonLdMatch =
            Regex("""<script type="application/ld\+json">(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
                .find(html)
        if (jsonLdMatch != null) {
            val root = json.parseToJsonElement(jsonLdMatch.groupValues[1]).jsonObject
            val trackList =
                root["trackList"]
                    ?.jsonArray
                    ?: root["tracks"]
                        ?.jsonArray
                    ?: root["itemListElement"]
                        ?.jsonArray
                    ?: JsonArray(emptyList())

            val title = root["name"]?.jsonPrimitive?.content ?: "Amazon Music Playlist"

            for (item in trackList) {
                val obj = item.jsonObject
                val trackTitle = obj["name"]?.jsonPrimitive?.content?.trim() ?: continue
                val artistName =
                    obj["byArtist"]
                        ?.jsonObject
                        ?.get("name")
                        ?.jsonPrimitive
                        ?.content
                        ?.trim()
                        ?: obj["artist"]
                            ?.jsonPrimitive
                            ?.content
                            ?.trim()
                        ?: ""
                tracks += PlaylistImportManager.CsvTrack(trackTitle, artistName, null)
            }

            onProgress(tracks.size, tracks.size)

            if (tracks.isNotEmpty()) {
                return Result.success(
                    ImportedPlaylistData(
                        title = title,
                        tracks = tracks,
                        source = "Amazon Music",
                    ),
                )
            }
        }

        return Result.failure(
            IllegalStateException(
                "Amazon Music track listing is not available via public API. " +
                    "Please export the playlist from Amazon Music and paste the track list.",
            ),
        )
    }

    private suspend fun loadAlbumTracks(
        asin: String,
        onProgress: (loaded: Int, total: Int?) -> Unit,
    ): Result<ImportedPlaylistData> {
        val albumUrl = "https://music.amazon.com/albums/$asin"
        val response =
            withTimeout(15_000.milliseconds) {
                httpClient.get(albumUrl) {
                    header("User-Agent", UA)
                }
            }
        val html = response.bodyAsTextLimited(MAX_RESPONSE_BYTES)
        if (!response.status.isSuccess() || html.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Amazon Music album not found (HTTP ${response.status.value})"))
        }

        val tracks = mutableListOf<PlaylistImportManager.CsvTrack>()

        val jsonLdMatch =
            Regex("""<script type="application/ld\+json">(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
                .find(html)
        if (jsonLdMatch != null) {
            val root = json.parseToJsonElement(jsonLdMatch.groupValues[1]).jsonObject
            val title = root["name"]?.jsonPrimitive?.content ?: "Amazon Music Album"
            val albumArtist =
                root["byArtist"]
                    ?.jsonObject
                    ?.get("name")
                    ?.jsonPrimitive
                    ?.content
                    ?: ""

            val trackList =
                root["trackList"]
                    ?.jsonArray
                    ?: root["tracks"]
                        ?.jsonArray
                    ?: root["itemListElement"]
                        ?.jsonArray
                    ?: JsonArray(emptyList())

            for (item in trackList) {
                val obj = item.jsonObject
                val trackTitle = obj["name"]?.jsonPrimitive?.content?.trim() ?: continue
                val trackArtist =
                    obj["byArtist"]
                        ?.jsonObject
                        ?.get("name")
                        ?.jsonPrimitive
                        ?.content
                        ?.trim()
                        ?: albumArtist
                tracks += PlaylistImportManager.CsvTrack(trackTitle, trackArtist, null)
            }

            onProgress(tracks.size, tracks.size)

            if (tracks.isNotEmpty()) {
                return Result.success(
                    ImportedPlaylistData(
                        title = title,
                        tracks = tracks,
                        source = "Amazon Music",
                    ),
                )
            }
        }

        return Result.failure(
            IllegalStateException(
                "Amazon Music album track listing is not available via public API. " +
                    "Please export the album from Amazon Music and paste the track list.",
            ),
        )
    }
}
