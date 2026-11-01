package com.metrolist.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals

class CollectionSortTest {
    @Test
    fun completionDatesDetermineDownloadOrderRegardlessOfSourceOrder() {
        val oldest = song("oldest", "Z", "Z")
        val newest = song("newest", "A", "A")
        val middle = song("middle", "M", "M")
        val metadata = mapOf("oldest" to CollectionMeta(100, 1), "middle" to CollectionMeta(200, 1), "newest" to CollectionMeta(300, 1))
        for (source in listOf(listOf(middle, oldest, newest), listOf(newest, middle, oldest))) {
            assertEquals(listOf(newest, middle, oldest), source.presentCollection("", CollectionSort.NEWEST) { metadata[it.id] })
            assertEquals(
                listOf(oldest, middle, newest),
                source.presentCollection("", CollectionSort.NEWEST, SortDirection.ASCENDING) {
                    metadata[it.id]
                },
            )
        }
    }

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

    @Test
    fun mostPlayedUsesCountsBeyondTopHundredAndKeepsUnplayedSongs() {
        val songs = (0..110).map { song(it.toString(), "Track $it", "Artist") }
        val counts = songs.associate { it.id to CollectionMeta(0, 0, playCount = it.id.toInt()) }
        val sorted = songs.presentCollection("", CollectionSort.MOST_PLAYED) { counts[it.id] }
        assertEquals(songs.reversed(), sorted)
        assertEquals(
            listOf(songs[1], songs[10], songs[11]),
            songs.presentCollection("Track 1", CollectionSort.MOST_PLAYED, SortDirection.ASCENDING) { counts[it.id] }.take(3),
        )
        assertEquals(songs, songs.presentCollection("", CollectionSort.MOST_PLAYED) { null })
    }

    @Test
    fun directionReversesEveryCollectionCriterionAfterFiltering() {
        val songs = listOf(song("one", "Alpha", "Artist A"), song("two", "Beta", "Artist B"), song("three", "Other", "Different"))
        val meta = mapOf("one" to CollectionMeta(1, 10, 100, 2), "two" to CollectionMeta(2, 20, 200, 3))
        for (sort in CollectionSort.entries) {
            val ascending = songs.presentCollection("artist", sort, SortDirection.ASCENDING) { meta[it.id] }
            val descending = songs.presentCollection("artist", sort, SortDirection.DESCENDING) { meta[it.id] }
            assertEquals(listOf(songs[0], songs[1]), ascending)
            assertEquals(ascending.reversed(), descending)
        }
    }

    @Test
    fun collectionSearchMatchesEditedAndOriginalNames() {
        val edited =
            SongItem(
                "edited",
                "crime",
                null,
                listOf(ArtistTiny(null, "NewArtist")),
                null,
                customTitle = "crime",
                customArtist = "NewArtist",
                canonicalTitle = "dnd",
                canonicalArtists = listOf(ArtistTiny(null, "OldArtist")),
            )
        val songs = listOf(edited, song("other", "Unrelated", "Nobody"))
        val meta = mapOf("edited" to CollectionMeta(1, 1), "other" to CollectionMeta(2, 2))
        assertEquals(listOf("edited"), songs.presentCollection("crime", CollectionSort.NEWEST) { meta[it.id] }.map { it.id })
        assertEquals(listOf("edited"), songs.presentCollection("dnd", CollectionSort.NEWEST) { meta[it.id] }.map { it.id })
        assertEquals(listOf("edited"), songs.presentCollection("OldArtist", CollectionSort.NEWEST) { meta[it.id] }.map { it.id })
    }

    private fun song(
        id: String,
        title: String,
        artist: String,
    ) = SongItem(id, title, null, listOf(ArtistTiny(null, artist)), null)
}
