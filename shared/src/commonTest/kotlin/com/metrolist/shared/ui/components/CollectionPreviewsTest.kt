package com.metrolist.shared.ui.components

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CollectionPreviewsTest {
    @Test
    fun playlistPreviewMatchesWithOrWithoutBrowsePrefix() {
        val playlist = PlaylistItem(id = "VLPLpreview", title = "Preview", thumbnail = "https://example.invalid/cover")
        CollectionPreviews.record(playlist)

        assertEquals(playlist, CollectionPreviews.playlist("PLpreview"))
        assertEquals(playlist, CollectionPreviews.playlist("VLPLpreview"))
        assertNull(CollectionPreviews.album("PLpreview"))
    }

    @Test
    fun songsAreNotRecordedAndOldestPreviewsAreEvicted() {
        CollectionPreviews.record(SongItem("song-preview", "Song", null, emptyList(), null))
        assertNull(CollectionPreviews.album("song-preview"))

        val albums = (0 until 33).map { AlbumItem(id = "MPREb_evict_$it", title = "Album $it", thumbnail = null, artists = emptyList()) }
        albums.forEach(CollectionPreviews::record)

        assertNull(CollectionPreviews.album("MPREb_evict_0"))
        assertEquals(albums.last(), CollectionPreviews.album("MPREb_evict_32"))
    }
}
