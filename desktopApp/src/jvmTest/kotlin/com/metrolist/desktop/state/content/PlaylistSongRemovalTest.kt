package com.metrolist.desktop.state.content

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaylistSongRemovalTest {
    @Test
    fun bulkRemovalPreservesOccurrenceAndSongOnlyMatchingAcrossSections() {
        val random = Random(42)
        repeat(100) {
            fun song() =
                SongItem(
                    id = "song${random.nextInt(5)}",
                    title = "Title",
                    thumbnail = null,
                    artists = emptyList(),
                    album = null,
                    playlistSetVideoId = if (random.nextBoolean()) "occurrence${random.nextInt(10)}" else null,
                )
            val items: Map<String, List<YTItem>> = mapOf("first" to List(40) { song() }, "second" to List(40) { song() })
            val removals = List(40) { song() }
            val remaining = removals.toMutableList()
            val expected =
                items.mapValues { (_, songs) ->
                    songs.filter { item ->
                        item as SongItem
                        val index =
                            remaining.indexOfFirst { target ->
                                if (item.playlistSetVideoId != null && target.playlistSetVideoId != null) {
                                    item.playlistSetVideoId == target.playlistSetVideoId
                                } else {
                                    item.id == target.id
                                }
                            }
                        if (index >= 0) remaining.removeAt(index)
                        index < 0
                    }
                }
            assertEquals(expected, items.removePlaylistSongs(removals))
        }
    }
}
