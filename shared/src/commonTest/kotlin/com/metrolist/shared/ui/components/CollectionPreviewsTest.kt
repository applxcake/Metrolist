package com.metrolist.shared.ui.components

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.AlbumPage
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.navigation.AlbumArtworkSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CollectionPreviewsTest {
    @Test
    fun thinCardsRetainKnownMetadataBeforeNavigationWithoutRetainingSongs() {
        val artist = ArtistTiny("artist", "Artist")
        val album = AlbumItem("retained-preview", "Album", null, listOf(artist), year = "2026", type = "EP", songCount = 6, duration = 1200)
        val other = album.copy(id = "other-preview")
        CollectionPreviews.record(
            AlbumPage(
                album,
                listOf(SongItem("song", "Song", null, listOf(artist), album = null, duration = 200)),
                otherVersions = listOf(other),
            ),
        )
        val card = album.copy(artists = emptyList(), year = null, type = null, songCount = null, duration = null)
        var navigated = false
        AlbumArtworkSource(card, "card") {
            val preview = checkNotNull(CollectionPreviews.albumPage(album.id))
            assertEquals(album, preview.album)
            assertTrue(preview.songs.isEmpty())
            assertEquals(listOf(other), preview.otherVersions)
            navigated = true
        }.select()
        assertTrue(navigated)
        val updated = card.copy(songCount = 7, type = "Album")
        CollectionPreviews.record(updated)
        assertEquals(album.copy(songCount = 7, type = "Album"), CollectionPreviews.albumPage(album.id)?.album)
    }
}
