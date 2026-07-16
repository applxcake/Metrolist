package com.metrolist.shared.viewmodels

import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SpeedDialPolicyTest {
    @Test
    fun recommendationsUseStablePrecedenceAndDeduplicate() {
        val recommendations =
            speedDialRecommendations(
                apiQuickPicks = listOf(song("api")),
                allApiSongs = listOf(song("api"), song("all")),
                keepListening = listOf(song("keep")),
                quickPicks = listOf(song("quick")),
                allApiItems = listOf(song("other")),
            )

        assertEquals(listOf("api", "all", "keep", "quick", "other"), recommendations.map { it.id })
    }

    @Test
    fun pinnedItemsLeadRecommendationsAndResultIsLimited() {
        val pinned = listOf(song("pinned"), song("duplicate"))
        val recommendations = listOf(song("duplicate")) + (0..30).map { song("item-$it") }

        val result = mergeSpeedDialItems(pinned, recommendations)

        assertEquals(SPEED_DIAL_ITEM_LIMIT, result.size)
        assertEquals(listOf("pinned", "duplicate"), result.take(2).map { it.id })
        assertEquals(result.size, result.map { it.id }.distinct().size)
    }

    @Test
    fun surpriseIsAlwaysVisibleWhenPinned() {
        assertTrue(shouldShowSpeedDialSurprise(mediaItemCount = 0, isPinned = true))
        assertTrue(shouldShowSpeedDialSurprise(mediaItemCount = 8, isPinned = true))
    }

    @Test
    fun unpinnedSurpriseKeepsNineItemThreshold() {
        assertFalse(shouldShowSpeedDialSurprise(mediaItemCount = 8, isPinned = false))
        assertTrue(shouldShowSpeedDialSurprise(mediaItemCount = 9, isPinned = false))
    }

    private fun song(id: String) = SongItem(id, id, null, emptyList(), null)
}
