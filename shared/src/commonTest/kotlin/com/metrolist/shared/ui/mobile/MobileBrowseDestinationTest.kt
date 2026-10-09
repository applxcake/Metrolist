package com.metrolist.shared.ui.mobile

import com.metrolist.shared.model.PlaylistItem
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
}
