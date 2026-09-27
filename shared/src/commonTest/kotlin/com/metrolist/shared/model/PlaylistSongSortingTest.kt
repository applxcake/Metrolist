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
    fun playlistSearchPreservesSourceIndicesForIdenticalOccurrences() {
        val duplicates = listOf(songs[2], songs[0], songs[0].copy(), songs[1])
        assertEquals(listOf(1, 2), duplicates.playlistSearchIndices(" beta "))
        assertEquals(listOf(3), duplicates.playlistSearchIndices("first"))
        assertEquals(duplicates.indices.toList(), duplicates.playlistSearchIndices(" "))
        assertEquals(emptyList(), duplicates.playlistSearchIndices("absent"))
    }

    @Test
    fun lazyItemKeysDisambiguateDuplicatePlaylistOccurrences() {
        val duplicate = songs.first().copy(playlistSetVideoId = "set-video-id")

        assertEquals("set-video-id@0", duplicate.playlistLazyItemKey(0))
        assertEquals("set-video-id@1", duplicate.playlistLazyItemKey(1))
    }

    @Test
    fun displayedPlaylistSongKeysIndexByRenderedPosition() {
        val sorted = songs.sortedForPlaylist(PlaylistSongSort.TITLE, SortDirection.ASCENDING)
        val keys = sorted.mapIndexed { index, song -> song.playlistLazyItemKey(index) to index }.toMap()

        sorted.forEachIndexed { index, song ->
            assertEquals(index, keys[song.playlistLazyItemKey(index)])
        }
    }

    @Test
    fun librarySearchMatchesTitleAuthorAndArtistsAcrossItemTypes() {
        val items =
            listOf(
                song("1", "Golden Hour", "Marsh", "Golden", null, null),
                PlaylistItem("pl", "Morning Mix", null, author = "You"),
                ArtistItem("ar", "Marshmello", null),
                AlbumItem("al", "Chill Vibes", null, artists = listOf(ArtistTiny(null, "Lofi"))),
                PodcastItem("po", "Music Talks", null, author = "Studio"),
                EpisodeItem("ep", "Deep Dive", null, author = ArtistTiny(null, "Studio")),
            )

        assertEquals(listOf("1"), items.filterForLibrarySearch("golden").map { it.id })
        assertEquals(listOf("pl"), items.filterForLibrarySearch("you").map { it.id })
        assertEquals(listOf("1", "ar"), items.filterForLibrarySearch("marsh").map { it.id })
        assertEquals(listOf("al"), items.filterForLibrarySearch("lofi").map { it.id })
        assertEquals(listOf("po", "ep"), items.filterForLibrarySearch("studio").map { it.id })
        assertEquals(items, items.filterForLibrarySearch("  "))
    }

    @Test
    fun librarySearchKeyIsStableAcrossItemTypes() {
        assertEquals("playlist:pl", PlaylistItem("VLpl", "Morning", null).librarySearchKey())
        assertEquals("album:al", AlbumItem("al", "Album", null, emptyList()).librarySearchKey())
        assertEquals("artist:ar", ArtistItem("ar", "Artist", null).librarySearchKey())
        assertEquals("podcast:po", PodcastItem("po", "Podcast", null).librarySearchKey())
        assertEquals("song:${songs.first().id}", songs.first().librarySearchKey())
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
