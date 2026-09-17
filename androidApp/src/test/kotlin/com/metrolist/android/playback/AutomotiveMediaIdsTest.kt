package com.metrolist.android.playback

import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

class AutomotiveMediaIdsTest {
    @Test
    fun encodedIdsRoundTripReservedCharacters() {
        val rawId = "VL:playlist/id+with=characters"

        assertEquals(rawId, AutomotiveMediaIds.songId(AutomotiveMediaIds.song(rawId)))
        assertEquals(rawId, AutomotiveMediaIds.albumId(AutomotiveMediaIds.album(rawId)))
        assertEquals(rawId, AutomotiveMediaIds.artistId(AutomotiveMediaIds.artist(rawId)))
        assertEquals(rawId, AutomotiveMediaIds.localPlaylistId(AutomotiveMediaIds.localPlaylist(rawId)))
        assertEquals(rawId, AutomotiveMediaIds.youtubePlaylistId(AutomotiveMediaIds.youtubePlaylist(rawId)))
        assertEquals(rawId, AutomotiveMediaIds.pinnedLocalPlaylistId(AutomotiveMediaIds.pinnedLocalPlaylist(rawId)))
        assertEquals(rawId, AutomotiveMediaIds.pinnedYoutubePlaylistId(AutomotiveMediaIds.pinnedYoutubePlaylist(rawId)))
        assertEquals(rawId, AutomotiveMediaIds.pinnedAutoPlaylistId(AutomotiveMediaIds.pinnedAutoPlaylist(rawId)))
        assertEquals(
            AutomotiveMediaIds.QueueSong(12L, rawId),
            AutomotiveMediaIds.queueSong(AutomotiveMediaIds.queueSong(12L, rawId)),
        )
    }

    @Test
    fun decoderRejectsWrongOrMalformedType() {
        assertNull(AutomotiveMediaIds.albumId(AutomotiveMediaIds.song("song")))
        assertNull(AutomotiveMediaIds.songId("auto:song:not-valid-base64!"))
        assertNull(AutomotiveMediaIds.queueSong("auto:queue:-1:c29uZw"))
        assertNull(AutomotiveMediaIds.queueSong("auto:queue:not-an-index:c29uZw"))
        assertNull(AutomotiveMediaIds.queueSong("auto:queue:1:not-valid-base64!"))
    }

    @Test
    fun storedPlaylistsKeepLocalAndRemoteSourcesDistinct() {
        val local = PlaylistEntity(id = "LP1", name = "Local", isLocal = true)
        val legacyLocal = PlaylistEntity(id = "LP2", name = "Legacy local")
        val remote = PlaylistEntity(id = "stored", name = "Remote", browseId = "VLPLremote")

        assertEquals("LP1", AutomotiveMediaIds.localPlaylistId(automotiveStoredPlaylistMediaId(local)))
        assertEquals("LP2", AutomotiveMediaIds.localPlaylistId(automotiveStoredPlaylistMediaId(legacyLocal)))
        assertEquals("VLPLremote", AutomotiveMediaIds.youtubePlaylistId(automotiveStoredPlaylistMediaId(remote)))
    }

    @Test
    fun queueIdsFollowTheirOccurrenceAcrossEarlierRemovalAndReorder() {
        val queue = MusicQueue().apply { setQueue(listOf(song("duplicate"), song("other"), song("duplicate"))) }
        val selected = queue.state.value.entries[2]
        val mediaId = AutomotiveMediaIds.queueSong(selected.key, selected.song.id)

        assertEquals(2, automotiveQueueIndex(mediaId, queue.state.value.entries))
        queue.removeAt(setOf(0))
        assertEquals(1, automotiveQueueIndex(mediaId, queue.state.value.entries))
        queue.move(1, 0)
        assertEquals(0, automotiveQueueIndex(mediaId, queue.state.value.entries))
        assertNull(
            automotiveQueueIndex(
                AutomotiveMediaIds.queueSong(selected.key, "other"),
                queue.state.value.entries,
            ),
        )
        queue.removeAt(setOf(0))
        assertNull(automotiveQueueIndex(mediaId, queue.state.value.entries))
    }

    @Test
    fun pinnedPlaylistPlaybackHonorsConfiguredOrder() {
        val songs = listOf(song("a"), song("b"), song("c"), song("d"))
        val ordered = AutomotivePinnedPlaylistQueue("title", songs, shuffle = false)
        val shuffled = AutomotivePinnedPlaylistQueue("title", songs, shuffle = true)

        assertEquals(songs, automotivePinnedPlaylistSongs(ordered, Random(1)))
        assertEquals(songs.toSet(), automotivePinnedPlaylistSongs(shuffled, Random(1)).toSet())
    }

    @Test
    fun pagingHandlesBoundsAndOverflow() {
        val items = (0 until 10).toList()

        assertEquals(listOf(0, 1, 2), AutomotivePaging.page(items, page = 0, pageSize = 3))
        assertEquals(listOf(9), AutomotivePaging.page(items, page = 3, pageSize = 3))
        assertEquals(emptyList<Int>(), AutomotivePaging.page(items, page = 4, pageSize = 3))
        assertEquals(emptyList<Int>(), AutomotivePaging.page(items, page = Int.MAX_VALUE, pageSize = Int.MAX_VALUE))
        assertEquals(emptyList<Int>(), AutomotivePaging.page(items, page = -1, pageSize = 3))
        assertEquals(emptyList<Int>(), AutomotivePaging.page(items, page = 0, pageSize = 0))
    }

    private fun song(id: String) =
        SongItem(
            id = id,
            title = id,
            thumbnail = null,
            artists = emptyList(),
            album = null,
        )
}
