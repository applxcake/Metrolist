package com.metrolist.android.models

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PersistPlayerStateTest {
    @Test
    fun persistenceOmitsSongDefaultsAndRoundTrips() {
        val song =
            SongItem(
                id = "song-id",
                title = "Song",
                thumbnail = null,
                artists = listOf(ArtistTiny(id = null, name = "Artist")),
                album = null,
            )
        val state =
            PersistPlayerState(
                playWhenReady = false,
                repeatMode = 1,
                shuffleModeEnabled = false,
                volume = 1f,
                currentPosition = 12_345L,
                currentMediaItemIndex = 0,
                playbackState = 1,
                queueSongs = listOf(song),
            )

        val encoded = playbackPersistenceJson.encodeToString(PersistPlayerState.serializer(), state)

        assertFalse(encoded.contains("\"endpointParams\""))
        assertFalse(encoded.contains("\"isExplicit\""))
        assertFalse(encoded.contains("\"radioQueueChips\""))
        assertEquals(state, playbackPersistenceJson.decodeFromString(PersistPlayerState.serializer(), encoded))
    }

    @Test
    fun persistencePreservesQueueRestorationMetadata() {
        val song1 = SongItem(id = "s1", title = "Song 1", thumbnail = null, artists = emptyList(), album = null)
        val song2 = SongItem(id = "s2", title = "Song 2", thumbnail = null, artists = emptyList(), album = null)
        val state =
            PersistPlayerState(
                playWhenReady = false,
                repeatMode = 2,
                shuffleModeEnabled = true,
                volume = 1f,
                currentPosition = 45_000L,
                currentMediaItemIndex = 1,
                playbackState = 1,
                queueSongs = listOf(song1, song2),
                queueTitle = "My Queue",
                radioQueue = true,
                radioQueueSeedSongId = "s1",
                radioQueueFinite = true,
                queueSessionId = 999L,
            )

        val encoded = playbackPersistenceJson.encodeToString(PersistPlayerState.serializer(), state)
        val restored = playbackPersistenceJson.decodeFromString(PersistPlayerState.serializer(), encoded)

        assertEquals(state, restored)
        assertEquals(1, restored.currentMediaItemIndex)
        assertEquals(45_000L, restored.currentPosition)
        assertEquals(listOf("s1", "s2"), restored.queueSongs.map { it.id })
    }
}
