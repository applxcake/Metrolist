package com.metrolist.desktop.ui.screens

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals

class LocalCollectionPresentationTest {
    @Test
    fun filtersAndSortsUsingCollectionMetadata() {
        val songs = listOf(song("one", "Beta", "Second"), song("two", "Alpha", "First"))
        val metadata =
            mapOf(
                "one" to LocalCollectionMetadata(10, 20),
                "two" to LocalCollectionMetadata(20, 10),
            )

        assertEquals(listOf("two"), presentLocalCollection(songs, metadata, "first", LocalCollectionSort.NEWEST).map { it.id })
        assertEquals(listOf("two", "one"), presentLocalCollection(songs, metadata, "", LocalCollectionSort.NEWEST).map { it.id })
        assertEquals(listOf("one", "two"), presentLocalCollection(songs, metadata, "", LocalCollectionSort.SIZE).map { it.id })
    }

    private fun song(
        id: String,
        title: String,
        artist: String,
    ) = SongItem(id, title, null, listOf(ArtistTiny(null, artist)), null)
}
