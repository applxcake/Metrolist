package com.metrolist.desktop.state.playback

import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopPlaybackLibraryTest {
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
                    loadPlaylists = {
                        val pending = if (++request == 1) old else current
                        withContext(NonCancellable) { pending.await() }
                        playlists
                    },
                    containsSong = { _, _ -> true },
                )
            val song = SongItem(id = "song", title = "Song", artists = emptyList(), thumbnail = null, album = null)
            library.showAddToPlaylistSong = song
            library.fetchUserPlaylists(song)
            runCurrent()
            library.fetchUserPlaylists(song)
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
}
