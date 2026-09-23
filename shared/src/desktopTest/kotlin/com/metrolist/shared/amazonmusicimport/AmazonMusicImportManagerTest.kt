package com.metrolist.shared.amazonmusicimport

import com.metrolist.shared.playlistimport.PlaylistImportManager.CsvTrack
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AmazonMusicImportManagerTest {
    @Test
    fun favoritesAndPlaylistsKeepTheirEndpointsAndShareParsing() =
        runBlocking {
            for (type in AmazonMusicImportManager.PlaylistType.entries) {
                val likedSongs = type == AmazonMusicImportManager.PlaylistType.LIKED_SONGS
                val path =
                    if (likedSongs) {
                        "tracks?maxResults=500&sortColumn=default&sortDirection=ASC"
                    } else {
                        "playlists/playlist/tracks?maxResults=500"
                    }
                var requests = 0
                val progress = mutableListOf<Pair<Int, Int?>>()
                HttpClient(
                    MockEngine { request ->
                        requests++
                        assertEquals("https://music.amazon.com/api/library/$path", request.url.toString())
                        assertEquals("session-token=session", request.headers[HttpHeaders.Cookie])
                        assertEquals("application/json", request.headers[HttpHeaders.Accept])
                        respond("""{"tracks":[{"title":" First ","artist":" Artist "},{"artist":"Skip"},{"title":"Second"}]}""")
                    },
                ).use { client ->
                    AmazonMusicImportManager { client }.use { manager ->
                        manager.authenticate("session-token=session")
                        val result =
                            manager.loadPlaylist(
                                AmazonMusicImportManager.LoadedPlaylist("playlist", "Playlist", null, 2, type),
                                likedSongsName = "Favorites",
                            ) { loaded, total -> progress += loaded to total }

                        assertEquals(if (likedSongs) "Favorites" else "Playlist", result.title)
                        assertEquals("Amazon Music", result.source)
                        assertEquals(listOf(CsvTrack("First", "Artist", null), CsvTrack("Second", "", null)), result.tracks)
                        assertEquals(listOf<Pair<Int, Int?>>(2 to 2), progress)
                        assertEquals(1, requests)
                    }
                }
            }
        }

    @Test
    fun failedResponsesReturnEmptyButEmptyTrackListsStillFail() =
        runBlocking {
            for (type in AmazonMusicImportManager.PlaylistType.entries) {
                for (response in listOf("http", "missing", "oversized", "empty")) {
                    val progress = mutableListOf<Pair<Int, Int?>>()
                    HttpClient(
                        MockEngine {
                            when (response) {
                                "http" -> respond("not json", HttpStatusCode.BadGateway)
                                "missing" -> respond("{}")
                                "oversized" -> respond(" ".repeat(4_194_305), headers = headersOf(HttpHeaders.ContentLength, "4194305"))
                                else -> respond("""{"tracks":[]}""")
                            }
                        },
                    ).use { client ->
                        AmazonMusicImportManager { client }.use { manager ->
                            manager.authenticate("session-token=session")
                            val playlist = AmazonMusicImportManager.LoadedPlaylist("playlist", "Playlist", null, 0, type)
                            val likedSongs = type == AmazonMusicImportManager.PlaylistType.LIKED_SONGS
                            if (response == "empty") {
                                val error =
                                    assertFailsWith<IllegalStateException> {
                                        manager.loadPlaylist(playlist, "Favorites") { loaded, total -> progress += loaded to total }
                                    }
                                assertEquals(
                                    if (likedSongs) {
                                        "No liked songs found in Amazon Music"
                                    } else {
                                        "No tracks found in this Amazon Music playlist"
                                    },
                                    error.message,
                                )
                                assertEquals(listOf<Pair<Int, Int?>>(0 to 0), progress)
                            } else {
                                val result = manager.loadPlaylist(playlist, "Favorites") { loaded, total -> progress += loaded to total }
                                assertEquals(if (likedSongs) "Favorites" else "Playlist", result.title)
                                assertEquals("Amazon Music", result.source)
                                assertEquals(emptyList(), result.tracks)
                                assertEquals(emptyList(), progress)
                            }
                        }
                    }
                }
            }
        }

    @Test
    fun cancellationPropagatesFromBothImportPaths() =
        runBlocking {
            for (type in AmazonMusicImportManager.PlaylistType.entries) {
                HttpClient(MockEngine { throw CancellationException("Cancelled request") }).use { client ->
                    AmazonMusicImportManager { client }.use { manager ->
                        manager.authenticate("session-token=session")
                        assertFailsWith<CancellationException> {
                            manager.loadPlaylist(AmazonMusicImportManager.LoadedPlaylist("playlist", "Playlist", null, 1, type)) { _, _ ->
                                error("Cancelled requests must not report progress")
                            }
                        }
                    }
                }
            }
        }
}
