package com.metrolist.android.playback

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetPlaybackMapperTest {
    private val mapper =
        WidgetPlaybackMapper(
            notPlayingLabel = "Not playing",
            tapToPlayLabel = "Tap to play",
        )

    @Test
    fun mapsSongPresentationAndPrefersResolvedPlayerValues() {
        val presentation =
            mapper.map(
                WidgetPlaybackSnapshot(
                    song = song(thumbnail = "song-art", duration = 90),
                    isPlaying = true,
                    duration = 120_000L,
                    currentPosition = 30_000L,
                    artworkUrl = "resolved-art",
                    isLiked = true,
                ),
            )

        assertEquals("Song", presentation.title)
        assertEquals("Artist One, Artist Two", presentation.artist)
        assertEquals("resolved-art", presentation.artworkUri)
        assertTrue(presentation.isPlaying)
        assertTrue(presentation.isLiked)
        assertEquals(120_000L, presentation.duration)
        assertEquals(30_000L, presentation.currentPosition)
    }

    @Test
    fun mapsIdleStateWithoutSong() {
        val presentation =
            mapper.map(
                WidgetPlaybackSnapshot(
                    song = null,
                    isPlaying = false,
                    duration = 0L,
                    currentPosition = 0L,
                    artworkUrl = null,
                    isLiked = false,
                ),
            )

        assertEquals("Not playing", presentation.title)
        assertEquals("Tap to play", presentation.artist)
        assertNull(presentation.artworkUri)
        assertFalse(presentation.isPlaying)
        assertFalse(presentation.isLiked)
        assertEquals(0L, presentation.duration)
    }

    @Test
    fun fallsBackToSongDurationAndArtwork() {
        val presentation =
            mapper.map(
                WidgetPlaybackSnapshot(
                    song = song("song-art", 90),
                    isPlaying = false,
                    duration = 0L,
                    currentPosition = 12_000L,
                    artworkUrl = null,
                    isLiked = false,
                ),
            )

        assertEquals("song-art", presentation.artworkUri)
        assertEquals(90_000L, presentation.duration)
        assertEquals(12_000L, presentation.currentPosition)
    }

    private fun song(
        thumbnail: String,
        duration: Long,
    ) = SongItem(
        id = "song-id",
        title = "Song",
        thumbnail = thumbnail,
        artists =
            listOf(
                ArtistTiny("artist-1", "Artist One"),
                ArtistTiny("artist-2", "Artist Two"),
            ),
        album = null,
        duration = duration,
    )
}
