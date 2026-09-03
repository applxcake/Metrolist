package com.metrolist.shared.model

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class RadioQueuePolicyTest {
    @Test
    fun repeatedRadioQueuesCanVaryWithoutLosingSongs() {
        val songs = listOf(song("a"), song("b"), song("c"), song("d"))
        val varied = varyRadioRecommendations(songs, Random(1))

        assertNotEquals(songs, varied)
        assertEquals(songs.toSet(), varied.toSet())
    }

    @Test
    fun recommendationsExcludeSeedBlockedAndDuplicateSongs() {
        val recommendations =
            buildRadioQueueRecommendations(
                songs = listOf(song("seed"), song("blocked"), song("one"), song("one"), song("two")),
                queuedSongIds = setOf("seed"),
                generatedQueueSourceTitle = "generated",
                isBlocked = { it.id == "blocked" },
            )

        assertEquals(listOf("one", "two"), recommendations.map(SongItem::id))
        assertTrue(recommendations.all { it.queueSourceTitle == "generated" })
    }

    @Test
    fun existingQueueSourceIsPreserved() {
        val recommendation = song("one").copy(queueSourceTitle = "existing")

        val result =
            buildRadioQueueRecommendations(
                songs = listOf(recommendation),
                queuedSongIds = emptySet(),
                generatedQueueSourceTitle = "generated",
                isBlocked = { false },
            )

        assertEquals("existing", result.single().queueSourceTitle)
    }

    @Test
    fun requestedChipIsTheOnlySelectedChip() {
        val chips =
            listOf(
                RadioQueueChip("all", "All", "playlist", null, isSelected = true),
                RadioQueueChip("familiar", "Familiar", "playlist", "params", isSelected = false),
            )

        val selected = chips.selectRadioQueueChip("familiar")

        assertEquals("familiar", selected.single(RadioQueueChip::isSelected).id)
    }

    private fun song(id: String) =
        SongItem(
            id = id,
            title = id,
            thumbnail = null,
            artists = emptyList(),
            album = null,
        )
}
