package com.metrolist.shared.viewmodels

import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isLibrarySection
import com.metrolist.shared.model.mergeAndDeduplicateHomeSections
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.screens.HomeContentText
import com.metrolist.shared.ui.screens.HomeShelfBuilder
import com.metrolist.shared.viewmodels.HomeViewModel.HomeUiState
import com.russhwolf.settings.MapSettings
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeSectionCategorizationTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun mixedSpecializedSectionsKeepUnrepresentedItems() {
        val sections =
            listOf(
                HomeSection(
                    "Listen again",
                    listOf(song("song"), playlist("mix"), podcast("show")),
                    browseId = "FEmusic_listen_again",
                ),
                HomeSection(
                    "New releases",
                    listOf(album("album"), song("video")),
                    browseId = "FEmusic_new_releases_videos",
                ),
                HomeSection("Charts", listOf(playlist("chart")), browseId = "FEmusic_charts"),
            )

        val generic = uncategorizedHomeSections(sections)

        assertEquals(listOf("mix", "show"), generic[0].items.map { it.id })
        assertEquals(listOf("video"), generic[1].items.map { it.id })
        assertEquals(listOf("chart"), generic[2].items.map { it.id })
    }

    @Test
    fun fullyRepresentedSectionsAreNotRenderedTwice() {
        val sections =
            listOf(
                HomeSection(
                    "Quick picks",
                    listOf(song("quick")),
                    browseId = "FEmusic_quickpicks",
                ),
                HomeSection(
                    "Moods and genres",
                    listOf(BrowseItem("mood", "Chill")),
                    browseId = "FEmusic_moods_and_genres",
                ),
            )

        assertTrue(uncategorizedHomeSections(sections).isEmpty())
    }

    @Test
    fun uncategorizedArtistAndLocalizedFavoritesRemainVisible() {
        val sections =
            listOf(
                HomeSection("Artist spotlight", listOf(album("album")), browseId = "FEmusic_artist_channel"),
                HomeSection(
                    "Forgotten favourites",
                    listOf(song("song"), album("other-album")),
                    browseId = "FEmusic_forgotten_favorites",
                ),
                HomeSection("Today's hits", listOf(song("hit"))),
            )

        val generic = uncategorizedHomeSections(sections)

        assertEquals(listOf("Artist spotlight", "Forgotten favourites", "Today's hits"), generic.map { it.title })
        assertEquals(listOf("other-album"), generic[1].items.map { it.id })
    }

    @Test
    fun multipleLibrarySectionsAreMergedIntoSingleSection() {
        val libSection1 =
            HomeSection(
                title = "From your library",
                items = listOf(playlist("VLPL_favs"), playlist("PL_rock")),
                browseId = "FEmusic_library",
            )
        val libSection2 =
            HomeSection(
                title = "From your library",
                items = listOf(playlist("PL_favs"), playlist("VLPL_jazz")),
                isPersonal = true,
            )

        val merged = mergeAndDeduplicateHomeSections(listOf(libSection1, libSection2))

        assertEquals(1, merged.size)
        assertEquals("From your library", merged.single().title)
        assertEquals(listOf("VLPL_favs", "PL_rock", "VLPL_jazz"), merged.single().items.map { it.id })
    }

    @Test
    fun sectionsWithDuplicateBrowseIdOrTitleAreMerged() {
        val s1 = HomeSection("Today's hits", listOf(song("s1"), song("s2")), browseId = "hits")
        val s2 = HomeSection("today's hits", listOf(song("s2"), song("s3")), browseId = "hits")

        val merged = mergeAndDeduplicateHomeSections(listOf(s1, s2))

        assertEquals(1, merged.size)
        assertEquals(listOf("s1", "s2", "s3"), merged.single().items.map { it.id })
    }

    @Test
    fun duplicateItemsWithinSectionAreRemoved() {
        val s = HomeSection("Rock", listOf(song("s1"), song("s1"), song("s2")))
        val merged = mergeAndDeduplicateHomeSections(listOf(s))

        assertEquals(listOf("s1", "s2"), merged.single().items.map { it.id })
    }

    @Test
    fun homeShelfBuilderDeduplicatesItemsAcrossRegularShelvesButNotSpeedDial() {
        val sharedSong = song("song_shared")
        val speedDialSong = song("song_dial")
        val quickSong = song("song_quick")
        val libPlaylist = playlist("VLPL_my_library")
        val dupLibPlaylist = playlist("PL_my_library")

        val state =
            HomeUiState(
                speedDialItems = listOf(speedDialSong, sharedSong),
                quickPicks = listOf(sharedSong, quickSong),
                sections =
                    listOf(
                        HomeSection("Shared section", listOf(sharedSong, song("song_section"))),
                        HomeSection("Library", listOf(libPlaylist, dupLibPlaylist)),
                        HomeSection("Library", listOf(dupLibPlaylist)),
                    ),
            )

        val shelves = HomeShelfBuilder.build(state, dummyText(), 400.dp)

        val speedDialShelf = shelves.first { it.key == "speed_dial" }
        assertEquals(listOf("song_dial", "song_shared"), speedDialShelf.items.map { it.id })

        val quickPicksShelf = shelves.first { it.key == "quick_picks" }
        assertEquals(listOf("song_shared", "song_quick"), quickPicksShelf.items.map { it.id })

        val sharedSection = shelves.first { it.title == "Shared section" }
        assertEquals(listOf("song_section"), sharedSection.items.map { it.id })

        val libShelves = shelves.filter { it.title == "Library" }
        assertEquals(1, libShelves.size)
        assertEquals(listOf("VLPL_my_library"), libShelves.single().items.map { it.id })
    }

    @Test
    fun isLibrarySectionIdentifiesPersonalAndBrowseEndpoints() {
        val italianLib = HomeSection("Dalla tua libreria", listOf(playlist("PL_1")), browseId = "VLSE")
        val englishLib = HomeSection("From your library", listOf(playlist("PL_2")), browseId = null, isPersonal = true)
        val userPlaylistSection = HomeSection("My Top Picks", listOf(playlist("PL_mine")), browseId = "custom")
        val communitySection = HomeSection("Community", listOf(playlist("PL_comm")), browseId = "FEmusic_community")

        assertTrue(italianLib.isLibrarySection())
        assertTrue(englishLib.isLibrarySection())
        assertTrue(userPlaylistSection.isLibrarySection(userPlaylistIds = setOf("PL_mine")))
        kotlin.test.assertFalse(communitySection.isLibrarySection())
    }

    @Test
    fun specializedShelvesRespectHomeSectionVisibility() {
        Settings.shared.toggleHomeSectionVisibility("New releases", visible = false)
        Settings.shared.toggleHomeSectionVisibility("Quick picks", visible = false)
        val state =
            HomeUiState(
                newReleases = listOf(album("release")),
                quickPicks = listOf(song("quick")),
                keepListening = listOf(song("listen")),
                moodsAndGenres = listOf(HomeViewModel.Genre("Chill", "mood", params = "chill")),
            )

        val shelves = HomeShelfBuilder.build(state, dummyText(), 400.dp)

        assertEquals(listOf("keep_listening", "moods"), shelves.map { it.key })
        assertEquals("chill", (shelves.last().items.single() as BrowseItem).params)
    }

    @Test
    fun homeShelfBuilderFiltersOutUnpinnedUserPlaylistsFromSpeedDial() {
        val speedDialSong = song("song_dial")
        val unpinnedUserPlaylist = PlaylistItem("PL_user", "My Playlist", null, isEditable = true)
        val pinnedUserPlaylist = PlaylistItem("PL_pinned", "Pinned Playlist", null, isEditable = true)

        val state =
            HomeUiState(
                speedDialItems = listOf(speedDialSong, unpinnedUserPlaylist, pinnedUserPlaylist),
                speedDialPinnedIds = listOf("PL_pinned"),
            )

        val shelves = HomeShelfBuilder.build(state, dummyText(), 400.dp)
        val speedDialShelf = shelves.first { it.key == "speed_dial" }

        assertEquals(listOf("song_dial", "PL_pinned"), speedDialShelf.items.map { it.id })
    }

    private fun dummyText() =
        HomeContentText(
            moodsAndGenres = "Moods & genres",
            footerGreeting = "Footer",
            speedDial = "Speed dial",
            newReleases = "New releases",
            similarTo = "Similar to",
            podcastsForYou = "Podcasts for you",
            charts = "Charts",
            albumCharts = "Album charts",
            editorialPlaylists = "Community playlists",
            recapPlaylists = "Recap playlists",
            shuffle = "Shuffle",
            playAll = "Play all",
            keepListening = "Listen again",
            quickPicks = "Quick picks",
            forgottenFavorites = "Forgotten favorites",
            loading = "Loading",
            tryAgain = "Try again",
            homeUnavailable = "Home unavailable",
        )

    private fun song(id: String) = SongItem(id, id, null, emptyList(), null)

    private fun album(id: String) = AlbumItem(id, id, null, emptyList())

    private fun playlist(id: String) = PlaylistItem(id, id, null)

    private fun podcast(id: String) = PodcastItem(id, id, null)
}
