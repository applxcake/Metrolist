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
                repeatMode = 0,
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
}
