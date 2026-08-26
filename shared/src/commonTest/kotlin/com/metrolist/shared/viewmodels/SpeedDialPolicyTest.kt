package com.metrolist.shared.viewmodels

import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals

class SpeedDialPolicyTest {
    @Test
    fun freshApiRecommendationsReplaceLocalFallbacks() {
        val apiSong = song("api-song")
        val apiPlaylist = PlaylistItem("api-playlist", "", null)

        val result =
            speedDialRecommendations(
                apiQuickPicks = emptyList(),
                allApiSongs = listOf(apiSong),
                allApiItems = listOf(apiSong, apiPlaylist),
                keepListening = listOf(song("local-history")),
                quickPicks = listOf(song("local-picks")),
            )

        assertEquals(listOf("api-song", "api-playlist"), result.map { it.id })
    }

    @Test
    fun localRecommendationsRemainAnEmptyApiFallback() {
        val result =
            speedDialRecommendations(
                apiQuickPicks = emptyList(),
                allApiSongs = emptyList(),
                allApiItems = emptyList(),
                keepListening = listOf(song("local-history")),
                quickPicks = listOf(song("local-picks")),
            )

        assertEquals(listOf("local-history", "local-picks"), result.map { it.id })
    }

    private fun song(id: String) = SongItem(id, "", null, emptyList(), null)
}
