package com.metrolist.shared.recognition

import com.metrolist.shared.db.entities.RecognitionHistory
import com.metrolist.shared.db.entities.toSongItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RecognitionSongItemTest {
    @Test
    fun resultWithoutYouTubeVideoIdReturnsNull() {
        assertNull(RecognitionResult(trackId = "track", title = "Title", artist = "Artist").toSongItem())
        assertNull(RecognitionResult(trackId = "track", title = "Title", artist = "Artist", youtubeVideoId = "").toSongItem())
    }

    @Test
    fun resultMapsRecognitionMetadataAndPrefersHqArtwork() {
        val song =
            RecognitionResult(
                trackId = "track",
                title = "Title",
                artist = "Artist",
                album = "Album",
                coverArtUrl = "standard",
                coverArtHqUrl = "hq",
                genre = "Genre",
                youtubeVideoId = "video",
            ).toSongItem()

        assertEquals("video", song?.id)
        assertEquals("Title", song?.title)
        assertEquals("hq", song?.thumbnail)
        assertEquals("Artist", song?.artists?.single()?.name)
        assertEquals("Album", song?.album?.name)
        assertEquals("Genre", song?.genre)
    }

    @Test
    fun historyUsesTheSameCanonicalMapping() {
        val history =
            RecognitionHistory(
                trackId = "track",
                title = "Title",
                artist = "Artist",
                album = "Album",
                coverArtUrl = "standard",
                genre = "Genre",
                youtubeVideoId = "video",
            )

        val song = history.toSongItem()
        assertEquals("video", song?.id)
        assertEquals("standard", song?.thumbnail)
        assertEquals("Album", song?.album?.name)
        assertEquals("Genre", song?.genre)
    }

    @Test
    fun historyWithoutYouTubeVideoIdReturnsNull() {
        assertNull(RecognitionHistory(trackId = "track", title = "Title", artist = "Artist").toSongItem())
    }
}
