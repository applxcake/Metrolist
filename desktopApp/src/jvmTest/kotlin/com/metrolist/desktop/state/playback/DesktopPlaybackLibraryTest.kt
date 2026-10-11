package com.metrolist.desktop.state.playback

import com.metrolist.shared.api.PlaylistSongAlreadyPresentException
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopPlaybackLibraryTest {
    @Test
    fun playlistsAreUsableWhileMembershipIsStillLoading() =
        runTest {
            val membership = CompletableDeferred<Unit>()
            val playlists = listOf(PlaylistItem("VLplaylist", "Playlist", null, isEditable = true))
            val song = SongItem("song", "Song", null, emptyList(), null)
            val library =
                DesktopPlaybackLibrary(
                    scope = this,
                    database = { error("Injected loader") },
                    loadPlaylists = { _, _ -> playlists },
                    containsSong = { _, _ ->
                        membership.await()
                        true
                    },
                    addSong = { _, _, local ->
                        assertFalse(local)
                        Result.failure(PlaylistSongAlreadyPresentException())
                    },
                )
            library.showAddToPlaylistSong = song
            library.fetchUserPlaylists(song, signedIn = true)
            runCurrent()
            assertEquals(playlists, library.userPlaylists)
            assertFalse(library.isUserPlaylistsLoading)
            assertTrue(library.userPlaylistMembership.isEmpty())
            var result: Result<Unit>? = null
            library.addToPlaylist(playlists.single().id, song) { result = it }
            runCurrent()
            assertTrue(result?.isSuccess == true)
            library.dismissAddToPlaylist()
            membership.complete(Unit)
            runCurrent()
            assertTrue(library.userPlaylistMembership.isEmpty())
        }

    @Test
    fun albumAddsEveryTrackInOrderSkipsDuplicatesAndReportsFailures() =
        runTest {
            val songs =
                listOf("first", "existing", "last").map {
                    SongItem(id = it, title = it, artists = emptyList(), thumbnail = null, album = null)
                }
            val additions = mutableListOf<String>()
            var failLast = true
            val library =
                DesktopPlaybackLibrary(
                    scope = this,
                    database = { error("Injected actions do not use a database") },
                    loadPlaylists = { _, _ -> listOf(PlaylistItem("LPlocal", "Local", null, isEditable = true, isLocal = true)) },
                    containsSong = { _, songId -> songId == "first" },
                    addSong = { _, song, local ->
                        assertTrue(local)
                        additions += song.id
                        when {
                            song.id == "existing" -> Result.failure(PlaylistSongAlreadyPresentException())
                            song.id == "last" && failLast -> Result.failure(IllegalStateException())
                            else -> Result.success(Unit)
                        }
                    },
                )
            library.showAddToPlaylistSongs = songs
            library.fetchUserPlaylists(songs, signedIn = false)
            runCurrent()
            assertTrue(library.userPlaylistMembership.isEmpty(), "One existing track must not disable an album addition")
            var result: Result<Unit>? = null
            library.addToPlaylist("LPlocal", songs) { result = it }
            runCurrent()
            assertTrue(result?.isFailure == true)
            assertEquals(songs.map { it.id }, additions)
            failLast = false
            additions.clear()
            library.addToPlaylist("LPlocal", songs) { result = it }
            runCurrent()
            assertTrue(result?.isSuccess == true)
            assertEquals(songs.map { it.id }, additions)
            library.dismissAddToPlaylist()
            assertTrue(library.showAddToPlaylistSongs.isEmpty())
        }

    @Test
    fun replacingAndDismissingRequestsCannotPublishStaleMembership() =
        runTest {
            val old = CompletableDeferred<Unit>()
            val current = CompletableDeferred<Unit>()
            val playlists = listOf(PlaylistItem("VLplaylist", "Playlist", null, isEditable = true))
            var request = 0
            val library =
                DesktopPlaybackLibrary(
                    scope = this,
                    database = { error("The injected loader does not use a database") },
                    loadPlaylists = { _, _ ->
                        val pending =
                            if (++request == 1) {
                                old
                            } else {
                                current
                            }
                        withContext(NonCancellable) { pending.await() }
                        playlists
                    },
                    containsSong = { _, _ -> true },
                )
            val song = SongItem(id = "song", title = "Song", artists = emptyList(), thumbnail = null, album = null)
            library.showAddToPlaylistSong = song
            library.fetchUserPlaylists(song, signedIn = true)
            runCurrent()
            library.fetchUserPlaylists(song, signedIn = true)
            runCurrent()
            old.complete(Unit)
            runCurrent()
            assertTrue(library.isUserPlaylistsLoading)
            assertTrue(library.userPlaylistMembership.isEmpty())
            current.complete(Unit)
            runCurrent()
            assertFalse(library.isUserPlaylistsLoading)
            assertEquals(setOf("playlist"), library.userPlaylistMembership)
            library.dismissAddToPlaylist()
            assertNull(library.showAddToPlaylistSong)
            assertFalse(library.isUserPlaylistsLoading)
        }

    @Test
    fun signedOutLoadsLocalPlaylistsAndAddsLocally() =
        runTest {
            val song = SongItem(id = "song", title = "Song", artists = emptyList(), thumbnail = null, album = null)
            val local = PlaylistItem("LPlocal", "Local", null, isEditable = true, isLocal = true)
            val signedInRequests = mutableListOf<Boolean>()
            val additions = mutableListOf<Triple<String, String, Boolean>>()
            val library =
                DesktopPlaybackLibrary(
                    scope = this,
                    database = { error("The injected actions do not use a database") },
                    loadPlaylists = { signedIn, _ ->
                        signedInRequests += signedIn
                        listOf(local)
                    },
                    containsSong = { _, _ -> false },
                    addSong = { id, selected, isLocal ->
                        additions += Triple(id, selected.id, isLocal)
                        Result.success(Unit)
                    },
                )
            library.showAddToPlaylistSong = song
            library.fetchUserPlaylists(song, signedIn = false)
            runCurrent()
            assertEquals(listOf(false), signedInRequests)
            assertEquals(listOf(local), library.userPlaylists)

            var result: Result<Unit>? = null
            library.addToPlaylist(local.id, song) { result = it }
            runCurrent()
            assertTrue(result?.isSuccess == true)
            assertEquals(listOf(Triple("LPlocal", "song", true)), additions)
        }

    @Test
    fun localPlaylistsStayUsableWhenTheRemoteListNeverLoads() =
        runTest {
            val song = SongItem(id = "song", title = "Song", artists = emptyList(), thumbnail = null, album = null)
            val local = PlaylistItem("LPlocal", "Local", null, isEditable = true, isLocal = true)
            val library =
                DesktopPlaybackLibrary(
                    scope = this,
                    database = { error("The injected loader does not use a database") },
                    loadPlaylists = { _, publishLocal ->
                        publishLocal(listOf(local))
                        awaitCancellation()
                    },
                    containsSong = { _, _ -> false },
                )
            library.showAddToPlaylistSong = song
            library.fetchUserPlaylists(song, signedIn = true)
            runCurrent()
            assertEquals(listOf(local), library.userPlaylists)
            assertFalse(library.isUserPlaylistsLoading)
            advanceTimeBy(60.seconds)
            runCurrent()
            assertEquals(listOf(local), library.userPlaylists)
            assertFalse(library.isUserPlaylistsLoading)
        }

    @Test
    fun hungAdditionFailsInsteadOfLockingThePicker() =
        runTest {
            val song = SongItem(id = "song", title = "Song", artists = emptyList(), thumbnail = null, album = null)
            val library =
                DesktopPlaybackLibrary(
                    scope = this,
                    database = { error("The injected actions do not use a database") },
                    addSong = { _, _, _ -> awaitCancellation() },
                )
            var result: Result<Unit>? = null
            library.addToPlaylist("LPlocal", song) { result = it }
            runCurrent()
            assertNull(result)
            advanceTimeBy(2.minutes)
            runCurrent()
            assertTrue(result?.isFailure == true)
        }

    @Test
    fun newlyCreatedLocalPlaylistCanReceiveQueueBeforePickerRefresh() =
        runTest {
            val songs = listOf("first", "second").map { SongItem(it, it, null, emptyList(), null) }
            val saved = mutableListOf<String>()
            val library =
                DesktopPlaybackLibrary(
                    scope = this,
                    database = { error("Injected actions do not use a database") },
                    addSong = { _, song, local ->
                        assertTrue(local)
                        saved += song.id
                        Result.success(Unit)
                    },
                )
            var result: Result<Unit>? = null
            library.addToPlaylist("LPnew", songs) { result = it }
            runCurrent()
            assertTrue(result?.isSuccess == true)
            assertEquals(listOf("first", "second"), saved)
        }
}
