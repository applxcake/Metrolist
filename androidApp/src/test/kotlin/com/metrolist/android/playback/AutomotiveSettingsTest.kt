package com.metrolist.android.playback

import com.metrolist.shared.settings.AutomotivePinnedPlaylist
import com.metrolist.shared.settings.AutomotivePlaylistSource
import com.metrolist.shared.settings.MAX_AUTOMOTIVE_PINNED_PLAYLISTS
import com.metrolist.shared.settings.normalizeAutomotivePinnedPlaylists
import org.junit.Assert.assertEquals
import org.junit.Test

class AutomotiveSettingsTest {
    @Test
    fun pinnedPlaylistsPreserveOrderDeduplicateAndRespectLimit() {
        val playlists =
            (0..MAX_AUTOMOTIVE_PINNED_PLAYLISTS).map { index ->
                AutomotivePinnedPlaylist(
                    source = AutomotivePlaylistSource.LOCAL,
                    id = "playlist-$index",
                    title = "Playlist $index",
                )
            }

        val normalized = normalizeAutomotivePinnedPlaylists(listOf(playlists.first()) + playlists)

        assertEquals(playlists.take(MAX_AUTOMOTIVE_PINNED_PLAYLISTS), normalized)
    }
}
