package com.metrolist.android.playback

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class WidgetPlaybackStateTest {
    @Before
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @After
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun dismissalClearsMetadataArtworkAndTransportEvenBeforePlayerFlowsReset() {
        val state = playbackWidgetState(null, true, true, 200_000, 90_000, "Idle", "Choose music")
        assertEquals("Idle", state.title)
        assertEquals("Choose music", state.artist)
        assertNull(state.artworkUri)
        assertFalse(state.isPlaying)
        assertFalse(state.isLiked)
        assertEquals(0L, state.duration)
        assertEquals(0L, state.currentPosition)
    }

    @Test
    fun pausingPreservesMetadataArtworkLikeAndProgress() {
        val song = SongItem("id", "Title", "artwork", listOf(ArtistTiny(null, "Artist")), null)
        val state = playbackWidgetState(song, false, true, 200_000, 90_000, "Idle", "Choose music")
        assertEquals("Title", state.title)
        assertEquals("Artist", state.artist)
        assertEquals("artwork", state.artworkUri)
        assertFalse(state.isPlaying)
        assertEquals(true, state.isLiked)
        assertEquals(200_000L, state.duration)
        assertEquals(90_000L, state.currentPosition)
    }
}
