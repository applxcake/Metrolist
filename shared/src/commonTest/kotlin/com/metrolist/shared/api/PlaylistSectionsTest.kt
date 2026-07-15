package com.metrolist.shared.api

import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaylistSectionsTest {
    @Test
    fun playlistSongsExcludesSuggestions() {
        val track = song("track")
        val continuedTrack = song("continued")
        val suggestion = song("suggestion")

        val sections = mapOf(
            "Tracks" to listOf(track),
            "Continuation" to listOf(continuedTrack),
            "Suggestions" to listOf(suggestion),
        )

        assertEquals(listOf(track, continuedTrack), sections.playlistSongs())
    }

    private fun song(id: String) = SongItem(
        id = id,
        title = id,
        thumbnail = null,
        artists = emptyList(),
        album = null,
    )
}
