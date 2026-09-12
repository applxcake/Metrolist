package com.metrolist.shared.ui.mobile

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MobileBrowseDestinationTest {
    @Test
    fun localPlaylistDoesNotBecomeRemoteBrowseRequest() {
        assertNull(PlaylistItem("LP12345678", "Local", null).mobileBrowseDestination())
    }

    @Test
    fun youtubePlaylistUsesBrowsePrefix() {
        assertEquals("VLPL123", PlaylistItem("PL123", "Remote", null).mobileBrowseDestination()?.id)
    }

    @Test
    fun albumKeepsItsBrowseId() {
        assertEquals("MPRE123", AlbumItem("MPRE123", "Album", null, emptyList()).mobileBrowseDestination()?.id)
    }

    @Test
    fun podcastKeepsItsBrowseId() {
        assertEquals("MPSP123", PodcastItem("MPSP123", "Podcast", null, "Author").mobileBrowseDestination()?.id)
    }
}
