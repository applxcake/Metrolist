package com.metrolist.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class LocalPlaylistArtworkTest {
    @Test
    fun preparingCollageStopsReadingSongsAfterFourDistinctCovers() {
        val source = (0..100).map { SongItem("$it", "$it", "cover-$it", emptyList(), null) }
        var reads = 0
        val songs =
            object : AbstractList<SongItem>() {
                override val size = source.size

                override fun get(index: Int): SongItem {
                    reads++
                    return source[index]
                }
            }
        val playlist = PlaylistItem("LPtest", "Local", null, isLocal = true)
        assertEquals(listOf("cover-0", "cover-1", "cover-2", "cover-3"), playlist.withLocalArtwork(songs).artworkThumbnails)
        assertEquals(4, reads)
    }

    @Test
    fun artworkFollowsFirstFourDistinctAvailableSongCoversOnlyForLocalPlaylists() {
        val songs =
            listOf(null, "", " ", "a", "a", "b", "c", "d", "e").mapIndexed { index, thumbnail ->
                SongItem(id = "$index", title = "$index", thumbnail = thumbnail, artists = emptyList(), album = null)
            }
        val local = PlaylistItem(id = "LPtest", title = "Local", thumbnail = null, isLocal = true)
        val illustrated = local.withLocalArtwork(songs)
        assertEquals(listOf("a", "b", "c", "d"), illustrated.artworkThumbnails)
        assertEquals(listOf("e", "d", "c", "b"), illustrated.withLocalArtwork(songs.reversed()).artworkThumbnails)
        assertEquals(emptyList(), illustrated.withLocalArtwork(emptyList()).artworkThumbnails)
        val remote = local.copy(id = "PLremote", thumbnail = "remote-cover", isLocal = false)
        assertSame(remote, remote.withLocalArtwork(songs))
    }

    @Test
    fun videoArtworkParticipatesInCollagesWithoutReplacingCustomCovers() {
        val songs =
            (1..4).map { index ->
                SongItem(
                    id = "video-$index",
                    title = "Video $index",
                    thumbnail = "video-cover-$index",
                    artists = emptyList(),
                    album = null,
                    musicVideoType = "MUSIC_VIDEO_TYPE_OMV",
                )
            }
        val local = PlaylistItem("LPvideos", "Videos", null, isLocal = true)
        assertEquals(songs.map { it.thumbnail }, local.withLocalArtwork(songs).artworkThumbnails)

        val custom = local.copy(customThumbnail = "https://mosaic.scdn.co/640/cover.jpg")
        assertSame(custom, custom.withLocalArtwork(songs))
    }
}
