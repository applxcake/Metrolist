package com.metrolist.android.data

import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.SongArtistMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.SongItem
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayHistorySongMergeTest {
    @Test
    fun skeletalHomeSongDoesNotOverwriteStoredMetadata() {
        val timestamp = LocalDateTime(2026, 8, 30, 12, 0)
        val stored =
            SongEntity(
                id = "song",
                title = "Stored title",
                duration = 245,
                thumbnailUrl = "stored.jpg",
                albumId = "album",
                albumName = "Stored album",
                explicit = true,
                year = 2026,
                date = timestamp,
                dateModified = timestamp,
                liked = true,
                likedDate = timestamp,
                totalPlayTime = 123_456L,
                inLibrary = timestamp,
                dateDownload = timestamp,
                isLocal = true,
                libraryAddToken = "add",
                libraryRemoveToken = "remove",
                lyricsOffset = 250,
                romanizeLyrics = false,
                isDownloaded = true,
                isUploaded = true,
                isVideo = true,
                isEpisode = true,
                playbackPosition = 42_000L,
                uploadEntityId = "upload",
                isCached = true,
            )
        val homeSong =
            SongItem(
                id = "song",
                title = "Home title",
                thumbnail = null,
                artists = emptyList(),
                album = null,
            )

        assertEquals(stored, mergeHistorySong(stored, homeSong))
    }

    @Test
    fun newHistorySongKeepsAvailablePlaybackMetadata() {
        val played =
            SongItem(
                id = "song",
                title = "Song",
                thumbnail = "cover.jpg",
                artists = emptyList(),
                album = AlbumTiny("album", "Album"),
                duration = 180,
                isExplicit = true,
                libraryAddToken = "add",
                libraryRemoveToken = "remove",
                musicVideoType = "MUSIC_VIDEO_TYPE_OMV",
                isUploaded = true,
                isLocal = true,
                uploadEntityId = "upload",
                year = 2025,
            )

        assertEquals(
            SongEntity(
                id = "song",
                title = "Song",
                duration = 180,
                thumbnailUrl = "cover.jpg",
                albumId = "album",
                albumName = "Album",
                explicit = true,
                year = 2025,
                isLocal = true,
                libraryAddToken = "add",
                libraryRemoveToken = "remove",
                isUploaded = true,
                isVideo = true,
                uploadEntityId = "upload",
            ),
            mergeHistorySong(existing = null, played = played),
        )
    }

    @Test
    fun idlessArtistsUseStablePerSongIds() {
        assertEquals("artist", historyArtistId("song", 0, "artist"))
        assertEquals("LH:song:0", historyArtistId("song", 0, null))
        assertEquals("LH:song:0", historyArtistId("song", 0, ""))
        assertEquals("LH:other:0", historyArtistId("other", 0, null))
    }

    @Test
    fun artistPlaceholderMapsAreOnlyRemovedWhenReplaced() {
        val legacy = SongArtistMap("song", "unknown", 0)
        val synthetic = SongArtistMap("song", "LH:song:0", 0)

        assertEquals(emptyList<SongArtistMap>(), obsoleteHistoryArtistMaps("song", emptySet(), listOf(legacy, synthetic)))
        assertEquals(
            listOf(legacy, synthetic),
            obsoleteHistoryArtistMaps("song", setOf("real-artist"), listOf(legacy, synthetic)),
        )
        assertEquals(
            listOf(legacy),
            obsoleteHistoryArtistMaps("song", setOf("LH:song:0"), listOf(legacy, synthetic)),
        )
    }

    @Test
    fun idlessHomeArtistReusesMatchingStoredArtist() {
        val realMap = SongArtistMap("song", "UC-real", 0)
        val syntheticMap = SongArtistMap("song", "LH:song:0", 0)
        val artists =
            mapOf(
                "UC-real" to ArtistEntity("UC-real", "Artist"),
                "LH:song:0" to ArtistEntity("LH:song:0", "Artist", isLocal = true),
            )

        val resolved =
            resolveHistoryArtistId(
                songId = "song",
                position = 0,
                incomingId = null,
                incomingName = "Artist",
                existingMaps = listOf(syntheticMap, realMap),
                existingArtists = artists,
            )

        assertEquals("UC-real", resolved)
        assertEquals(
            listOf(syntheticMap),
            obsoleteHistoryArtistMaps("song", setOf(resolved), listOf(syntheticMap, realMap)),
        )
    }
}
