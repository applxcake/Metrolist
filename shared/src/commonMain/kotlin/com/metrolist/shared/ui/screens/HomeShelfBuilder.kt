package com.metrolist.shared.ui.screens

import androidx.compose.ui.unit.Dp
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.canonicalHomeItemId
import com.metrolist.shared.model.isLibrarySection
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.viewmodels.HomeViewModel.HomeUiState

object HomeShelfBuilder {
    fun build(
        state: HomeUiState,
        text: HomeContentText,
        pageWidth: Dp,
    ): List<HomeShelf> {
        val sectionVisibility = Settings.shared.getHomeSectionVisibilityMap()
        return buildList {
            val seenItemKeys = mutableSetOf<String>()
            val seenShelfTitles = mutableSetOf<String>()

            val userPlaylistIds = state.userPlaylists.map { it.id.removePrefix("VL") }.toSet()
            // Speed Dial
            if (sectionVisibility[text.speedDial] != false) {
                val uniqueSpeedDial =
                    state.speedDialItems
                        .distinctBy(::canonicalHomeItemId)
                        .filter { item ->
                            val isPinned = item.id in state.speedDialPinnedIds
                            isPinned || !(item is PlaylistItem && (item.isEditable || canonicalHomeItemId(item) in userPlaylistIds))
                        }
                if (uniqueSpeedDial.isNotEmpty()) {
                    text.speedDial
                        .trim()
                        .lowercase()
                        .takeIf { it.isNotBlank() }
                        ?.let { seenShelfTitles.add(it) }
                    add(
                        HomeShelf(
                            key = "speed_dial",
                            title = text.speedDial,
                            items = uniqueSpeedDial,
                            style = HomeShelfStyle.SPEED_DIAL,
                            rows = 3,
                            speedDialPinnedIds = state.speedDialPinnedIds,
                            speedDialSurprisePinned = state.speedDialSurprisePinned,
                        ),
                    )
                }
            }

            // Keep Listening / Listen Again
            if (sectionVisibility[text.keepListening] != false) {
                val listenAgainSection =
                    state.data?.firstOrNull { section ->
                        section.browseId?.startsWith("FEmusic_listen_again") == true && section.items.any { it is SongItem }
                    }
                val uniqueKeepListening =
                    (
                        state.keepListening +
                            state.sections.filter { it.browseId?.startsWith("FEmusic_listen_again") == true }.flatMap { it.items }
                    ).distinctBy(::canonicalHomeItemId)
                        .filter { seenItemKeys.add(canonicalHomeItemId(it)) }
                if (uniqueKeepListening.isNotEmpty() && seenShelfTitles.add(text.keepListening.trim().lowercase())) {
                    add(
                        HomeShelf(
                            key = "keep_listening",
                            title = text.keepListening,
                            items = uniqueKeepListening,
                            style = HomeShelfStyle.SONG_GRID,
                            headerAction =
                                if (listenAgainSection != null) HomeShelfHeaderAction.BROWSE else HomeShelfHeaderAction.LOCAL,
                            rows = 2,
                            browseId = listenAgainSection?.browseId,
                            params = listenAgainSection?.params,
                        ),
                    )
                }
            }

            // Quick Picks (Grid)
            if (sectionVisibility[text.quickPicks] != false) {
                val uniqueQuickPicks =
                    state.quickPicks
                        .distinctBy(::canonicalHomeItemId)
                        .filter { seenItemKeys.add(canonicalHomeItemId(it)) }
                if (uniqueQuickPicks.isNotEmpty() && seenShelfTitles.add(text.quickPicks.trim().lowercase())) {
                    add(
                        HomeShelf(
                            key = "quick_picks",
                            title = text.quickPicks,
                            items = uniqueQuickPicks,
                            style = HomeShelfStyle.SONG_GRID,
                            headerAction = HomeShelfHeaderAction.SHUFFLE,
                            rows = 4,
                            browseId = "FEmusic_quickpicks",
                        ),
                    )
                }
            }

            // Forgotten Favorites
            if (sectionVisibility[text.forgottenFavorites] != false) {
                val uniqueForgottenFavorites =
                    state.forgottenFavorites
                        .distinctBy(::canonicalHomeItemId)
                        .filter { seenItemKeys.add(canonicalHomeItemId(it)) }
                if (uniqueForgottenFavorites.isNotEmpty() && seenShelfTitles.add(text.forgottenFavorites.trim().lowercase())) {
                    add(
                        HomeShelf(
                            key = "forgotten_favorites",
                            title = text.forgottenFavorites,
                            items = uniqueForgottenFavorites,
                            style = HomeShelfStyle.SONG_GRID,
                            headerAction = HomeShelfHeaderAction.SHUFFLE,
                            rows = 4,
                            browseId = "FEmusic_forgotten_favorites",
                        ),
                    )
                }
            }

            // New Releases
            if (sectionVisibility[text.newReleases] != false) {
                val uniqueNewReleases =
                    state.newReleases
                        .distinctBy(::canonicalHomeItemId)
                        .filter { seenItemKeys.add(canonicalHomeItemId(it)) }
                if (uniqueNewReleases.isNotEmpty() && seenShelfTitles.add(text.newReleases.trim().lowercase())) {
                    add(
                        HomeShelf(
                            key = "new_releases",
                            title = text.newReleases,
                            items = uniqueNewReleases,
                            style = HomeShelfStyle.CAROUSEL,
                            headerAction = HomeShelfHeaderAction.BROWSE,
                            browseId = "FEmusic_new_releases",
                        ),
                    )
                }
            }

            // Trending / Charts
            if (sectionVisibility[text.charts] != false) {
                val uniqueTrending =
                    state.trending
                        .distinctBy(::canonicalHomeItemId)
                        .filter { seenItemKeys.add(canonicalHomeItemId(it)) }
                if (uniqueTrending.isNotEmpty() && seenShelfTitles.add(text.charts.trim().lowercase())) {
                    add(
                        HomeShelf(
                            key = "trending",
                            title = text.charts,
                            items = uniqueTrending,
                            style = HomeShelfStyle.CAROUSEL,
                            browseId = "FEmusic_charts",
                        ),
                    )
                }
            }

            // Album Charts
            if (sectionVisibility[text.albumCharts] != false) {
                val uniqueAlbumCharts =
                    state.albumCharts
                        .distinctBy(::canonicalHomeItemId)
                        .filter { seenItemKeys.add(canonicalHomeItemId(it)) }
                if (uniqueAlbumCharts.isNotEmpty() && seenShelfTitles.add(text.albumCharts.trim().lowercase())) {
                    add(
                        HomeShelf(
                            key = "album_charts",
                            title = text.albumCharts,
                            items = uniqueAlbumCharts,
                            style = HomeShelfStyle.ALBUM_CAROUSEL,
                            browseId = "FEmusic_charts",
                        ),
                    )
                }
            }

            // Similar To
            state.similarRecommendations.forEachIndexed { index, recommendation ->
                if (sectionVisibility["${text.similarTo} ${recommendation.artist.title}"] == false) return@forEachIndexed
                val uniqueSimilar =
                    recommendation.items
                        .distinctBy(::canonicalHomeItemId)
                        .filter { seenItemKeys.add(canonicalHomeItemId(it)) }
                val title = "${text.similarTo} ${recommendation.artist.title}"
                if (uniqueSimilar.isNotEmpty() && seenShelfTitles.add(title.trim().lowercase())) {
                    add(
                        HomeShelf(
                            key = "similar_${recommendation.artist.id}_$index",
                            title = title,
                            items = uniqueSimilar,
                            style = HomeShelfStyle.SIMILAR_TO,
                            headerAction = HomeShelfHeaderAction.BROWSE,
                            browseId = recommendation.browseId ?: recommendation.artist.id.takeIf(String::isNotBlank),
                            params = recommendation.params,
                            label = recommendation.label ?: text.similarTo,
                            headerTitle = recommendation.artist.title,
                            thumbnail = recommendation.artist.thumbnail,
                            headerArtistId = recommendation.artist.id.takeIf { it.startsWith("UC") },
                        ),
                    )
                }
            }

            // Community Playlists
            if (sectionVisibility[text.editorialPlaylists] != false) {
                val uniqueCommunity =
                    state.communityPlaylist
                        .distinctBy(::canonicalHomeItemId)
                        .filter { seenItemKeys.add(canonicalHomeItemId(it)) }
                if (uniqueCommunity.isNotEmpty() && seenShelfTitles.add(text.editorialPlaylists.trim().lowercase())) {
                    add(
                        HomeShelf(
                            key = "community_playlists",
                            title = text.editorialPlaylists,
                            items = uniqueCommunity,
                            style = HomeShelfStyle.CAROUSEL,
                            headerAction = HomeShelfHeaderAction.BROWSE,
                            browseId = "FEmusic_community",
                        ),
                    )
                }
            }

            // Recap Playlists
            if (sectionVisibility[text.recapPlaylists] != false) {
                val uniqueRecap =
                    state.recapPlaylists
                        .distinctBy(::canonicalHomeItemId)
                        .filter { seenItemKeys.add(canonicalHomeItemId(it)) }
                if (uniqueRecap.isNotEmpty() && seenShelfTitles.add(text.recapPlaylists.trim().lowercase())) {
                    add(
                        HomeShelf(
                            key = "recap_playlists",
                            title = text.recapPlaylists,
                            items = uniqueRecap,
                            style = HomeShelfStyle.CAROUSEL,
                            browseId = "FEmusic_listening_review",
                        ),
                    )
                }
            }

            // Podcasts
            if (sectionVisibility[text.podcastsForYou] != false) {
                val uniquePodcasts =
                    state.podcasts
                        .distinctBy(::canonicalHomeItemId)
                        .filter { seenItemKeys.add(canonicalHomeItemId(it)) }
                if (uniquePodcasts.isNotEmpty() && seenShelfTitles.add(text.podcastsForYou.trim().lowercase())) {
                    add(
                        HomeShelf(
                            key = "podcasts",
                            title = text.podcastsForYou,
                            items = uniquePodcasts,
                            style = HomeShelfStyle.SONG_GRID,
                            headerAction = HomeShelfHeaderAction.BROWSE,
                            rows = 2,
                            browseId = "FEmusic_immersive",
                        ),
                    )
                }
            }

            state.sections
                .filter { it.hasTitle && (sectionVisibility[it.title] != false) }
                .forEachIndexed { index, section ->
                    val sectionTitleKey = section.title.trim().lowercase()
                    if (seenShelfTitles.add(sectionTitleKey)) {
                        val uniqueItems =
                            section.items
                                .distinctBy(::canonicalHomeItemId)
                                .filter { seenItemKeys.add(canonicalHomeItemId(it)) }
                        if (uniqueItems.isNotEmpty()) {
                            val isShuffleShelf =
                                section.title.equals(text.quickPicks, true) || section.title.equals(text.forgottenFavorites, true)
                            val isSimilar =
                                section.browseId?.startsWith("FEmusic_similar") == true ||
                                    section.title.startsWith("${text.similarTo} ", true)
                            add(
                                HomeShelf(
                                    key = "section_${section.browseId ?: section.title}_$index",
                                    title = section.title,
                                    items = uniqueItems,
                                    style =
                                        when {
                                            isShuffleShelf || section.isMultiRow -> HomeShelfStyle.SONG_GRID
                                            isSimilar -> HomeShelfStyle.SIMILAR_TO
                                            section.isListStyle -> HomeShelfStyle.SONG_LIST
                                            else -> HomeShelfStyle.CAROUSEL
                                        },
                                    headerAction =
                                        when {
                                            section.isLibrarySection(userPlaylistIds) -> HomeShelfHeaderAction.LIBRARY

                                            section.title.equals(text.quickPicks, ignoreCase = true) ||
                                                section.title.equals(
                                                    text.forgottenFavorites,
                                                    ignoreCase = true,
                                                ) -> HomeShelfHeaderAction.SHUFFLE

                                            listOf(
                                                text.keepListening,
                                                text.newReleases,
                                                text.podcastsForYou,
                                                text.moodsAndGenres,
                                                text.editorialPlaylists,
                                            ).any { section.title.equals(it, ignoreCase = true) } ||
                                                section.title.startsWith("${text.similarTo} ", ignoreCase = true) ||
                                                // ponytail: Match the moment shelf by title until a complete home response provides a stable browse ID.
                                                section.title.endsWith(
                                                    " tube of the moment",
                                                    ignoreCase = true,
                                                ) -> HomeShelfHeaderAction.BROWSE

                                            else -> HomeShelfHeaderAction.NONE
                                        },
                                    browseId = section.browseId,
                                    params = section.params,
                                    rows =
                                        if (isShuffleShelf) {
                                            4
                                        } else if (section.isMultiRow) {
                                            2
                                        } else {
                                            1
                                        },
                                    label = if (isSimilar) section.subtitle ?: text.similarTo else null,
                                    headerTitle = if (isSimilar) section.title.removePrefix("${text.similarTo} ") else null,
                                    thumbnail = if (isSimilar) section.thumbnail else null,
                                    headerArtistId = section.headerBrowseId?.takeIf { it.startsWith("UC") },
                                ),
                            )
                        }
                    }
                }

            if (state.moodsAndGenres.isNotEmpty()) {
                val moodsTitleKey = text.moodsAndGenres.trim().lowercase()
                if (seenShelfTitles.add(moodsTitleKey)) {
                    val moodItems =
                        state.moodsAndGenres
                            .distinctBy { it.id to it.params }
                            .map { genre ->
                                BrowseItem(
                                    id = genre.id,
                                    title = genre.name,
                                    thumbnail = genre.thumbnail,
                                    params = genre.params,
                                )
                            }
                    if (moodItems.isNotEmpty()) {
                        add(
                            HomeShelf(
                                key = "moods",
                                title = text.moodsAndGenres,
                                items = moodItems,
                                style = HomeShelfStyle.MOOD_AND_GENRES,
                                headerAction = HomeShelfHeaderAction.BROWSE,
                                browseId = "FEmusic_moods_and_genres",
                            ),
                        )
                    }
                }
            }
        }.filterRenderable(pageWidth)
            .filter { sectionVisibility[it.title] != false }
    }
}

internal fun List<HomeShelf>.filterRenderable(pageWidth: Dp): List<HomeShelf> =
    filter { shelf ->
        shelf.items.isNotEmpty()
    }

/** One presentation per Home view model; localized text and section settings invalidate it. */
class HomeShelfCache {
    private var state: HomeUiState? = null
    private var text: HomeContentText? = null
    private var visibility: String? = null
    private var shelves: List<HomeShelf> = emptyList()

    fun build(
        state: HomeUiState,
        text: HomeContentText,
        pageWidth: Dp,
    ): List<HomeShelf> {
        val content =
            state.copy(
                isLoading = false,
                isRefreshing = false,
                isRevalidating = false,
                isContentLoading = false,
                isAllContentPending = false,
                isLoadingMore = false,
                loadMoreError = false,
                error = null,
            )
        val visibility = Settings.shared.homeSectionVisibility
        if (this.state != content || this.text != text || this.visibility != visibility) {
            shelves = HomeShelfBuilder.build(content, text, pageWidth)
            this.state = content
            this.text = text
            this.visibility = visibility
        }
        return shelves
    }

    fun clear() {
        state = null
        text = null
        shelves = emptyList()
    }
}
