package com.metrolist.shared.ui.screens

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.viewmodels.HomeViewModel.HomeUiState
import kotlin.math.ceil

object HomeShelfBuilder {
    fun build(
        state: HomeUiState,
        text: HomeContentText,
        pageWidth: Dp,
    ): List<HomeShelf> =
        buildList {
            // Speed Dial
            if (state.speedDialItems.isNotEmpty()) {
                add(
                    HomeShelf(
                        key = "speed_dial",
                        title = text.speedDial,
                        items = state.speedDialItems,
                        style = HomeShelfStyle.SPEED_DIAL,
                        rows = 3,
                        speedDialPinnedIds = state.speedDialPinnedIds,
                        speedDialSurprisePinned = state.speedDialSurprisePinned,
                    ),
                )
            }

            // Keep Listening / Listen Again
            if (state.keepListening.isNotEmpty()) {
                add(
                    HomeShelf(
                        key = "keep_listening",
                        title = text.keepListening,
                        items = state.keepListening,
                        style = HomeShelfStyle.SONG_GRID,
                        rows = 4,
                        browseId = "FEmusic_listen_again",
                    ),
                )
            }

            // Quick Picks (Grid)
            if (state.quickPicks.isNotEmpty()) {
                add(
                    HomeShelf(
                        key = "quick_picks",
                        title = text.quickPicks,
                        items = state.quickPicks,
                        style = HomeShelfStyle.SONG_GRID,
                        rows = 4,
                        browseId = "FEmusic_quickpicks",
                    ),
                )
            }

            // Forgotten Favorites
            if (state.forgottenFavorites.isNotEmpty()) {
                add(
                    HomeShelf(
                        key = "forgotten_favorites",
                        title = text.forgottenFavorites,
                        items = state.forgottenFavorites,
                        style = HomeShelfStyle.SONG_GRID,
                        rows = 4,
                        browseId = "FEmusic_forgotten_favorites",
                    ),
                )
            }

            // New Releases
            if (state.newReleases.isNotEmpty()) {
                add(
                    HomeShelf(
                        key = "new_releases",
                        title = text.newReleases,
                        items = state.newReleases,
                        style = HomeShelfStyle.CAROUSEL,
                        browseId = "FEmusic_new_releases",
                    ),
                )
            }

            // Trending / Charts
            if (state.trending.isNotEmpty()) {
                add(
                    HomeShelf(
                        key = "trending",
                        title = text.charts,
                        items = state.trending,
                        style = HomeShelfStyle.CAROUSEL,
                        browseId = "FEmusic_charts",
                    ),
                )
            }

            // Album Charts
            if (state.albumCharts.isNotEmpty()) {
                add(
                    HomeShelf(
                        key = "album_charts",
                        title = text.albumCharts,
                        items = state.albumCharts,
                        style = HomeShelfStyle.ALBUM_CAROUSEL,
                        browseId = "FEmusic_charts",
                    ),
                )
            }

            // Similar To
            state.similarRecommendations.forEachIndexed { index, recommendation ->
                add(
                    HomeShelf(
                        key = "similar_${recommendation.artist.id}_$index",
                        title = "${text.similarTo} ${recommendation.artist.title}",
                        items = recommendation.items,
                        style = HomeShelfStyle.SIMILAR_TO,
                        browseId = recommendation.artist.id,
                    ),
                )
            }

            // Community Playlists
            if (state.communityPlaylist.isNotEmpty()) {
                add(
                    HomeShelf(
                        key = "community_playlists",
                        title = text.editorialPlaylists,
                        items = state.communityPlaylist,
                        style = HomeShelfStyle.CAROUSEL,
                        browseId = "FEmusic_community",
                    ),
                )
            }

            // Recap Playlists
            if (state.recapPlaylists.isNotEmpty()) {
                add(
                    HomeShelf(
                        key = "recap_playlists",
                        title = text.recapPlaylists,
                        items = state.recapPlaylists,
                        style = HomeShelfStyle.CAROUSEL,
                        browseId = "FEmusic_listening_review",
                    ),
                )
            }

            // Podcasts
            if (state.podcasts.isNotEmpty()) {
                add(
                    HomeShelf(
                        key = "podcasts",
                        title = text.podcastsForYou,
                        items = state.podcasts,
                        style = HomeShelfStyle.SONG_GRID,
                        rows = 2,
                        browseId = "FEmusic_immersive",
                    ),
                )
            }

            state.sections
                .filter { it.hasTitle && Settings.shared.shouldShowHomeSection(it.title) }
                .forEachIndexed { index, section ->
                    add(
                        HomeShelf(
                            key = "section_${section.browseId ?: section.title}_$index",
                            title = section.title,
                            items = section.items,
                            style = if (section.isListStyle) HomeShelfStyle.SONG_LIST else HomeShelfStyle.CAROUSEL,
                            browseId = section.browseId,
                            params = section.params,
                            rows = if (section.isMultiRow) 2 else 1,
                        ),
                    )
                }

            if (state.moodsAndGenres.isNotEmpty()) {
                add(
                    HomeShelf(
                        key = "moods",
                        title = text.moodsAndGenres,
                        items =
                            state.moodsAndGenres.map { genre ->
                                BrowseItem(
                                    id = genre.id,
                                    title = genre.name,
                                    thumbnail = genre.thumbnail,
                                    params = genre.params,
                                )
                            },
                        style = HomeShelfStyle.MOOD_AND_GENRES,
                        browseId = "FEmusic_moods_and_genres",
                    ),
                )
            }
        }.filterRenderable(pageWidth)
}

internal fun List<HomeShelf>.filterRenderable(pageWidth: Dp): List<HomeShelf> =
    filter { shelf ->
        val isWide = pageWidth > 840.dp
        val cardWidth =
            when (shelf.style) {
                HomeShelfStyle.CAROUSEL,
                HomeShelfStyle.ALBUM_CAROUSEL,
                HomeShelfStyle.SIMILAR_TO,
                -> if (isWide) 240.dp else 150.dp

                HomeShelfStyle.SONG_GRID -> if (isWide) 460.dp else 300.dp

                HomeShelfStyle.MOOD_AND_GENRES -> if (isWide) 300.dp else 180.dp

                HomeShelfStyle.SPEED_DIAL -> if (isWide) 170.dp else 136.dp

                HomeShelfStyle.SONG_LIST -> pageWidth
            }
        shelf.items.size >= maxOf(1, ceil(pageWidth.value / cardWidth.value).toInt())
    }
