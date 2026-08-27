package com.metrolist.shared.viewmodels

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.HomeSection
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeCacheSerializationTest {
    @Test
    fun roundTripsAlbumTypeThroughPolymorphicHomeSection() {
        val album =
            AlbumItem(
                id = "album-id",
                title = "Album",
                thumbnail = null,
                artists = emptyList(),
                type = "Album",
            )
        val state =
            HomeViewModel.HomeUiState(
                data = listOf(HomeSection(title = "Section", items = listOf(album))),
                newReleases = listOf(album),
            )

        assertEquals(
            state,
            homeCacheJson.decodeFromString<HomeViewModel.HomeUiState>(homeCacheJson.encodeToString(state)),
        )
    }
}
