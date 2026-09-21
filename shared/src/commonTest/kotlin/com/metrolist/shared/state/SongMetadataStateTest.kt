package com.metrolist.shared.state

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals

class SongMetadataStateTest {
    @Test
    fun clearedOverrideBridgesStaleItemWithoutMaskingNewMetadata() {
        val oldArtists = listOf(ArtistTiny("old", "Old artist"))
        val freshArtists = listOf(ArtistTiny("fresh", "Fresh artist"))
        val reset =
            SongDisplayMetadata(
                canonicalTitle = "Fresh title",
                canonicalArtists = freshArtists,
                customTitle = null,
                customArtist = null,
                replacedCanonicalTitle = "Old title",
                replacedCanonicalArtists = oldArtists,
            )
        val stale =
            SongItem(
                id = "song",
                title = "Edited title",
                thumbnail = null,
                artists = listOf(ArtistTiny("old", "Edited artist")),
                album = null,
                customTitle = "Edited title",
                customArtist = "Edited artist",
                canonicalTitle = "Old title",
                canonicalArtists = oldArtists,
            )
        val newer = SongItem("song", "Newest title", null, listOf(ArtistTiny("newest", "Newest artist")), null)

        assertEquals("Fresh title", stale.withStoredMetadata(reset).title)
        assertEquals(
            "Fresh artist",
            stale
                .withStoredMetadata(reset)
                .artists
                .single()
                .name,
        )
        assertEquals("Newest title", newer.withStoredMetadata(reset).title)
        assertEquals(
            "Newest artist",
            newer
                .withStoredMetadata(reset)
                .artists
                .single()
                .name,
        )
    }
}
