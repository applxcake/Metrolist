package com.metrolist.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals

class PlaylistSongSortingTest {
    private val songs =
        listOf(
            song("2", "Same", "Beta", "Second", 200, 2022),
            song("1", "Same", "Alpha", "First", 100, 2020),
            song("3", "Other", "Gamma", null, null, null),
        )

    @Test
    fun supportsEveryPlaylistSortWithoutMutatingInput() {
        assertEquals(listOf("2", "1", "3"), songs.sortedForPlaylist(PlaylistSongSort.DATE_ADDED, SortDirection.ASCENDING).map { it.id })
        assertEquals(listOf("3", "2", "1"), songs.sortedForPlaylist(PlaylistSongSort.TITLE, SortDirection.ASCENDING).map { it.id })
        assertEquals(listOf("1", "2", "3"), songs.sortedForPlaylist(PlaylistSongSort.ARTIST, SortDirection.ASCENDING).map { it.id })
        assertEquals(listOf("1", "2", "3"), songs.sortedForPlaylist(PlaylistSongSort.ALBUM, SortDirection.ASCENDING).map { it.id })
        assertEquals(listOf("1", "2", "3"), songs.sortedForPlaylist(PlaylistSongSort.DURATION, SortDirection.ASCENDING).map { it.id })
        assertEquals(listOf("1", "2", "3"), songs.sortedForPlaylist(PlaylistSongSort.YEAR, SortDirection.ASCENDING).map { it.id })
        assertEquals(listOf("2", "1", "3"), songs.map { it.id })
    }

    @Test
    fun descendingSupportsEveryPlaylistSortAndKeepsTiesStable() {
        assertEquals(listOf("3", "1", "2"), songs.sortedForPlaylist(PlaylistSongSort.DATE_ADDED, SortDirection.DESCENDING).map { it.id })
        assertEquals(listOf("2", "1", "3"), songs.sortedForPlaylist(PlaylistSongSort.TITLE, SortDirection.DESCENDING).map { it.id })
        assertEquals(listOf("3", "2", "1"), songs.sortedForPlaylist(PlaylistSongSort.ARTIST, SortDirection.DESCENDING).map { it.id })
        assertEquals(listOf("2", "1", "3"), songs.sortedForPlaylist(PlaylistSongSort.ALBUM, SortDirection.DESCENDING).map { it.id })
        assertEquals(listOf("2", "1", "3"), songs.sortedForPlaylist(PlaylistSongSort.DURATION, SortDirection.DESCENDING).map { it.id })
        assertEquals(listOf("2", "1", "3"), songs.sortedForPlaylist(PlaylistSongSort.YEAR, SortDirection.DESCENDING).map { it.id })
    }

    @Test
    fun playlistSearchMatchesTitleArtistAndAlbum() {
        assertEquals(listOf("3"), songs.filterForPlaylistSearch("other").map { it.id })
        assertEquals(listOf("2"), songs.filterForPlaylistSearch("beta").map { it.id })
        assertEquals(listOf("1"), songs.filterForPlaylistSearch("first").map { it.id })
        assertEquals(songs, songs.filterForPlaylistSearch("  "))
        assertEquals(listOf("3"), songs.filterForSearch("other").map { it.id })
        assertEquals(listOf("2"), songs.filterForSearch("beta").map { it.id })
        assertEquals(listOf("1"), songs.filterForSearch("first").map { it.id })
        assertEquals(songs, songs.filterForSearch("  "))
    }

    @Test
    fun lazyItemKeysDisambiguateDuplicatePlaylistOccurrences() {
        val duplicate = songs.first().copy(playlistSetVideoId = "set-video-id")

        assertEquals("set-video-id@0", duplicate.playlistLazyItemKey(0))
        assertEquals("set-video-id@1", duplicate.playlistLazyItemKey(1))
    }

    private fun song(
        id: String,
        title: String,
        artist: String,
        album: String?,
        duration: Long?,
        year: Int?,
    ) = SongItem(id, title, null, listOf(ArtistTiny(null, artist)), album?.let { AlbumTiny(null, it) }, duration, year = year)
}
