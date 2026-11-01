package com.metrolist.shared.viewmodels

import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isLibrarySection
import com.metrolist.shared.model.mergeAndDeduplicateHomeSections
import com.metrolist.shared.model.withoutRegionalCharts
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.screens.HomeContentText
import com.metrolist.shared.ui.screens.HomeShelfBuilder
import com.metrolist.shared.ui.screens.HomeShelfCache
import com.metrolist.shared.ui.screens.HomeShelfHeaderAction
import com.metrolist.shared.ui.screens.HomeShelfStyle
import com.metrolist.shared.viewmodels.HomeViewModel.HomeUiState
import com.russhwolf.settings.MapSettings
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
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
    fun chipCacheEvictsLeastRecentlyUsedPageAndExpiresFreshness() {
        var cache: Map<String, Int> = emptyMap()
        repeat(6) { cache = boundedHomeChipCache(cache, "chip-$it", it) }
        cache = boundedHomeChipCache(cache, "chip-0", 0)
        cache = boundedHomeChipCache(cache, "chip-6", 6)
        assertEquals(listOf("chip-2", "chip-3", "chip-4", "chip-5", "chip-0", "chip-6"), cache.keys.toList())
        assertTrue(isFreshHomeChip(10_000, 10_001))
        assertEquals(false, isFreshHomeChip(10_000, 130_000))
        assertEquals(false, isFreshHomeChip(null, 10_000))
        assertEquals(false, isFreshHomeChip(10_000, 9_999))
    }

    @Test
    fun hiddenShelvesSurviveTranslationAndRemainAvailableInSettings() {
        val original = HomeSection("Made for you: mixes, favourites", listOf(song("one")), browseId = "recommendations", params = "mixes")
        val state = HomeUiState(speedDialItems = listOf(song("dial")), sections = listOf(original))
        val text = dummyText()
        val all = HomeShelfBuilder.build(state, text, 400.dp)
        all.forEach { Settings.shared.toggleHomeSectionVisibility(it.visibilityKey, false) }
        val translated = state.copy(sections = listOf(original.copy(title = "Dla ciebie")))
        val translatedText = text.copy(speedDial = "Szybkie wybieranie")
        assertTrue(HomeShelfBuilder.build(translated, translatedText, 400.dp).isEmpty())
        assertEquals(2, HomeShelfBuilder.build(translated, translatedText, 400.dp, includeHidden = true).size)
    }

    @Test
    fun legacyTitleVisibilityAlsoHidesGenericVersionsOfBuiltInShelves() {
        val text = dummyText()
        Settings.shared.homeSectionVisibility = "${text.quickPicks}:false"
        val state = HomeUiState(sections = listOf(HomeSection(text.quickPicks, listOf(song("one")), browseId = "other-picks")))
        assertTrue(HomeShelfBuilder.build(state, text, 400.dp).isEmpty())
        assertTrue(HomeShelfBuilder.build(state, text, 400.dp).isEmpty())
    }

    @Test
    fun hiddenBuiltInShelvesDoNotConsumeItemsOrTitles() {
        val text = dummyText()
        Settings.shared.homeSectionVisibility = "${text.keepListening}:false"
        val sharedSong = song("shared")
        val state = HomeUiState(keepListening = listOf(sharedSong), quickPicks = listOf(sharedSong))
        val shelves = HomeShelfBuilder.build(state, text, 400.dp)
        assertEquals(listOf(text.quickPicks), shelves.map { it.title })
        assertEquals(listOf(sharedSong), shelves.single().items)
    }

    @Test
    fun strictBlocksAndFiltersStayLocalButRelaxingRefreshes() {
        val before = HomeFilterIdentity(setOf("one"), setOf("artist"), listOf(false))
        val stricter = before.copy(songs = setOf("one", "two"))
        assertEquals(false, stricter.requiresRefreshAfter(before))
        assertTrue(before.requiresRefreshAfter(stricter))
        assertTrue(before.copy(artists = emptySet()).requiresRefreshAfter(before))
        val strictSettings = before.copy(settings = listOf(true), minimumDuration = 60L, aiArtists = setOf("@blocked"))
        assertEquals(false, strictSettings.requiresRefreshAfter(before))
        assertTrue(before.requiresRefreshAfter(strictSettings))
        assertTrue(strictSettings.copy(minimumDuration = 30L).requiresRefreshAfter(strictSettings))
        assertTrue(strictSettings.copy(aiArtists = emptySet()).requiresRefreshAfter(strictSettings))
    }

    @Test
    fun signedInHomeDropsRegionalChartShelves() {
        val sections =
            listOf(
                HomeSection("Quick picks", listOf(song("mine")), browseId = "FEmusic_quickpicks"),
                HomeSection("Trending", listOf(song("hit")), browseId = "FEmusic_charts"),
            )
        assertEquals(sections, sections.withoutRegionalCharts(signedIn = false))
        assertEquals(listOf("Quick picks"), sections.withoutRegionalCharts(signedIn = true).map { it.title })
    }

    @Test
    fun shelfCacheSurvivesLoadingUpdatesButInvalidatesContentTextAndVisibility() {
        val cache = HomeShelfCache()
        val state = HomeUiState(speedDialItems = listOf(song("one")))
        val text = dummyText()
        val initial = cache.build(state, text, 360.dp)
        assertSame(initial, cache.build(state.copy(isLoadingMore = true), text, 720.dp))
        val translated = text.copy(speedDial = "Szybkie wybieranie")
        val localized = cache.build(state, translated, 360.dp)
        assertNotSame(initial, localized)
        assertEquals(translated.speedDial, localized.single().title)
        val updated = cache.build(state.copy(speedDialItems = listOf(song("two"))), translated, 360.dp)
        assertEquals(
            "two",
            updated
                .single()
                .items
                .single()
                .id,
        )
        Settings.shared.homeSectionVisibility = "${translated.speedDial}:false"
        assertTrue(cache.build(state, translated, 360.dp).isEmpty())
        cache.clear()
        Settings.shared.homeSectionVisibility = ""
        assertEquals(initial, cache.build(state, text, 360.dp))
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
                keepListening = (1..5).map { song("listen$it") },
                moodsAndGenres = listOf(HomeViewModel.Genre("Chill", "mood", params = "chill")),
            )

        val shelves = HomeShelfBuilder.build(state, dummyText(), 400.dp)

        assertEquals(listOf("keep_listening", "moods"), shelves.map { it.key })
        assertEquals(HomeShelfStyle.CAROUSEL, shelves.first().style)
        assertEquals("chill", (shelves.last().items.single() as BrowseItem).params)
    }

    @Test
    fun keepListeningRetainsArtistsAndAlbumsInTheSameShelf() {
        val source =
            HomeSection(
                "API listen again",
                listOf(song("recent"), ArtistItem("UCartist", "Artist", null), album("album")),
                browseId = "FEmusic_listen_again",
            )
        val state =
            HomeUiState(
                keepListening = listOf(song("recent"), song("older"), song("oldest")),
                sections = uncategorizedHomeSections(listOf(source)),
            )
        val shelves = HomeShelfBuilder.build(state, dummyText(), 400.dp)
        assertEquals(1, shelves.size)
        assertEquals(listOf("recent", "older", "oldest", "UCartist", "album"), shelves.single().items.map { it.id })
    }

    @Test
    fun keepListeningStaysHiddenBelowFiveItemsWithoutConsumingThem() {
        val source =
            HomeSection("API listen again", listOf(song("recent"), album("album")), browseId = "FEmusic_listen_again")
        val state =
            HomeUiState(
                keepListening = listOf(song("recent"), song("older")),
                quickPicks = listOf(song("older")),
                sections = uncategorizedHomeSections(listOf(source)),
            )
        val shelves = HomeShelfBuilder.build(state, dummyText(), 400.dp)
        assertEquals(listOf("quick_picks"), shelves.map { it.key })
        assertEquals(listOf("older"), shelves.single().items.map { it.id })
    }

    @Test
    fun mixedSpecializedShelvesKeepTheirRemainingItemTypes() {
        val text = dummyText()
        val track = song("song")
        val record = album("album")
        val cases =
            listOf(
                Triple(text.quickPicks, "FEmusic_quickpicks", HomeUiState(quickPicks = listOf(track))),
                Triple(text.forgottenFavorites, "FEmusic_forgotten_favorites", HomeUiState(forgottenFavorites = listOf(track))),
                Triple(text.charts, "FEmusic_charts", HomeUiState(trending = listOf(track))),
                Triple(text.newReleases, "FEmusic_new_releases", HomeUiState(newReleases = listOf(record))),
            )
        cases.forEach { (title, browseId, state) ->
            val source = HomeSection(title, listOf(track, record), browseId = browseId)
            val shelves = HomeShelfBuilder.build(state.copy(sections = uncategorizedHomeSections(listOf(source))), text, 400.dp)
            assertEquals(1, shelves.size)
            assertEquals(setOf(track, record), shelves.single().items.toSet())
        }
    }

    @Test
    fun homeShelfActionsFollowSectionSources() {
        val state =
            HomeUiState(
                speedDialItems = (1..4).map { song("dial-$it") },
                keepListening = (1..5).map { song("listen-$it") },
                quickPicks = (1..4).map { song("quick-$it") },
                forgottenFavorites = (1..4).map { song("forgotten-$it") },
                newReleases = (1..4).map { album("release-$it") },
                trending = (1..4).map { song("chart-$it") },
                communityPlaylist = (1..4).map { playlist("community-$it") },
                recapPlaylists = (1..4).map { playlist("recap-$it") },
                podcasts = (1..4).map { podcast("podcast-$it") },
                similarRecommendations =
                    listOf(
                        HomeViewModel.SimilarRecommendation(
                            ArtistItem("UCartist", "Artist", "artist.jpg"),
                            (1..4).map { song("similar-$it") },
                            browseId = "FEmusic_similar_artist",
                            params = "artist-recommendations",
                        ),
                    ),
                moodsAndGenres = (1..4).map { HomeViewModel.Genre("Mood $it", "mood-$it") },
                sections =
                    listOf(
                        HomeSection("Your YouTube library", (1..4).map { playlist("library-$it") }, browseId = "FEmusic_library"),
                        HomeSection("Pop tube of the moment", (1..4).map { song("moment-$it") }, browseId = "browse_pop"),
                        HomeSection("Other videos", (1..4).map { song("other-$it") }, browseId = "browse_other"),
                    ),
            )

        val actions = HomeShelfBuilder.build(state, dummyText(), 400.dp).associate { it.title to it.headerAction }

        assertEquals(HomeShelfHeaderAction.NONE, actions["Speed dial"])
        assertEquals(HomeShelfHeaderAction.NONE, actions["Charts"])
        assertEquals(HomeShelfHeaderAction.NONE, actions["Recap playlists"])
        assertEquals(HomeShelfHeaderAction.NONE, actions["Other videos"])
        assertEquals(HomeShelfHeaderAction.LOCAL, actions["Listen again"])
        assertEquals(HomeShelfHeaderAction.SHUFFLE, actions["Quick picks"])
        assertEquals(HomeShelfHeaderAction.SHUFFLE, actions["Forgotten favorites"])
        assertEquals(HomeShelfHeaderAction.LIBRARY, actions["Your YouTube library"])
        val similar = HomeShelfBuilder.build(state, dummyText(), 400.dp).first { it.title == "Similar to Artist" }
        assertEquals("FEmusic_similar_artist", similar.browseId)
        assertEquals("artist-recommendations", similar.params)
        assertEquals("Artist", similar.headerTitle)
        assertEquals("Similar to", similar.label)
        assertEquals("artist.jpg", similar.thumbnail)
        assertEquals("UCartist", similar.headerArtistId)
        listOf(
            "New releases",
            "Podcasts for you",
            "Moods & genres",
            "Similar to Artist",
            "Community playlists",
            "Pop tube of the moment",
        ).forEach { assertEquals(HomeShelfHeaderAction.BROWSE, actions[it], it) }
    }

    @Test
    fun keepListeningExpansionUsesSourceBrowseEndpointOrLocalItems() {
        val text = dummyText()
        val songs = (1..5).map { song("listen-$it") }
        val source = HomeSection(text.keepListening, songs, browseId = "FEmusic_listen_again_custom", params = "listen-params")
        val remote = HomeShelfBuilder.build(HomeUiState(data = listOf(source), keepListening = songs), text, 400.dp).single()

        assertEquals(HomeShelfHeaderAction.BROWSE, remote.headerAction)
        assertEquals(source.browseId, remote.browseId)
        assertEquals(source.params, remote.params)

        val local = HomeShelfBuilder.build(HomeUiState(keepListening = songs), text, 400.dp).single()
        assertEquals(HomeShelfHeaderAction.LOCAL, local.headerAction)
        assertEquals(null, local.browseId)
        assertEquals(songs, local.items)
    }

    @Test
    fun genericShelvesKeepTheirActions() {
        val sections =
            listOf(
                HomeSection("Quick picks", (1..4).map { song("quick-$it") }, browseId = "other_quick_picks"),
                HomeSection("Forgotten favorites", (1..4).map { song("forgotten-$it") }, browseId = "other_favorites"),
                HomeSection("Listen again", (1..4).map { song("listen-$it") }, browseId = "other_listen"),
                HomeSection("New releases", (1..4).map { album("release-$it") }, browseId = "other_releases"),
                HomeSection("Other videos", (1..4).map { song("video-$it") }, browseId = "other_videos"),
            )

        val shelves = HomeShelfBuilder.build(HomeUiState(sections = sections), dummyText(), 400.dp)
        val actions = shelves.map { it.headerAction }
        assertTrue(shelves.take(2).all { it.style == HomeShelfStyle.SONG_GRID && it.rows == 4 })

        assertEquals(
            listOf(
                HomeShelfHeaderAction.SHUFFLE,
                HomeShelfHeaderAction.SHUFFLE,
                HomeShelfHeaderAction.BROWSE,
                HomeShelfHeaderAction.BROWSE,
                HomeShelfHeaderAction.NONE,
            ),
            actions,
        )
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
