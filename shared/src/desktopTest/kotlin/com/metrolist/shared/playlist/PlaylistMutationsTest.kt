package com.metrolist.shared.playlist

import com.metrolist.innertubex.InnerTube
import com.metrolist.shared.api.PlaylistRemovalFailedException
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.db.getDesktopDatabaseBuilder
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
