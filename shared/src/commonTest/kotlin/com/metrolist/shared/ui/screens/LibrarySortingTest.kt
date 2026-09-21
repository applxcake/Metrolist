package com.metrolist.shared.ui.screens

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.HiddenLibraryItemKey
import com.metrolist.shared.viewmodels.libraryAccountKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class LibrarySortingTest {
    @Test
    fun accountCacheKeyIncludesTheSelectedYouTubeProfile() {
        assertNotEquals(
            libraryAccountKey("account", "", "0"),
            libraryAccountKey("account", "", "1"),
        )
    }

    @Test
    fun ownedFilterUsesEditabilityInsteadOfLocalizedAuthorTextOrIdShape() {
        val items =
            listOf(
                playlist("VLforeign", "Foreign", author = "Someone else"),
                playlist("owned", "Owned", author = "Current account", isEditable = true),
                playlist("local", "Local", isLocal = true),
                playlist("translated", "Translated", author = "Tu"),
            )

        assertEquals(
            listOf("owned", "local"),
            items.filterForLibrary(LibraryFilter.OWNED, emptySet<HiddenLibraryItemKey>()).ids(),
        )
    }

    @Test
    fun sortingDoesNotReorderTheSourceSnapshot() {
        val source = listOf(playlist("z", "Zulu"), playlist("a", "Alpha"))

        val sorted = sortLibraryItems(source, LibrarySortType.NAME, "")

        assertEquals(listOf("a", "z"), sorted.ids())
        assertEquals(listOf("z", "a"), source.ids())
    }

    @Test
    fun albumArtistAndYearSortingPutUnknownValuesLast() {
        val albums =
            listOf(
                album("unknown", artist = null, year = null),
                album("late", artist = "Zulu", year = "2024"),
                album("early", artist = "alpha", year = "1999"),
                album("invalid", artist = null, year = "recent"),
            )

        assertEquals(
            listOf("early", "late", "unknown", "invalid"),
            sortLibraryItems(albums, LibrarySortType.ARTIST, "").ids(),
        )
        assertEquals(
            listOf("early", "late", "unknown", "invalid"),
            sortLibraryItems(albums, LibrarySortType.YEAR, "").ids(),
        )
    }

    @Test
    fun songCountSortingUsesOnlyNumericMetadataAndKeepsTiesStable() {
        val items =
            listOf(
                playlist("formatted", "Formatted", songCount = "1.2K"),
                artist("artist", songCount = 4),
                album("album", songCount = 2),
                playlist("playlist-a", "Playlist A", songCount = "4"),
                playlist("playlist-b", "Playlist B", songCount = "4"),
                playlist("unknown", "Unknown"),
            )

        assertEquals(
            listOf("album", "artist", "playlist-a", "playlist-b", "formatted", "unknown"),
            sortLibraryItems(items, LibrarySortType.SONG_COUNT, "").ids(),
        )
    }

    @Test
    fun durationAndPlaytimeSortingPutUnknownValuesLastAndKeepTiesStable() {
        val albums =
            listOf(
                album("unknown"),
                album("long", duration = 300, playtime = 20),
                album("short-a", duration = 100, playtime = 10),
                album("short-b", duration = 100, playtime = 10),
            )

        assertEquals(
            listOf("short-a", "short-b", "long", "unknown"),
            sortLibraryItems(albums, LibrarySortType.LENGTH, "").ids(),
        )
        assertEquals(
            listOf("short-a", "short-b", "long", "unknown"),
            sortLibraryItems(albums, LibrarySortType.PLAYTIME, "").ids(),
        )
    }

    private fun playlist(
        id: String,
        title: String,
        songCount: String? = null,
        author: String? = null,
        isEditable: Boolean = false,
        isLocal: Boolean = false,
    ) = PlaylistItem(
        id = id,
        title = title,
        thumbnail = null,
        songCount = songCount,
        author = author,
        isEditable = isEditable,
        isLocal = isLocal,
    )

    private fun artist(
        id: String,
        songCount: Int? = null,
    ) = ArtistItem(id = id, title = id, thumbnail = null, songCount = songCount)

    private fun album(
        id: String,
        artist: String? = null,
        year: String? = null,
        songCount: Int? = null,
        duration: Long? = null,
        playtime: Long? = null,
    ) = AlbumItem(
        id = id,
        title = id,
        thumbnail = null,
        artists = artist?.let { listOf(ArtistTiny(id = it, name = it)) }.orEmpty(),
        year = year,
        songCount = songCount,
        duration = duration,
        playtime = playtime,
    )

    private fun List<YTItem>.ids() = map(YTItem::id)
}
