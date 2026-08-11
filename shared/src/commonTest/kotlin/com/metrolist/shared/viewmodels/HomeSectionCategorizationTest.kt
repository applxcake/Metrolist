package com.metrolist.shared.viewmodels

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeSectionCategorizationTest {
    @Test
    fun browseIdOnlyChipIsStillFilteredHome() {
        assertTrue(isFilteredHome(params = null, browseId = "FEmusic_moods_and_genres"))
        assertTrue(!isFilteredHome(params = null, browseId = "FEmusic_home"))
    }

    @Test
    fun mixedSpecializedSectionsKeepUnrepresentedItems() {
        val sections =
            listOf(
                HomeSection(
                    "Listen again",
                    listOf(song("song"), playlist("mix"), podcast("show")),
                    browseId = "FEmusic_listen_again",
                ),
                HomeSection(
                    "New releases",
                    listOf(album("album"), song("video")),
                    browseId = "FEmusic_new_releases_videos",
                ),
                HomeSection("Charts", listOf(playlist("chart")), browseId = "FEmusic_charts"),
            )

        val generic = uncategorizedHomeSections(sections)

        assertEquals(listOf("mix", "show"), generic[0].items.map { it.id })
        assertEquals(listOf("video"), generic[1].items.map { it.id })
        assertEquals(listOf("chart"), generic[2].items.map { it.id })
    }

    @Test
    fun fullyRepresentedSectionsAreNotRenderedTwice() {
        val sections =
            listOf(
                HomeSection(
                    "Quick picks",
                    listOf(song("quick")),
                    browseId = "FEmusic_quickpicks",
                ),
                HomeSection(
                    "Moods and genres",
                    listOf(BrowseItem("mood", "Chill")),
                    browseId = "FEmusic_moods_and_genres",
                ),
            )

        assertTrue(uncategorizedHomeSections(sections).isEmpty())
    }

    @Test
    fun uncategorizedArtistAndLocalizedFavoritesRemainVisible() {
        val sections =
            listOf(
                HomeSection("Artist spotlight", listOf(album("album")), browseId = "FEmusic_artist_channel"),
                HomeSection(
                    "Forgotten favourites",
                    listOf(song("song"), album("other-album")),
                    browseId = "FEmusic_forgotten_favorites",
                ),
                HomeSection("Today's hits", listOf(song("hit"))),
            )

        val generic = uncategorizedHomeSections(sections)

        assertEquals(listOf("Artist spotlight", "Forgotten favourites", "Today's hits"), generic.map { it.title })
        assertEquals(listOf("other-album"), generic[1].items.map { it.id })
    }

    private fun song(id: String) = SongItem(id, id, null, emptyList(), null)

    private fun album(id: String) = AlbumItem(id, id, null, emptyList())

    private fun playlist(id: String) = PlaylistItem(id, id, null)

    private fun podcast(id: String) = PodcastItem(id, id, null)
}
