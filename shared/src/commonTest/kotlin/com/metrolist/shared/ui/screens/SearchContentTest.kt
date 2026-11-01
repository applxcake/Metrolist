package com.metrolist.shared.ui.screens

import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchContentTest {
    @Test
    fun topResultHidesMainArtistAndKeepsFeaturedArtists() {
        val mainArtist = ArtistItem("main", "Main Artist", null, channelId = "channel")
        val featured = ArtistTiny("featured", "Featured Artist")
        val sameName = ArtistTiny("different", "Main Artist")
        val artists =
            listOf(
                featured,
                ArtistTiny("main", "Alternate Name"),
                ArtistTiny("channel", "Channel Name"),
                ArtistTiny(null, " main artist "),
                ArtistTiny("", "Main Artist"),
                sameName,
            )
        val song = SongItem("song", "Song", null, artists, null, duration = 120, playCountText = "100 plays")

        assertEquals(listOf(featured, sameName), song.topResultArtists(mainArtist))
        assertEquals(emptyList(), song.copy(artists = listOf(ArtistTiny("main", "Main Artist"))).topResultArtists(mainArtist))
        assertEquals(listOf(featured), song.copy(artists = listOf(featured)).topResultArtists(mainArtist))
        assertEquals(emptyList(), song.copy(artists = emptyList()).topResultArtists(mainArtist))
    }
}
