package com.metrolist.shared.ui.screens

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.HiddenLibraryItemKey
import com.metrolist.shared.settings.HiddenLibraryItemType
import com.metrolist.shared.viewmodels.libraryAccountKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class LibrarySortingTest {
    @Test
    fun presentationFiltersBeforeSortingAndAddsContentMatchesOnlyForSearch() {
        val items = listOf(playlist("z", "Zulu"), playlist("a", "Alpha"))
        val match = SongItem("track", "Needle", null, emptyList(), null)
        assertEquals(
            items.reversed(),
            prepareLibraryItems(
                items,
                LibraryFilter.PLAYLISTS,
                emptySet(),
                LibrarySortType.NAME,
                "",
                SortDirection.ASCENDING,
                "",
                listOf(match),
            ),
        )
        assertEquals(
            listOf(items[0]),
            prepareLibraryItems(
                items,
                LibraryFilter.PLAYLISTS,
                emptySet(),
                LibrarySortType.NAME,
                "",
                SortDirection.ASCENDING,
                "Zulu",
                listOf(match, match),
            ),
        )
    }

    @Test
    fun searchCombinesFiltersAndSortsSongsWithCollections() {
        val playlist = playlist("same", "Needle Beta", addedAt = 20)
        val olderSong = SongItem("same", "Needle Alpha", null, emptyList(), null, libraryAddedAt = 10)
        val newerSong = olderSong.copy(id = "new", title = "Needle Zulu", libraryAddedAt = 30)
        val songs = listOf(olderSong, newerSong, olderSong)

        fun prepare(
            filter: LibraryFilter?,
            sort: LibrarySortType,
            hidden: Set<HiddenLibraryItemKey> = emptySet(),
        ) = prepareLibraryItems(
            listOf(playlist, playlist("other", "Other")),
            filter,
            hidden,
            sort,
            "",
            SortDirection.DESCENDING,
            "Needle",
            songs,
        )
        assertEquals(listOf(newerSong, playlist, olderSong), prepare(null, LibrarySortType.NAME))
        assertEquals(listOf(newerSong, playlist, olderSong), prepare(null, LibrarySortType.RECENTLY_ADDED))
        assertEquals(listOf(playlist), prepare(LibraryFilter.PLAYLISTS, LibrarySortType.NAME))
        listOf(LibraryFilter.ALBUMS, LibraryFilter.ARTISTS, LibraryFilter.OWNED, LibraryFilter.PODCASTS).forEach {
            assertEquals(emptyList(), prepare(it, LibrarySortType.NAME))
        }
        assertEquals(
            listOf(playlist, olderSong),
            prepare(null, LibrarySortType.NAME, setOf(HiddenLibraryItemKey(HiddenLibraryItemType.OTHER, "new"))),
        )
    }

    @Test
    fun descendingMetadataKeepsMissingValuesLastAndTiesStable() {
        val albums =
            listOf(
                album("missing-a"),
                album("low", artist = "Alpha", year = "1999", songCount = 1, duration = 100, playtime = 10),
                album("high-a", artist = "Zulu", year = "2024", songCount = 5, duration = 500, playtime = 50),
                album("high-b", artist = "Zulu", year = "2024", songCount = 5, duration = 500, playtime = 50),
                album("missing-b"),
            )
        listOf(
            LibrarySortType.ARTIST,
            LibrarySortType.YEAR,
            LibrarySortType.SONG_COUNT,
            LibrarySortType.LENGTH,
            LibrarySortType.PLAYTIME,
        ).forEach {
            assertEquals(
                listOf("high-a", "high-b", "low", "missing-a", "missing-b"),
                sortLibraryItems(albums, it, "", SortDirection.DESCENDING).ids(),
            )
        }
    }

    @Test
    fun directionChangesOrderingWithoutChangingManualOrder() {
        val items = listOf(playlist("a", "Alpha", addedAt = 1), playlist("b", "Beta", addedAt = 2))
        assertEquals(items, sortLibraryItems(items, LibrarySortType.NAME, "", SortDirection.ASCENDING))
        assertEquals(items.reversed(), sortLibraryItems(items, LibrarySortType.NAME, "", SortDirection.DESCENDING))
        assertEquals(items, sortLibraryItems(items, LibrarySortType.RECENTLY_ADDED, "", SortDirection.ASCENDING))
        assertEquals(items.reversed(), sortLibraryItems(items, LibrarySortType.RECENTLY_ADDED, "", SortDirection.DESCENDING))
        assertEquals(
            sortLibraryItems(items, LibrarySortType.MANUAL, "", SortDirection.ASCENDING),
            sortLibraryItems(items, LibrarySortType.MANUAL, "", SortDirection.DESCENDING),
        )
    }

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
    fun dateSortingUsesMetadataDescendingAndKeepsUnknownTiesStable() {
        val items =
            listOf(
                playlist("unknown-a", "Unknown A"),
                playlist("old", "Old", addedAt = 10, updatedAt = 30),
                SongItem("song", "Song", null, emptyList(), null, libraryAddedAt = 40, libraryUpdatedAt = 20),
                playlist("new", "New", addedAt = 30, updatedAt = 10),
                EpisodeItem("episode", "Episode", null, libraryAddedAt = 20, libraryUpdatedAt = 40),
                playlist("unknown-b", "Unknown B"),
            )

        assertEquals(
            listOf("song", "new", "episode", "old", "unknown-a", "unknown-b"),
            sortLibraryItems(items, LibrarySortType.RECENTLY_ADDED, "").ids(),
        )
        assertEquals(
            listOf("episode", "old", "song", "new", "unknown-a", "unknown-b"),
            sortLibraryItems(items, LibrarySortType.LAST_UPDATED, "").ids(),
        )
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
        addedAt: Long? = null,
        updatedAt: Long? = null,
    ) = PlaylistItem(
        id = id,
        title = title,
        thumbnail = null,
        songCount = songCount,
        author = author,
        isEditable = isEditable,
        isLocal = isLocal,
        libraryAddedAt = addedAt,
        libraryUpdatedAt = updatedAt,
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
