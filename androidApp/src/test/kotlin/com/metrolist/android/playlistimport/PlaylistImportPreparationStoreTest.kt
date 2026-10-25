package com.metrolist.android.playlistimport

import com.metrolist.shared.playlistimport.ImportedPlaylistData
import com.metrolist.shared.playlistimport.PlaylistImportManager
import com.metrolist.shared.playlistimport.UniversalPlaylistParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistImportPreparationStoreTest {
    @Test
    fun csvPreparationRetainsRowsUntilMappingAndValidatesMappedReferences() {
        val data =
            UniversalPlaylistParser.prepareFile(
                "Album;Title;Artist;URL\nAlbum;Song;Artist;https://youtu.be/abcdefghijk",
                "playlist.csv",
                "Playlist",
                "File",
            )
        val store = PlaylistImportPreparationStore()
        store.publish(PlaylistImportPreparationResult("csv", PlaylistImportPreparationType.IMPORT_DATA, Result.success(data)))
        val retained = store.current("csv")!!.result.getOrThrow() as ImportedPlaylistData
        val csv = retained.csv!!
        val tracks = csv.tracks(csv.guessMapping())
        assertEquals("Song", tracks.single().title)
        assertEquals("Album", tracks.single().album)
        assertFalse(containsAndroidInaccessibleReference(tracks))
        store.replaceImportData(retained.copy(tracks = tracks, csv = null))
        val mapped = store.current("csv")!!.result.getOrThrow() as ImportedPlaylistData
        assertNull(mapped.csv)
        assertEquals("abcdefghijk", mapped.tracks.single().videoId)
        assertTrue(containsAndroidInaccessibleReference(tracks.map { it.copy(videoId = null, directReference = "../song.mp3") }))
        store.clear("csv")
        assertNull(store.current("csv"))
    }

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

        val destination = ImportedPlaylistData("destination", emptyList(), source = "Spotify", sourcePlaylistCount = 2)
        store.replaceImportData(destination)
        assertEquals(PlaylistImportPreparationType.IMPORT_DATA, store.current("request-1")?.type)
        assertEquals(destination, store.current("request-1")?.result?.getOrThrow())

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
