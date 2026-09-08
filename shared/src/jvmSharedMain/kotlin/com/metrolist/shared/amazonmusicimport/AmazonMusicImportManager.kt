package com.metrolist.shared.amazonmusicimport

import com.metrolist.shared.network.bodyAsTextLimited
import com.metrolist.shared.network.createHttpClient
import com.metrolist.shared.playlistimport.ImportedPlaylistData
import com.metrolist.shared.playlistimport.PlaylistImportManager
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.time.Duration.Companion.milliseconds

class AmazonMusicImportManager : AutoCloseable {
    private val httpClient: HttpClient by lazy { createHttpClient() }
    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

    @Volatile
    private var cookieHeader: String? = null

    @Volatile
    private var closed = false

    val isAuthenticated: Boolean get() = cookieHeader != null

    fun authenticate(cookies: String) {
        require(cookies.isNotBlank()) { "Amazon Music login did not return session cookies" }
        check(!closed) { "Amazon Music import is closed" }
        cookieHeader = cookies
    }

    suspend fun loadPlaylists(likedSongsName: String = "Liked Songs"): List<LoadedPlaylist> {
        val cookies = cookieHeader ?: error("Sign in to Amazon Music first")
        val playlists = mutableListOf<LoadedPlaylist>()

        val response =
            withTimeout(15_000.milliseconds) {
                httpClient.get(
                    "https://music.amazon.com/api/library/playlists?adjustedTracks=true&maxResults=500&sortColumn=default&sortDirection=ASC",
                ) {
                    header("User-Agent", UA)
                    header("Cookie", cookies)
                    header("Accept", "application/json")
                }
            }
        val body = response.bodyAsTextLimited(MAX_JSON_RESPONSE_BYTES) ?: return playlists
        if (!response.status.isSuccess()) return playlists

        val root = json.parseToJsonElement(body).jsonObject
        val playlistsArray = root["playlists"]?.jsonArray ?: return playlists
        for (item in playlistsArray) {
            val obj = item.jsonObject
            val id = obj["playlistId"]?.jsonPrimitive?.content ?: continue
            val name = obj["title"]?.jsonPrimitive?.content ?: continue
            val trackCount = obj["trackCount"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
            val imageUrl = obj["imageUrl"]?.jsonPrimitive?.content
            playlists +=
                LoadedPlaylist(
                    id = id,
                    name = name,
                    image = imageUrl,
                    trackCount = trackCount,
                    type = PlaylistType.PLAYLIST,
                )
        }

        playlists.add(
            0,
            LoadedPlaylist(
                id = LIKED_SONGS_ID,
                name = likedSongsName,
                image = null,
                trackCount = 0,
                type = PlaylistType.LIKED_SONGS,
            ),
        )

        return playlists
    }

    suspend fun loadPlaylist(
        playlist: LoadedPlaylist,
        likedSongsName: String = "Liked Songs",
        onProgress: (loaded: Int, total: Int?) -> Unit = { _, _ -> },
    ): ImportedPlaylistData {
        val cookies = cookieHeader ?: error("Sign in to Amazon Music first")
        return when (playlist.type) {
            PlaylistType.LIKED_SONGS -> loadLikedSongs(cookies, onProgress, likedSongsName)
            PlaylistType.PLAYLIST -> loadPlaylistTracks(playlist.id, playlist.name, cookies, onProgress)
        }
    }

    private suspend fun loadLikedSongs(
        cookies: String,
        onProgress: (loaded: Int, total: Int?) -> Unit,
        likedSongsName: String,
    ): ImportedPlaylistData {
        val tracks = mutableListOf<PlaylistImportManager.CsvTrack>()

        val response =
            withTimeout(15_000.milliseconds) {
                httpClient.get("https://music.amazon.com/api/library/tracks?maxResults=500&sortColumn=default&sortDirection=ASC") {
                    header("User-Agent", UA)
                    header("Cookie", cookies)
                    header("Accept", "application/json")
                }
            }
        val body =
            response.bodyAsTextLimited(MAX_JSON_RESPONSE_BYTES)
                ?: return ImportedPlaylistData(likedSongsName, emptyList(), source = "Amazon Music")
        if (!response.status.isSuccess()) return ImportedPlaylistData(likedSongsName, emptyList(), source = "Amazon Music")

        val root = json.parseToJsonElement(body).jsonObject
        val tracksArray = root["tracks"]?.jsonArray ?: return ImportedPlaylistData(likedSongsName, emptyList(), source = "Amazon Music")
        for (item in tracksArray) {
            val obj = item.jsonObject
            val title = obj["title"]?.jsonPrimitive?.content?.trim() ?: continue
            val artistName = obj["artist"]?.jsonPrimitive?.content?.trim() ?: ""
            tracks += PlaylistImportManager.CsvTrack(title, artistName, null)
        }
        onProgress(tracks.size, tracks.size)

        check(tracks.isNotEmpty()) { "No liked songs found in Amazon Music" }
        return ImportedPlaylistData(title = likedSongsName, tracks = tracks, source = "Amazon Music")
    }

    private suspend fun loadPlaylistTracks(
        playlistId: String,
        playlistName: String,
        cookies: String,
        onProgress: (loaded: Int, total: Int?) -> Unit,
    ): ImportedPlaylistData {
        val tracks = mutableListOf<PlaylistImportManager.CsvTrack>()

        val response =
            withTimeout(15_000.milliseconds) {
                httpClient.get("https://music.amazon.com/api/library/playlists/$playlistId/tracks?maxResults=500") {
                    header("User-Agent", UA)
                    header("Cookie", cookies)
                    header("Accept", "application/json")
                }
            }
        val body =
            response.bodyAsTextLimited(MAX_JSON_RESPONSE_BYTES)
                ?: return ImportedPlaylistData(playlistName, emptyList(), source = "Amazon Music")
        if (!response.status.isSuccess()) return ImportedPlaylistData(playlistName, emptyList(), source = "Amazon Music")

        val root = json.parseToJsonElement(body).jsonObject
        val tracksArray = root["tracks"]?.jsonArray ?: return ImportedPlaylistData(playlistName, emptyList(), source = "Amazon Music")
        for (item in tracksArray) {
            val obj = item.jsonObject
            val title = obj["title"]?.jsonPrimitive?.content?.trim() ?: continue
            val artistName = obj["artist"]?.jsonPrimitive?.content?.trim() ?: ""
            tracks += PlaylistImportManager.CsvTrack(title, artistName, null)
        }
        onProgress(tracks.size, tracks.size)

        check(tracks.isNotEmpty()) { "No tracks found in this Amazon Music playlist" }
        return ImportedPlaylistData(title = playlistName, tracks = tracks, source = "Amazon Music")
    }

    override fun close() {
        closed = true
        cookieHeader = null
    }

    enum class PlaylistType { PLAYLIST, LIKED_SONGS }

    data class LoadedPlaylist(
        val id: String,
        val name: String,
        val image: String?,
        val trackCount: Int,
        val type: PlaylistType,
    )

    companion object {
        private const val UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
        private const val MAX_JSON_RESPONSE_BYTES = 4 * 1024 * 1024
        private const val LIKED_SONGS_ID = "liked"

        fun extractSessionCookie(cookieHeader: String?): String? {
            if (cookieHeader.isNullOrBlank()) return null
            val hasSessionToken =
                cookieHeader.contains("session-token=") ||
                    cookieHeader.contains("session-id=") ||
                    cookieHeader.contains("at-main=") ||
                    cookieHeader.contains("ubid-main=")
            return if (hasSessionToken) cookieHeader else null
        }
    }
}
