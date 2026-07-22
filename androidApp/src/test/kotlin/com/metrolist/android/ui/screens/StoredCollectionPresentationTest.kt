package com.metrolist.android.ui.screens

import com.metrolist.shared.db.entities.CachedAudioEntity
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import org.junit.Assert.assertEquals
import org.junit.Test

class StoredCollectionPresentationTest {
    @Test
    fun searchAndMetadataSortPreserveSongIds() {
        val songs = listOf(song("one", "Beta", "Second"), song("two", "Alpha", "First"))
        val entries =
            mapOf(
                "one" to entry("one", cachedAt = 10, size = 20),
                "two" to entry("two", cachedAt = 20, size = 10),
            )

        assertEquals(listOf("two"), presentStoredSongs(songs, entries, "first", StoredCollectionSort.NEWEST).map { it.id })
        assertEquals(listOf("two", "one"), presentStoredSongs(songs, entries, "", StoredCollectionSort.NEWEST).map { it.id })
        assertEquals(listOf("one", "two"), presentStoredSongs(songs, entries, "", StoredCollectionSort.SIZE).map { it.id })
    }

    private fun song(
        id: String,
        title: String,
        artist: String,
    ) = SongItem(id, title, null, listOf(ArtistTiny(null, artist)), null)

    private fun entry(
        id: String,
        cachedAt: Long,
        size: Long,
    ) = CachedAudioEntity(
        songId = id,
        title = id,
        artist = id,
        filePath = "/tmp/$id",
        fileSize = size,
        cachedAt = cachedAt,
        lastAccessedAt = cachedAt,
        cacheLocation = "INTERNAL",
    )
}
