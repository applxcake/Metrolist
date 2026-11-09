package com.metrolist.shared.ui.screens

import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.viewmodels.HomeViewModel.HomeUiState
import com.russhwolf.settings.MapSettings
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeShelfBuilderTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun recommendationHeadersKeepSourceMetadataAndBrowseActions() {
        val section =
            HomeSection(
                title = "Mixtape per te",
                items = listOf(song("mix")),
                subtitle = "PER SENTIRTI BENE",
                browseId = "recommendations",
                params = "mood",
                thumbnail = "header-artwork",
                headerBrowseId = "UCartist",
            )
        val shelf = build(HomeUiState(data = listOf(section), sections = listOf(section))).single()
        assertEquals(section.title, shelf.title)
        assertEquals(section.subtitle, shelf.label)
        assertEquals(section.thumbnail, shelf.thumbnail)
        assertEquals(section.headerBrowseId, shelf.headerArtistId)
        assertEquals(HomeShelfHeaderAction.BROWSE, shelf.headerAction)
        assertEquals(section.browseId, shelf.browseId)
        assertEquals(section.params, shelf.params)
    }

    @Test
    fun categorizedQuickPicksKeepSourceHeaderAndPlayAll() {
        val section =
            HomeSection(
                "Scelte rapide",
                listOf(song("one")),
                subtitle = "Recommendations",
                browseId = "FEmusic_quickpicks",
                thumbnail = "source-artwork",
            )
        val shelf = build(HomeUiState(data = listOf(section), quickPicks = section.items.filterIsInstance<SongItem>())).single()
        assertEquals(section.title, shelf.title)
        assertEquals(section.subtitle, shelf.label)
        assertEquals(section.thumbnail, shelf.thumbnail)
        assertEquals(HomeShelfHeaderAction.PLAY_ALL, shelf.headerAction)
    }

    @Test
    fun podcastLibraryHeaderStillOpensItsSource() {
        val section =
            HomeSection(
                "Your shows",
                listOf(PodcastItem("MPSPshow", "Show", null)),
                browseId = "FEmusic_library_podcasts",
            )
        val shelf = build(HomeUiState(data = listOf(section), sections = listOf(section))).single()
        assertEquals(HomeShelfHeaderAction.BROWSE, shelf.headerAction)
        assertEquals(section.browseId, shelf.browseId)
    }

    @Test
    fun longListenRowsKeepTheirColumnCountInsteadOfBecomingVideoCards() {
        val section =
            HomeSection(
                "Ascolti di lunga durata",
                (1..8).map { song("video-$it").copy(musicVideoType = "MUSIC_VIDEO_TYPE_UGC") },
                isMultiRow = true,
                numItemsPerColumn = 4,
                isResponsiveList = true,
            )
        val shelf = build(HomeUiState(data = listOf(section), sections = listOf(section))).single()
        assertEquals(HomeShelfStyle.SONG_GRID, shelf.style)
        assertEquals(4, shelf.rows)
        assertEquals(true, shelf.compactRows)
    }

    @Test
    fun compactTwoRowShelvesDoNotUseArtworkCards() {
        val section = HomeSection("Songs", listOf(song("one")), numItemsPerColumn = 2, isResponsiveList = true)
        val shelf = build(HomeUiState(sections = listOf(section))).single()
        assertEquals(HomeShelfStyle.SONG_GRID, shelf.style)
        assertEquals(2, shelf.rows)
        assertEquals(true, shelf.compactRows)
    }

    @Test
    fun apiShelfOrderSurvivesCategorizationAndContinuationWhileSpeedDialStaysFirst() {
        val recommendations = HomeSection("Mixtape per te", listOf(song("mix")), browseId = "mixes")
        val quickPicks = HomeSection("Scelte rapide", listOf(song("quick")), browseId = "FEmusic_quickpicks", params = "mood")
        val next = HomeSection("Dalla comunità", listOf(song("community")), browseId = "community")
        val initial =
            HomeUiState(
                data = listOf(recommendations, quickPicks),
                sections = listOf(recommendations),
                quickPicks = quickPicks.items.filterIsInstance<SongItem>(),
                speedDialItems = listOf(song("pinned")),
            )
        val shelves = build(initial)
        assertEquals(listOf("Speed Dial", recommendations.title, quickPicks.title), shelves.map { it.title })
        assertEquals("mood", shelves.last().params)
        val continued = build(initial.copy(data = initial.data.orEmpty() + next, sections = initial.sections + next))
        assertEquals(shelves.map { it.title } + next.title, continued.map { it.title })
    }

    @Test
    fun homeCardsKeepPlaylistDescriptionsAndLocalizedEpisodeMetadata() {
        assertEquals(
            "Lady Gaga, Rihanna, Emma",
            homeCardSubtitle(PlaylistItem("VLRDmix", "Mix", null, subtitle = "Lady Gaga, Rihanna, Emma")),
        )
        assertEquals(
            "Author • 12 episodes",
            homeCardSubtitle(PodcastItem("MPSPshow", "Show", null, author = "Author", episodeCount = "12 episodes")),
        )
        assertEquals(
            "Show • 2 giorni fa • 1 ora",
            homeCardSubtitle(
                EpisodeItem(
                    "episode",
                    "Episode",
                    null,
                    author = ArtistTiny("UCshow", "Show"),
                    subtitle = "2 giorni fa",
                    durationText = "1 ora",
                ),
            ),
        )
    }

    @Test
    fun sourceSongRowsDoNotReplaceTheSpeedDialProjection() {
        val section = HomeSection(text.speedDial, listOf(song("source")), isResponsiveList = true)
        val shelf = build(HomeUiState(data = listOf(section), speedDialItems = listOf(song("pinned")))).single()
        assertEquals(HomeShelfStyle.SPEED_DIAL, shelf.style)
        assertEquals(listOf("pinned"), shelf.items.map { it.id })
    }

    private fun build(state: HomeUiState) = HomeShelfBuilder.build(state, text, 400.dp)

    private fun song(id: String) = SongItem(id, id, null, emptyList(), null)

    private val text =
        HomeContentText(
            moodsAndGenres = "Moods and genres",
            speedDial = "Speed Dial",
            newReleases = "New releases",
            similarTo = "Similar to",
            podcastsForYou = "Podcasts for you",
            charts = "Charts",
            albumCharts = "Album charts",
            editorialPlaylists = "From the community",
            recapPlaylists = "Recap",
            shuffle = "Shuffle",
            playAll = "Play all",
            keepListening = "Keep listening",
            quickPicks = "Quick picks",
            forgottenFavorites = "Forgotten favorites",
            loading = "Loading",
            tryAgain = "Try again",
            homeUnavailable = "Home unavailable",
        )
}
