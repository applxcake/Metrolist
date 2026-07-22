package com.metrolist.android.viewmodels

import com.metrolist.android.data.HistoryEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryPresentationTest {
    @Test
    fun searchMatchesMetadataAndSortsWithoutChangingStableIds() {
        val entries =
            listOf(
                entry(1, "Beta", "Artist Two", "Album", playedAt = 20, playTime = 5),
                entry(2, "Alpha", "Artist One", null, playedAt = 10, playTime = 50),
            )

        assertEquals(listOf(2L), presentHistory(entries, "artist one", HistorySortMode.NEWEST).map { it.id })
        assertEquals(listOf(2L, 1L), presentHistory(entries, "", HistorySortMode.TITLE).map { it.id })
        assertEquals(listOf(2L, 1L), presentHistory(entries, "", HistorySortMode.PLAY_TIME).map { it.id })
    }

    private fun entry(
        id: Long,
        title: String,
        artists: String,
        album: String?,
        playedAt: Long,
        playTime: Long,
    ) = HistoryEntry(id, "song-$id", title, artists, album, null, playTime, null, playedAt, "LOCAL", null)
}
