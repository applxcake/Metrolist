package com.metrolist.shared.viewmodels

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeShuffleTest {
    @Test
    fun usesOnlyAlreadyLoadedPlayableItems() {
        val state =
            HomeViewModel.HomeUiState(
                quickPicks = listOf(song("quick")),
                albumCharts = listOf(AlbumItem("album", "Album", null, emptyList())),
                speedDialItems = listOf(EpisodeItem("episode", "Episode", null)),
                sections =
                    listOf(
                        HomeSection(
                            title = "Section",
                            items = listOf(PlaylistItem("playlist", "Playlist", null), song("section")),
                        ),
                    ),
                data = listOf(HomeSection("Raw", listOf(song("quick")))),
            )

        assertEquals(listOf("quick", "episode", "section"), state.loadedHomeSongs().map(SongItem::id))
    }

    private fun song(id: String) = SongItem(id, id, null, emptyList(), null)
}
