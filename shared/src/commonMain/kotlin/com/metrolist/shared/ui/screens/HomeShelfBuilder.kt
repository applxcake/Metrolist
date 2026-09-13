package com.metrolist.shared.ui.screens

import androidx.compose.ui.unit.Dp
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.canonicalHomeItemId
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.viewmodels.HomeViewModel.HomeUiState

object HomeShelfBuilder {
    fun build(
        state: HomeUiState,
        text: HomeContentText,
        pageWidth: Dp,
    ): List<HomeShelf> =
        buildList {
            val seenItemKeys = mutableSetOf<String>()
            val seenShelfTitles = mutableSetOf<String>()

            // Speed Dial
            val userPlaylistIds = state.userPlaylists.map { it.id.removePrefix("VL") }.toSet()
            val uniqueSpeedDial =
                state.speedDialItems
                    .distinctBy(::canonicalHomeItemId)
                    .filter { item ->
                        val isPinned = item.id in state.speedDialPinnedIds
                        isPinned || !(item is PlaylistItem && (item.isEditable || canonicalHomeItemId(item) in userPlaylistIds))
                    }
            if (uniqueSpeedDial.isNotEmpty()) {
                uniqueSpeedDial.forEach { seenItemKeys.add(canonicalHomeItemId(it)) }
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

            // Keep Listening / Listen Again
            val uniqueKeepListening =
                state.keepListening
                    .distinctBy(::canonicalHomeItemId)
                    .filter { seenItemKeys.add(canonicalHomeItemId(it)) }
            if (uniqueKeepListening.isNotEmpty() && seenShelfTitles.add(text.keepListening.trim().lowercase())) {
                add(
                    HomeShelf(
                        key = "keep_listening",
                        title = text.keepListening,
                        items = uniqueKeepListening,
                        style = HomeShelfStyle.SONG_GRID,
                        rows = 4,
                        browseId = "FEmusic_listen_again",
                    ),
                )
            }

            // Quick Picks (Grid)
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
                        rows = 4,
                        browseId = "FEmusic_quickpicks",
                    ),
                )
            }

            // Forgotten Favorites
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
                        rows = 4,
                        browseId = "FEmusic_forgotten_favorites",
                    ),
                )
            }

            // New Releases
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
                        browseId = "FEmusic_new_releases",
                    ),
                )
            }

            // Trending / Charts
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

            // Album Charts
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

            // Similar To
            state.similarRecommendations.forEachIndexed { index, recommendation ->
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
                            browseId = recommendation.artist.id,
                        ),
                    )
                }
            }

            // Community Playlists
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
                        browseId = "FEmusic_community",
                    ),
                )
            }

            // Recap Playlists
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

            // Podcasts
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
                        rows = 2,
                        browseId = "FEmusic_immersive",
                    ),
                )
            }

            state.sections
                .filter { it.hasTitle && Settings.shared.shouldShowHomeSection(it.title) }
                .forEachIndexed { index, section ->
                    val sectionTitleKey = section.title.trim().lowercase()
                    if (seenShelfTitles.add(sectionTitleKey)) {
                        val uniqueItems =
                            section.items
                                .distinctBy(::canonicalHomeItemId)
                                .filter { seenItemKeys.add(canonicalHomeItemId(it)) }
                        if (uniqueItems.isNotEmpty()) {
                            add(
                                HomeShelf(
                                    key = "section_${section.browseId ?: section.title}_$index",
                                    title = section.title,
                                    items = uniqueItems,
                                    style = if (section.isListStyle) HomeShelfStyle.SONG_LIST else HomeShelfStyle.CAROUSEL,
                                    browseId = section.browseId,
                                    params = section.params,
                                    rows = if (section.isMultiRow) 2 else 1,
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
                                browseId = "FEmusic_moods_and_genres",
                            ),
                        )
                    }
                }
            }
        }.filterRenderable(pageWidth)
            .filter { Settings.shared.shouldShowHomeSection(it.title) }
}

internal fun List<HomeShelf>.filterRenderable(pageWidth: Dp): List<HomeShelf> =
    filter { shelf ->
        shelf.items.isNotEmpty()
    }
