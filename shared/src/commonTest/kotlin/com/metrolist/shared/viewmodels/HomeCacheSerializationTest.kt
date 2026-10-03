package com.metrolist.shared.viewmodels

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.HomeSection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeCacheSerializationTest {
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
}
