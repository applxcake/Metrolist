package com.metrolist.android.playback

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import org.junit.Assert.assertEquals
import org.junit.Test

class QueueSongSynchronizationTest {
    @Test
    fun updatesExternalSongsWithoutChangingQueueOrder() {
        val originalFirst = song("first")
        val originalSecond = song("second")
        val updatedSecond = originalSecond.copy(title = "Updated")

        assertEquals(
            listOf(originalFirst, updatedSecond),
            synchronizeQueueSongsById(
                currentSongs = listOf(originalFirst, originalSecond),
                externalSongsByResourceKey = mapOf("external-second" to updatedSecond),
                timelineItems =
                    listOf(
                        QueueTimelineItem("first", null),
                        QueueTimelineItem("second", "external-second"),
                    ),
            ),
        )
    }

    @Test
    fun insertsSongsOwnedByMediaSessionInTimelineOrder() {
        assertEquals(
            listOf(song("new"), song("existing")),
            synchronizeQueueSongsById(
                currentSongs = listOf(song("existing")),
                externalSongsByResourceKey = mapOf("external-new" to song("new")),
                timelineItems =
                    listOf(
                        QueueTimelineItem("new", "external-new"),
                        QueueTimelineItem("existing", null),
                    ),
            ),
        )
    }

    @Test
    fun waitsWhenTimelineContainsAnUnknownSong() {
        assertEquals(
            null,
            synchronizeQueueSongsById(
                currentSongs = listOf(song("existing")),
                externalSongsByResourceKey = emptyMap(),
                timelineItems = listOf(QueueTimelineItem("unknown", null), QueueTimelineItem("existing", null)),
            ),
        )
    }

    @Test
    fun preservesDuplicateSongOccurrences() {
        val first = song("duplicate").copy(title = "First")
        val second = song("duplicate").copy(title = "Second")

        assertEquals(
            listOf(first, second),
            synchronizeQueueSongsById(
                currentSongs = listOf(first, second),
                externalSongsByResourceKey = emptyMap(),
                timelineItems = listOf(QueueTimelineItem("duplicate", null), QueueTimelineItem("duplicate", null)),
            ),
        )
    }

    private fun song(id: String) =
        SongItem(
            id = id,
            title = id,
            thumbnail = null,
            artists = listOf(ArtistTiny("artist", "Artist")),
            album = null,
        )
}
