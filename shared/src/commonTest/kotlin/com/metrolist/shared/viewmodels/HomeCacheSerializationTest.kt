package com.metrolist.shared.viewmodels

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeCacheSerializationTest {
    @Test
    fun startupSnapshotBoundsContinuedShelvesWithoutMutatingLiveContentOrPins() {
        val songs = (0 until 100).map { SongItem("song-$it", "Song $it", null, emptyList(), null) }
        val sections = (0 until 100).map { HomeSection(title = "Section $it", items = songs) }
        val selected = Chip(title = "Focus", params = "focus")
        val state =
            HomeViewModel.HomeUiState(
                data = sections,
                sections = sections,
                discoverySections = sections,
                quickPicks = songs,
                keepListening = songs,
                speedDialItems = songs,
                speedDialPinnedIds = listOf("song-99"),
                continuation = "page-101",
                selectedChip = selected,
                contentLocaleSignature = "fr:FR",
            )
        val snapshot = state.startupSnapshot()
        val restored = homeCacheJson.decodeFromString<HomeViewModel.HomeUiState>(homeCacheJson.encodeToString(snapshot))

        assertEquals(snapshot, restored)
        assertEquals(8, restored.data?.size)
        assertEquals(8, restored.sections.size)
        assertEquals(8, restored.discoverySections.size)
        assertTrue(restored.sections.all { it.items.size == 24 })
        assertEquals(24, restored.quickPicks.size)
        assertEquals(24, restored.keepListening.size)
        assertEquals(25, restored.speedDialItems.size)
        assertTrue(restored.speedDialItems.any { it.id == "song-99" })
        assertEquals(state.speedDialPinnedIds, restored.speedDialPinnedIds)
        assertEquals(selected, restored.selectedChip)
        assertEquals("fr:FR", restored.contentLocaleSignature)
        assertEquals(null, restored.continuation)
        assertEquals(100, state.data?.size)
        assertEquals("page-101", state.continuation)
        assertEquals(snapshot, snapshot.startupSnapshot())
    }

    @Test
    fun refreshedChipsKeepSelectedIdentityAndFilteredRequestAfterCacheRoundTrip() {
        val selected = Chip(title = "Podcasts", params = "podcasts", browseId = "FEmusic_home")
        val other = Chip(title = "Relax", params = "relax", browseId = "FEmusic_home")
        val responseChips = listOf(selected.copy(params = null), other)
        val state = HomeViewModel.HomeUiState(selectedChip = selected, chips = responseChips)
        val restored = homeCacheJson.decodeFromString<HomeViewModel.HomeUiState>(homeCacheJson.encodeToString(state))

        assertEquals(listOf(selected, other), homeChipsForSelection(responseChips, selected))
        assertEquals(listOf(selected, other), homeChipsForSelection(restored.chips, restored.selectedChip))
        assertEquals(responseChips, homeChipsForSelection(responseChips, null))
        assertEquals(null, homeContentForAllSelection(restored, null).selectedChip)
    }

    @Test
    fun selectedChipCacheWinsOverTheAllContentCache() {
        val chip = Chip(title = "Energy", params = "energy")
        val current = HomeViewModel.HomeUiState(selectedChip = chip)
        val all = HomeViewModel.HomeUiState()
        val selected = current.copy(error = "selected")

        assertEquals(selected, homeContentForCurrentSelection(current, all, selected))
        assertEquals(current, homeContentForCurrentSelection(current, all, selected.copy(selectedChip = null)))
    }

    @Test
    fun restoringAllWithoutCachedSnapshotClearsRestoredChip() {
        val restoredSelected =
            HomeViewModel.HomeUiState(
                selectedChip = Chip(title = "Energy", params = "energy"),
                error = "selected",
            )

        val pendingAll = homeContentForAllSelection(restoredSelected, null)

        assertEquals(
            restoredSelected.copy(selectedChip = null, isAllContentPending = true),
            pendingAll,
        )
        assertFalse(isCacheableAllContent(pendingAll))
        assertTrue(isCacheableAllContent(pendingAll.copy(isAllContentPending = false)))
    }

    @Test
    fun cachedHomeContentIsUsedOnlyForItsContentLocale() {
        val state = HomeViewModel.HomeUiState(contentLocaleSignature = "fr:FR")

        assertEquals(state, cachedHomeStateForLocale(state, "fr:FR"))
        assertEquals(null, cachedHomeStateForLocale(state, "de:DE"))
        assertEquals(null, cachedHomeStateForLocale(HomeViewModel.HomeUiState(), "fr:FR"))
    }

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

    @Test
    fun offlineSnapshotClearsBackgroundRevalidation() {
        val state = HomeViewModel.HomeUiState(isRevalidating = true, isRefreshing = true, isLoading = true)

        val offline = state.asOfflineSnapshot()

        assertFalse(offline.isRevalidating)
        assertFalse(offline.isRefreshing)
        assertFalse(offline.isLoading)
    }
}
