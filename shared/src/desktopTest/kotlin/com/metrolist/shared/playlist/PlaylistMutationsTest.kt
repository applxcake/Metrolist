package com.metrolist.shared.playlist

import com.metrolist.innertubex.InnerTube
import com.metrolist.shared.api.PlaylistRemovalFailedException
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.db.entities.PlaylistSongMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.db.entities.SpeedDialItem
import com.metrolist.shared.db.getDesktopDatabaseBuilder
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.viewmodels.LibraryDeletionTracker
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class PlaylistMutationsTest {
    @Test
    fun localPlaylistsNeverResolveToRemoteMutationIds() {
        assertNull(remotePlaylistId(PlaylistEntity(id = "LP123", name = "Local", isLocal = true), "LP123"))
        assertNull(remotePlaylistId(PlaylistEntity(id = "LP456", name = "Legacy local"), "LP456"))
        assertNull(remotePlaylistId(PlaylistEntity(id = "42", name = "Restored local"), "42"))
        assertNull(remotePlaylistId(null, "LP789"))
    }

    @Test
    fun remotePlaylistsUseNormalizedBrowseIds() {
        val playlist = PlaylistEntity(name = "Remote", browseId = "VLPL123", isEditable = true)

        assertEquals("PL123", remotePlaylistId(playlist, playlist.id))
        assertEquals("PL456", remotePlaylistId(null, "VLPL456"))
    }

    @Test
    fun renamingLocalPlaylistUpdatesSpeedDialTitle() =
        withDatabase { database ->
            val playlist = PlaylistEntity(id = "LP1", name = "Old", isLocal = true)
            database.dao().insert(playlist)
            database.speedDialDao().pin(SpeedDialItem(id = playlist.id, title = playlist.name, type = "LOCAL_PLAYLIST"))

            val result =
                renameStoredPlaylist(
                    database,
                    YouTubeRepository(InnerTube(HttpClient(MockEngine { error("Local rename must not use network") }))),
                    playlist.id,
                    "New",
                )

            assertTrue(result.isSuccess)
            assertEquals(
                "New",
                database
                    .speedDialDao()
                    .getAllOnce()
                    .single()
                    .title,
            )
        }

    @Test
    fun ownedPlaylistUsesDeleteEndpoint() =
        withDatabase { database ->
            val engine =
                MockEngine { request ->
                    when {
                        request.url.encodedPath.endsWith("/browse") -> {
                            respondJson(
                                """{"header":{"musicEditablePlaylistDetailHeaderRenderer":{"editHeader":{"musicPlaylistEditHeaderRenderer":{}}}}}""",
                            )
                        }

                        request.url.encodedPath.endsWith("/playlist/delete") -> {
                            respondJson("{}")
                        }

                        else -> {
                            error("Unexpected request: ${request.url}")
                        }
                    }
                }
            val playlist = PlaylistEntity(id = "stored-owned", name = "Owned", browseId = "VLPLowned", isEditable = true)
            database.dao().insert(playlist)

            assertTrue(deleteStoredPlaylist(database, authenticatedRepository(engine), playlist.id).isSuccess)

            assertEquals(
                listOf("/youtubei/v1/browse", "/youtubei/v1/playlist/delete"),
                engine.requestHistory.map { it.url.encodedPath },
            )
            assertNull(database.dao().findPlaylistEntity(playlist.id))
        }

    @Test
    fun sharedPlaylistUsesUnlikeEndpoint() =
        withDatabase { database ->
            val engine =
                MockEngine { request ->
                    when {
                        request.url.encodedPath.endsWith("/browse") -> respondJson("{}")
                        request.url.encodedPath.endsWith("/like/removelike") -> respondJson("{}")
                        else -> error("Unexpected request: ${request.url}")
                    }
                }
            val playlist = PlaylistEntity(id = "stored-shared", name = "Shared", browseId = "VLPLshared", isEditable = false)
            database.dao().insert(playlist)

            assertTrue(deleteStoredPlaylist(database, authenticatedRepository(engine), playlist.id).isSuccess)

            assertEquals(
                listOf("/youtubei/v1/browse", "/youtubei/v1/like/removelike"),
                engine.requestHistory.map { it.url.encodedPath },
            )
            assertNull(database.dao().findPlaylistEntity(playlist.id))
        }

    @Test
    fun collaborativePlaylistUsesUnlikeEndpoint() =
        withDatabase { database ->
            val engine =
                MockEngine { request ->
                    when {
                        request.url.encodedPath.endsWith("/browse") -> {
                            respondJson("""{"header":{"musicEditablePlaylistDetailHeaderRenderer":{}}}""")
                        }

                        request.url.encodedPath.endsWith("/like/removelike") -> {
                            respondJson("{}")
                        }

                        else -> {
                            error("Unexpected request: ${request.url}")
                        }
                    }
                }
            val playlist =
                PlaylistEntity(id = "stored-collaborative", name = "Shared", browseId = "VLPLshared", isEditable = true)
            database.dao().insert(playlist)

            assertTrue(deleteStoredPlaylist(database, authenticatedRepository(engine), playlist.id).isSuccess)

            assertEquals(
                listOf("/youtubei/v1/browse", "/youtubei/v1/like/removelike"),
                engine.requestHistory.map { it.url.encodedPath },
            )
            assertNull(database.dao().findPlaylistEntity(playlist.id))
        }

    @Test
    fun failedCollaborativeRemovalUsesStableFailure() =
        withDatabase { database ->
            val engine =
                MockEngine { request ->
                    when {
                        request.url.encodedPath.endsWith("/browse") -> {
                            respondJson("""{"header":{"musicEditablePlaylistDetailHeaderRenderer":{}}}""")
                        }

                        request.url.encodedPath.endsWith("/like/removelike") -> {
                            respondJson("{}", HttpStatusCode.InternalServerError)
                        }

                        else -> {
                            error("Unexpected request: ${request.url}")
                        }
                    }
                }
            val playlist =
                PlaylistEntity(id = "stored-collaborative", name = "Shared", browseId = "VLPLshared", isEditable = true)
            database.dao().insert(playlist)

            val result = deleteStoredPlaylist(database, authenticatedRepository(engine), playlist.id)

            assertTrue(result.exceptionOrNull() is PlaylistRemovalFailedException)
            assertTrue(database.dao().findPlaylistEntity(playlist.id) != null)
        }

    @Test
    fun expiredRemovalSessionKeepsCachedPlaylist() {
        listOf(HttpStatusCode.Unauthorized, HttpStatusCode.Forbidden).forEach { status ->
            withDatabase { database ->
                val engine =
                    MockEngine { request ->
                        when {
                            request.url.encodedPath.endsWith("/browse") -> respondJson("{}")
                            request.url.encodedPath.endsWith("/like/removelike") -> respondJson("{}", status)
                            else -> error("Unexpected request: ${request.url}")
                        }
                    }
                val repository = authenticatedRepository(engine)
                val playlist =
                    PlaylistEntity(id = "stored-expired", name = "Cached", browseId = "VLPLexpired", isEditable = false)
                database.dao().insert(playlist)

                assertTrue(deleteStoredPlaylist(database, repository, playlist.id).isFailure)

                assertEquals(
                    listOf("/youtubei/v1/browse", "/youtubei/v1/like/removelike"),
                    engine.requestHistory.map { it.url.encodedPath },
                )
                assertTrue(!repository.canManagePlaylists())
                assertTrue(database.dao().findPlaylistEntity(playlist.id) != null)
            }
        }
    }

    @Test
    fun expiredOwnershipSessionKeepsCachedPlaylist() {
        listOf(HttpStatusCode.Unauthorized, HttpStatusCode.Forbidden).forEach { status ->
            withDatabase { database ->
                val engine = MockEngine { respondJson("{}", status) }
                val repository = authenticatedRepository(engine)
                val playlist = PlaylistEntity(id = "stored-expired-lookup", name = "Cached", browseId = "VLPLexpired")
                database.dao().insert(playlist)

                assertTrue(deleteStoredPlaylist(database, repository, playlist.id).isFailure)

                assertTrue(engine.requestHistory.all { it.url.encodedPath == "/youtubei/v1/browse" })
                assertTrue(database.dao().findPlaylistEntity(playlist.id) != null)
            }
        }
    }

    @Test
    fun malformedOwnershipLookupKeepsCachedPlaylist() =
        withDatabase { database ->
            val engine = MockEngine { respondJson("{") }
            val playlist =
                PlaylistEntity(
                    id = "stored-unavailable",
                    name = "Cached",
                    browseId = "VLPLunavailable",
                    isEditable = false,
                )
            database.dao().insert(playlist)

            assertTrue(deleteStoredPlaylist(database, authenticatedRepository(engine), playlist.id).isFailure)

            assertEquals(listOf("/youtubei/v1/browse"), engine.requestHistory.map { it.url.encodedPath })
            assertTrue(database.dao().findPlaylistEntity(playlist.id) != null)
        }

    @Test
    fun unsuccessfulOwnershipLookupKeepsCachedPlaylist() =
        withDatabase { database ->
            val engine = MockEngine { respondJson("{}", HttpStatusCode.InternalServerError) }
            val playlist =
                PlaylistEntity(
                    id = "stored-server-error",
                    name = "Cached",
                    browseId = "VLPLservererror",
                    isEditable = true,
                )
            database.dao().insert(playlist)

            assertTrue(deleteStoredPlaylist(database, authenticatedRepository(engine), playlist.id).isFailure)

            assertTrue(engine.requestHistory.all { it.url.encodedPath == "/youtubei/v1/browse" })
            assertTrue(database.dao().findPlaylistEntity(playlist.id) != null)
        }

    @Test
    fun unsuccessfulSharedRemovalKeepsCachedPlaylist() =
        withDatabase { database ->
            val engine =
                MockEngine { request ->
                    when {
                        request.url.encodedPath.endsWith("/browse") -> {
                            respondJson("{}")
                        }

                        request.url.encodedPath.endsWith("/like/removelike") -> {
                            respondJson("{}", HttpStatusCode.InternalServerError)
                        }

                        else -> {
                            error("Unexpected request: ${request.url}")
                        }
                    }
                }
            val playlist = PlaylistEntity(id = "stored-failed-remove", name = "Cached", browseId = "VLPLfailed")
            database.dao().insert(playlist)

            assertTrue(deleteStoredPlaylist(database, authenticatedRepository(engine), playlist.id).isFailure)

            val requests = engine.requestHistory.map { it.url.encodedPath }
            assertEquals("/youtubei/v1/browse", requests.first())
            assertTrue(requests.drop(1).all { it == "/youtubei/v1/like/removelike" })
            assertTrue(database.dao().findPlaylistEntity(playlist.id) != null)
        }

    @Test
    fun accountSwitchDuringOwnershipLookupAbortsRemoval() =
        withDatabase { database ->
            lateinit var innerTube: InnerTube
            val engine =
                MockEngine { request ->
                    if (request.url.encodedPath.endsWith("/browse")) {
                        innerTube.cookie = "SAPISID=new-session"
                        respondJson("{}")
                    } else {
                        error("Account switch must abort before mutation: ${request.url}")
                    }
                }
            innerTube = authenticatedInnerTube(engine)
            val playlist = PlaylistEntity(id = "stored-switch", name = "Cached", browseId = "VLPLswitch")
            database.dao().insert(playlist)

            var cancelled = false
            try {
                deleteStoredPlaylist(database, YouTubeRepository(innerTube), playlist.id)
            } catch (_: CancellationException) {
                cancelled = true
            }

            assertTrue(cancelled)
            assertEquals(listOf("/youtubei/v1/browse"), engine.requestHistory.map { it.url.encodedPath })
            assertTrue(database.dao().findPlaylistEntity(playlist.id) != null)
        }

    @Test
    fun signedOutRemovalKeepsRemotePlaylistUntouched() =
        withDatabase { database ->
            val engine = MockEngine { error("Signed-out removal must not issue a request") }
            val playlist = PlaylistEntity(id = "stored-offline", name = "Cached", browseId = "VLPLoffline", isEditable = false)
            database.dao().insert(playlist)

            assertTrue(deleteStoredPlaylist(database, YouTubeRepository(InnerTube(HttpClient(engine))), playlist.id).isSuccess)

            assertTrue(engine.requestHistory.isEmpty())
            assertNull(database.dao().findPlaylistEntity(playlist.id))
        }

    @Test
    fun removeSongsFromStoredPlaylistRemovesFromRemoteAndLocalDatabase() =
        withDatabase { database ->
            val engine =
                MockEngine { request ->
                    when {
                        request.url.encodedPath.endsWith("/browse/edit_playlist") -> respondJson("{}")
                        else -> error("Unexpected request: ${request.url}")
                    }
                }
            val playlist =
                PlaylistEntity(id = "remote-1", name = "My Remote", browseId = "VLPLremote1", isEditable = true, remoteSongCount = 2)
            database.dao().insert(SongEntity(id = "song1", title = "Song 1"))
            database.dao().insert(SongEntity(id = "song2", title = "Song 2"))
            database.dao().insert(playlist)
            database.dao().insert(PlaylistSongMap(playlistId = "remote-1", songId = "song1", position = 0, setVideoId = "set1"))
            database.dao().insert(PlaylistSongMap(playlistId = "remote-1", songId = "song2", position = 1, setVideoId = "set2"))

            val result =
                removeSongsFromStoredPlaylist(
                    database,
                    authenticatedRepository(engine),
                    "remote-1",
                    listOf(createSongItem("song1", "Song 1", "set1")),
                )

            assertTrue(result.isSuccess)
            assertEquals(listOf("/youtubei/v1/browse/edit_playlist"), engine.requestHistory.map { it.url.encodedPath })
            val remaining = database.dao().playlistSongs("remote-1").first()
            assertEquals(1, remaining.size)
            assertEquals("song2", remaining[0].song.id)
            assertEquals(0, remaining[0].map.position)
            assertEquals(1, database.dao().findPlaylistEntity("remote-1")?.remoteSongCount)
        }

    @Test
    fun removeSongsFromStoredPlaylistResolvesMissingSetVideoIdFromDatabase() =
        withDatabase { database ->
            val engine =
                MockEngine { request ->
                    when {
                        request.url.encodedPath.endsWith("/browse/edit_playlist") -> respondJson("{}")
                        else -> error("Unexpected request: ${request.url}")
                    }
                }
            val playlist =
                PlaylistEntity(id = "remote-2", name = "My Remote 2", browseId = "PLremote2", isEditable = true, remoteSongCount = 2)
            database.dao().insert(SongEntity(id = "song1", title = "Song 1"))
            database.dao().insert(SongEntity(id = "song2", title = "Song 2"))
            database.dao().insert(playlist)
            database.dao().insert(PlaylistSongMap(playlistId = "remote-2", songId = "song1", position = 0, setVideoId = "set1"))
            database.dao().insert(PlaylistSongMap(playlistId = "remote-2", songId = "song2", position = 1, setVideoId = "set2"))

            val result =
                removeSongsFromStoredPlaylist(
                    database,
                    authenticatedRepository(engine),
                    "VLPLremote2",
                    listOf(createSongItem("song1", "Song 1", playlistSetVideoId = null)),
                )

            assertTrue(result.isSuccess)
            assertEquals(listOf("/youtubei/v1/browse/edit_playlist"), engine.requestHistory.map { it.url.encodedPath })
            val remaining = database.dao().playlistSongs("remote-2").first()
            assertEquals(1, remaining.size)
            assertEquals("song2", remaining[0].song.id)
        }

    @Test
    fun removeSongsFromStoredPlaylistOnLocalPlaylistNeverCallsNetwork() =
        withDatabase { database ->
            val engine = MockEngine { error("Local playlist removal must not issue network request") }
            val playlist = PlaylistEntity(id = "LP1", name = "Local", isLocal = true, browseId = null)
            database.dao().insert(SongEntity(id = "song1", title = "Song 1"))
            database.dao().insert(playlist)
            database.dao().insert(PlaylistSongMap(playlistId = "LP1", songId = "song1", position = 0, setVideoId = null))

            val result =
                removeSongsFromStoredPlaylist(
                    database,
                    authenticatedRepository(engine),
                    "LP1",
                    listOf(createSongItem("song1", "Song 1", null)),
                )

            assertTrue(result.isSuccess)
            assertTrue(engine.requestHistory.isEmpty())
            assertTrue(
                database
                    .dao()
                    .playlistSongs("LP1")
                    .first()
                    .isEmpty(),
            )
        }

    @Test
    fun removeSongsFromStoredPlaylistAbortsLocalDeletionWhenRemoteFails() =
        withDatabase { database ->
            val engine =
                MockEngine { request ->
                    when {
                        request.url.encodedPath.endsWith("/browse/edit_playlist") -> {
                            respondJson("{}", HttpStatusCode.InternalServerError)
                        }

                        else -> {
                            error("Unexpected request: ${request.url}")
                        }
                    }
                }
            val playlist =
                PlaylistEntity(id = "remote-fail", name = "Remote Fail", browseId = "VLPLfail", isEditable = true, remoteSongCount = 2)
            database.dao().insert(SongEntity(id = "song1", title = "Song 1"))
            database.dao().insert(SongEntity(id = "song2", title = "Song 2"))
            database.dao().insert(playlist)
            database.dao().insert(PlaylistSongMap(playlistId = "remote-fail", songId = "song1", position = 0, setVideoId = "set1"))
            database.dao().insert(PlaylistSongMap(playlistId = "remote-fail", songId = "song2", position = 1, setVideoId = "set2"))

            val result =
                removeSongsFromStoredPlaylist(
                    database,
                    authenticatedRepository(engine),
                    "remote-fail",
                    listOf(createSongItem("song1", "Song 1", "set1")),
                )

            assertTrue(result.isFailure)
            assertEquals(listOf("/youtubei/v1/browse/edit_playlist"), engine.requestHistory.map { it.url.encodedPath })
            val remaining = database.dao().playlistSongs("remote-fail").first()
            assertEquals(2, remaining.size)
            assertEquals(2, database.dao().findPlaylistEntity("remote-fail")?.remoteSongCount)
        }

    private fun createSongItem(
        id: String,
        title: String,
        playlistSetVideoId: String?,
    ): SongItem =
        SongItem(
            id = id,
            title = title,
            thumbnail = null,
            artists = emptyList(),
            album = null,
            playlistSetVideoId = playlistSetVideoId,
        )

    private fun authenticatedRepository(engine: MockEngine): YouTubeRepository = YouTubeRepository(authenticatedInnerTube(engine))

    private fun authenticatedInnerTube(engine: MockEngine): InnerTube =
        InnerTube(
            HttpClient(engine) {
                install(ContentNegotiation) {
                    json(Json { ignoreUnknownKeys = true })
                }
            },
            retryDelay = {},
        ).apply {
            cookie = "SAPISID=session"
            visitorData = "visitor-data"
            dataSyncId = "channel-sync-id"
            authUser = "0"
            useLoginForBrowse = true
        }

    private fun withDatabase(block: suspend (MusicDatabase) -> Unit) =
        runBlocking {
            val path = Files.createTempFile("metrolist-playlist-mutation", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            LibraryDeletionTracker.clear()
            try {
                block(database)
            } finally {
                LibraryDeletionTracker.clear()
                database.close()
                Files.deleteIfExists(path)
            }
        }

    private fun MockRequestHandleScope.respondJson(
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
    ) = respond(
        content = body,
        status = status,
        headers = headersOf(HttpHeaders.ContentType, "application/json"),
    )
}
