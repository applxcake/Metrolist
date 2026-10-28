package com.metrolist.desktop.state

import com.metrolist.desktop.state.content.forDesktopDiscovery
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.UserPlaylist
import com.metrolist.shared.viewmodels.HomeViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeStateFilterTest {
    @Test
    fun desktopDropsLocalPersonalizedFallbacks() {
        val local = SongItem("local", "Local", null, emptyList(), null)
        val api = SongItem("api", "API", null, emptyList(), null)
        val state = HomeViewModel.HomeUiState(quickPicks = listOf(local), forgottenFavorites = listOf(local))
        assertTrue(state.forDesktopDiscovery().quickPicks.isEmpty())
        assertTrue(state.forDesktopDiscovery().forgottenFavorites.isEmpty())
        val remote = state.copy(data = listOf(HomeSection("Favorites", listOf(api), browseId = "FEmusic_forgotten_favorites")))
        assertEquals(listOf(api), remote.forDesktopDiscovery().forgottenFavorites)
    }

    @Test
    fun desktopDropsLibraryDestinationsButPreservesExplicitSpeedDialPins() {
        val library = BrowseItem("FEmusic_library_landing", "Library", null)
        val discovery = BrowseItem("discovery", "Discovery", null)
        val chip = Chip("Library", browseId = library.id)
        val state =
            HomeViewModel.HomeUiState(
                data = listOf(HomeSection("Mixed", listOf(library, discovery))),
                chips = listOf(chip),
                selectedChip = chip,
                speedDialItems = listOf(library, discovery),
            )
        val filtered = state.forDesktopDiscovery()
        assertEquals(listOf(discovery), filtered.data?.single()?.items)
        assertEquals(listOf(discovery), filtered.speedDialItems)
        assertTrue(filtered.chips.isEmpty())
        assertEquals(null, filtered.selectedChip)
        assertEquals(listOf(library, discovery), state.copy(speedDialPinnedIds = listOf(library.id)).forDesktopDiscovery().speedDialItems)
    }

    @Test
    fun refreshedLibrarySnapshotExcludesPreviouslyUnknownLibraryShelf() {
        val shelf = HomeSection("Mine", listOf(PlaylistItem("VLowned", "Owned", null)), browseId = "unknown")
        val state = HomeViewModel.HomeUiState(data = listOf(shelf))
        assertEquals(listOf(shelf), state.forDesktopDiscovery().data)
        val refreshed = state.copy(userPlaylists = listOf(UserPlaylist("owned", "Owned", null, null)))
        assertTrue(
            refreshed
                .forDesktopDiscovery()
                .data
                .orEmpty()
                .isEmpty(),
        )
    }

    @Test
    fun desktopKeepsApiPersonalizedAndSpeedDialButRemovesLibrarySections() {
        val chartSong = SongItem("chart", "Chart", null, emptyList(), null)
        val quickPick = SongItem("quick", "Quick", null, emptyList(), null)
        val speedDialSong = SongItem("dial", "Dial", null, emptyList(), null)
        val discovery = HomeSection("Discovery", listOf(chartSong), browseId = "FEmusic_charts")
        val quickPicks = HomeSection("Quick picks", listOf(quickPick), browseId = "FEmusic_quickpicks", isPersonal = true)
        val library = HomeSection("From your library", listOf(chartSong), browseId = "FEmusic_library")
        val filtered =
            HomeViewModel
                .HomeUiState(
                    data = listOf(quickPicks, library),
                    discoverySections = listOf(discovery),
                    chips = listOf(Chip("All", "params")),
                    selectedChip = Chip("All", "params"),
                    quickPicks = listOf(quickPick),
                    speedDialItems = listOf(speedDialSong),
                    speedDialPinnedIds = listOf("dial"),
                ).forDesktopDiscovery()

        assertEquals(listOf(quickPicks, discovery), filtered.data)
        assertTrue(filtered.sections.isEmpty())
        assertEquals(listOf(chartSong), filtered.trending)
        assertEquals(listOf(quickPick), filtered.quickPicks)
        assertEquals(listOf(speedDialSong), filtered.speedDialItems)
        assertEquals(listOf("dial"), filtered.speedDialPinnedIds)
        assertEquals(listOf("All"), filtered.chips.map { it.title })
        assertEquals("All", filtered.selectedChip?.title)
    }

    @Test
    fun desktopKeepsApiListenAgainButExcludesLocalFallback() {
        val apiSong = SongItem("api", "API", null, emptyList(), null)
        val localSong = SongItem("local", "Local", null, emptyList(), null)
        val source = HomeSection("Listen again", listOf(apiSong), browseId = "FEmusic_listen_again_custom", params = "params")

        val remote = HomeViewModel.HomeUiState(data = listOf(source), keepListening = listOf(apiSong)).forDesktopDiscovery()
        assertEquals(listOf(apiSong), remote.keepListening)
        assertEquals(source, remote.data?.single())

        val local = HomeViewModel.HomeUiState(keepListening = listOf(localSong)).forDesktopDiscovery()
        assertTrue(local.keepListening.isEmpty())
    }
}
