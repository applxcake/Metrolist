package com.metrolist.desktop.state.content

import com.metrolist.desktop.state.app.AppState
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class PlaylistReorderTest {
    @Test
    fun retainedReorderActionAfterPlaylistRefreshIsANoOp() {
        Dispatchers.setMain(StandardTestDispatcher())
        val song = SongItem("removed", "Title", null, emptyList(), null, playlistSetVideoId = "occurrence")
        try {
            PlaylistAlbumState.selectedPlaylistId = "playlist"
            PlaylistAlbumState.playlistData = emptyMap()
            PlaylistAlbumState.moveSong(song, -1)
            PlaylistAlbumState.moveSong(song, 1)
            assertEquals(emptyMap(), PlaylistAlbumState.playlistData)

            val replacement = mapOf("songs" to listOf(song.copy(id = "other", playlistSetVideoId = "other-occurrence")))
            PlaylistAlbumState.playlistData = replacement
            PlaylistAlbumState.moveSong(song, 1)
            assertEquals(replacement, PlaylistAlbumState.playlistData)
        } finally {
            PlaylistAlbumState.selectedPlaylistId = null
            PlaylistAlbumState.playlistData = emptyMap()
            AppState.scope.coroutineContext.cancelChildren()
            Dispatchers.resetMain()
        }
    }
}
