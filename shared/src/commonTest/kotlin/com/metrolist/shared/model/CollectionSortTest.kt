package com.metrolist.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals

class CollectionSortTest {
    @Test
    fun filtersAndSortsUsingCollectionMeta() {
        val songs = listOf(song("one", "Beta", "Second"), song("two", "Alpha", "First"))
        val meta =
            mapOf(
                "one" to CollectionMeta(10, 20),
                "two" to CollectionMeta(20, 10),
            )

        assertEquals(
            listOf("two"),
            songs.presentCollection("first", CollectionSort.NEWEST) { meta[it.id] }.map { it.id },
        )
        assertEquals(
            listOf("two", "one"),
            songs.presentCollection("", CollectionSort.NEWEST) { meta[it.id] }.map { it.id },
        )
        assertEquals(
            listOf("one", "two"),
            songs.presentCollection("", CollectionSort.SIZE) { meta[it.id] }.map { it.id },
        )
    }

    @Test
    fun newestAndOldestSortRespectsNullMeta() {
        val songs = listOf(song("a", "Z", "Z"), song("b", "A", "A"))
        val meta = mapOf("a" to CollectionMeta(100, 1))

        assertEquals(
            listOf("a", "b"),
            songs.presentCollection("", CollectionSort.NEWEST) { meta[it.id] }.map { it.id },
        )
        assertEquals(
            listOf("a", "b"),
            songs.presentCollection("", CollectionSort.OLDEST) { meta[it.id] }.map { it.id },
        )
    }

    private fun song(
        id: String,
        title: String,
        artist: String,
    ) = SongItem(id, title, null, listOf(ArtistTiny(null, artist)), null)
}
