package com.metrolist.android.playlistimport

import com.metrolist.shared.playlistimport.PlaylistImportManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistImportPreparationStoreTest {
    @Test
    fun providerReferencesWithMetadataDoNotRejectAnAndroidPlaylist() {
        val providerTracks =
            listOf(
                PlaylistImportManager.CsvTrack("Song", "Artist", null, "spotify:track:abc"),
                PlaylistImportManager.CsvTrack("Song", "Artist", null, "https://music.apple.com/us/song/example/123"),
                PlaylistImportManager.CsvTrack("Song", "Artist", null, "https://www.deezer.com/track/456"),
            )

        assertFalse(containsAndroidInaccessibleReference(providerTracks))
        assertTrue(
            containsAndroidInaccessibleReference(
                listOf(PlaylistImportManager.CsvTrack("Song", "Artist", null, "file:///music/song.mp3")),
            ),
        )
        assertTrue(
            containsAndroidInaccessibleReference(
                listOf(PlaylistImportManager.CsvTrack("", "", null, "https://www.deezer.com/track/456")),
            ),
        )
    }

    @Test
    fun successfulPreparationReplaysUntilDestinationFlowConsumesIt() {
        val store = PlaylistImportPreparationStore()
        val expected =
            PlaylistImportPreparationResult(
                requestId = "request-1",
                type = PlaylistImportPreparationType.SPOTIFY_TRACKS,
                result = Result.success("prepared"),
            )

        store.publish(expected)

        assertEquals("prepared", store.current("request-1")?.result?.getOrThrow())
        assertNull(store.current("stale-request"))
        assertEquals("prepared", store.current("request-1")?.result?.getOrThrow())

        store.replace(PlaylistImportPreparationType.IMPORT_DATA, Result.success("destination"))
        assertEquals(PlaylistImportPreparationType.IMPORT_DATA, store.current("request-1")?.type)
        assertEquals("destination", store.current("request-1")?.result?.getOrThrow())

        store.clear()
        assertNull(store.result.value)
        assertNull(store.current("request-1"))

        store.publish(expected.copy(requestId = "request-2"))
        assertEquals("prepared", store.current("request-2")?.result?.getOrThrow())
        store.clear("request-1")
        assertEquals("prepared", store.current("request-2")?.result?.getOrThrow())
        store.clear("request-2")
        assertNull(store.result.value)
    }
}
