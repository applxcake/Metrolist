package com.metrolist.shared.ui.screens

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.viewmodels.HomeViewModel.HomeUiState

/**
 * Shared logic to build the list of shelves for the Home screen from HomeUiState.
 */
object HomeShelfBuilder {
    fun build(
        state: HomeUiState,
        text: HomeContentText,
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
                    ),
                )
            }

            // Moods & Genres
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
                    ),
                )
            }

            // Generic Sections – skip untitled sections and user-hidden sections
            state.sections.filter { it.hasTitle && Settings.shared.shouldShowHomeSection(it.title) }.forEachIndexed { index, section ->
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
        }
}
