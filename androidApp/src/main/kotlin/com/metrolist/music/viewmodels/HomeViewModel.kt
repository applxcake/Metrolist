/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.viewmodels

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.metrolist.music.playback.PlayerConnection
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.SpeedDialItem
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.HomePageData
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DailyDiscoverItem(
    val seed: SongItem,
    val recommendation: YTItem,
)

data class CommunityPlaylistItem(
    val playlist: PlaylistItem,
)

data class SimilarRecommendation(
    val title: YTItem,
    val items: List<YTItem>,
)

fun SpeedDialItem.toYTItem(): YTItem =
    when (type) {
        "SONG" -> SongItem(id = id, title = title, thumbnail = thumbnailUrl, artists = emptyList(), album = null)
        "ALBUM" -> AlbumItem(id = id, title = title, thumbnail = thumbnailUrl, artists = emptyList())
        "ARTIST" -> ArtistItem(id = id, title = title, thumbnail = thumbnailUrl)
        "PLAYLIST" -> PlaylistItem(id = id, title = title, thumbnail = thumbnailUrl)
        else -> SongItem(id = id, title = title, thumbnail = thumbnailUrl, artists = emptyList(), album = null)
    }

@HiltViewModel
@UnstableApi
class HomeViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val playerConnection: PlayerConnection,
        private val database: MusicDatabase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(HomeUiState())
        val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

        private val _isRefreshing = MutableStateFlow(false)
        val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

        val quickPicks = MutableStateFlow<List<SongItem>?>(null)
        val dailyDiscover = MutableStateFlow<List<DailyDiscoverItem>?>(null)
        val forgottenFavorites = MutableStateFlow<List<SongItem>?>(null)
        val keepListening = MutableStateFlow<List<YTItem>?>(null)
        val similarRecommendations = MutableStateFlow<List<SimilarRecommendation>?>(null)
        val accountPlaylists = MutableStateFlow<List<PlaylistItem>?>(null)
        val communityPlaylists = MutableStateFlow<List<CommunityPlaylistItem>?>(null)
        val homePageData = MutableStateFlow<HomePageData?>(null)
        val moodAndGenres = MutableStateFlow<List<YTItem>?>(null)
        val savedPodcastShows = MutableStateFlow<List<PodcastItem>>(emptyList())
        val episodesForLater = MutableStateFlow<List<EpisodeItem>>(emptyList())

        val speedDialItems: StateFlow<List<SpeedDialItem>> =
            database
                .speedDialDao()
                .getAll()
                .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

        val allSpeedDialItems: StateFlow<List<YTItem>> =
            combine(
                database.speedDialDao().getAll(),
                keepListening,
                quickPicks,
            ) { pinned: List<SpeedDialItem>, kl: List<YTItem>?, qp: List<SongItem>? ->
                val filled = pinned.map { it.toYTItem() }.toMutableList()
                val targetSize = 27

                if (filled.size < targetSize && kl != null) {
                    val needed = targetSize - filled.size
                    val available = kl.filter { item -> filled.none { p -> p.id == item.id } }
                    filled.addAll(available.take(needed))
                }

                if (filled.size < targetSize && qp != null) {
                    val needed = targetSize - filled.size
                    val available = qp.filter { song -> filled.none { p -> p.id == song.id } }
                    filled.addAll(available.take(needed))
                }

                filled.take(targetSize)
            }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

        init {
            loadHomeData()
        }

        fun selectChip(chip: Chip?) {
            _uiState.value = _uiState.value.copy(selectedChip = chip)
        }

        fun refreshContent(onComplete: () -> Unit) {
            if (_isRefreshing.value) return
            _isRefreshing.value = true
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    loadHomeData()
                } finally {
                    _isRefreshing.value = false
                    onComplete()
                }
            }
        }

        fun playSong(songItem: SongItem) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val streamUrl = GlobalYouTubeRepository.instance.getStreamUrl(songItem.id)
                    if (streamUrl != null) {
                        playerConnection.playSong(songItem, streamUrl)
                    }
                } catch (e: Exception) {
                    // Handle error
                }
            }
        }

        fun playPlaylist(playlistId: String) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val playlistData = GlobalYouTubeRepository.instance.getPlaylist(playlistId)
                    val songs =
                        playlistData.values.flatMap { items ->
                            items.filterIsInstance<SongItem>()
                        }
                    if (songs.isNotEmpty()) {
                        playerConnection.playQueue(songs, 0)
                    }
                } catch (e: Exception) {
                    // Handle error
                }
            }
        }

        private fun loadHomeData() {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    _uiState.value = _uiState.value.copy(isLoading = true)

                    val homePageDataResult = GlobalYouTubeRepository.instance.getHomePageData()
                    homePageData.value = homePageDataResult

                    _uiState.value =
                        _uiState.value.copy(
                            isLoading = false,
                            filters = homePageDataResult.chips.map { it.title },
                            selectedChip = null,
                        )

                    fetchQuickPicks(homePageDataResult)
                    fetchKeepListening(homePageDataResult)
                    fetchForgottenFavorites(homePageDataResult)
                    fetchSimilarRecommendations(homePageDataResult)
                    fetchAccountPlaylists(homePageDataResult)
                    fetchCommunityPlaylists(homePageDataResult)
                    fetchMoodAndGenres(homePageDataResult)
                    fetchPodcastSections(homePageDataResult)
                } catch (e: Exception) {
                    _uiState.value = _uiState.value.copy(isLoading = false)
                }
            }
        }

        private fun fetchQuickPicks(hp: HomePageData) {
            val section =
                hp.sections.find { s ->
                    s.title.contains("Quick picks", ignoreCase = true) ||
                        s.title.contains("Start radio", ignoreCase = true)
                }
            quickPicks.value = section?.items?.filterIsInstance<SongItem>()?.take(20)
        }

        private fun fetchKeepListening(hp: HomePageData) {
            val section =
                hp.sections.find { s ->
                    s.title.contains("Listen again", ignoreCase = true) ||
                        s.title.contains("Recently played", ignoreCase = true)
                }
            keepListening.value = section?.items
        }

        private fun fetchForgottenFavorites(hp: HomePageData) {
            val section =
                hp.sections.find { s ->
                    s.title.contains("Forgotten favorites", ignoreCase = true)
                }
            forgottenFavorites.value = section?.items?.filterIsInstance<SongItem>()
        }

        private fun fetchSimilarRecommendations(hp: HomePageData) {
            val sections =
                hp.sections.filter { s ->
                    s.title.contains("Similar to", ignoreCase = true)
                }
            similarRecommendations.value =
                sections.mapNotNull { section ->
                    val titleItem = section.items.firstOrNull()
                    if (titleItem != null) {
                        SimilarRecommendation(
                            title = titleItem,
                            items = section.items.drop(1),
                        )
                    } else {
                        null
                    }
                }
        }

        private fun fetchAccountPlaylists(hp: HomePageData) {
            val section =
                hp.sections.find { s ->
                    s.title.contains("Your playlists", ignoreCase = true) ||
                        s.title.contains("Made for you", ignoreCase = true)
                }
            accountPlaylists.value = section?.items?.filterIsInstance<PlaylistItem>()
        }

        private fun fetchCommunityPlaylists(hp: HomePageData) {
            val section =
                hp.sections.find { s ->
                    s.title.contains("Community", ignoreCase = true)
                }
            communityPlaylists.value =
                section
                    ?.items
                    ?.filterIsInstance<PlaylistItem>()
                    ?.take(5)
                    ?.map { CommunityPlaylistItem(playlist = it) }
        }

        private fun fetchMoodAndGenres(hp: HomePageData) {
            val section =
                hp.sections.find { s ->
                    s.title.contains("Mood", ignoreCase = true) ||
                        s.title.contains("Genre", ignoreCase = true)
                }
            moodAndGenres.value = section?.items?.take(10)
        }

        private fun fetchPodcastSections(hp: HomePageData) {
            val section =
                hp.sections.find { s ->
                    s.title.contains("Podcast", ignoreCase = true) ||
                        s.title.contains("Your shows", ignoreCase = true)
                }
            savedPodcastShows.value = section?.items?.filterIsInstance<PodcastItem>() ?: emptyList()
        }

        data class HomeUiState(
            val filters: List<String> = emptyList(),
            val selectedChip: Chip? = null,
            val isLoading: Boolean = true,
            val userPlaylists: List<LocalPlaylist> = emptyList(),
        )

        data class LocalPlaylist(
            val id: String,
            val name: String,
            val thumbnailUrl: String?,
            val songCount: Int?,
            val author: String? = null,
            val isAutoPlaylist: Boolean = false,
            val type: String = "LOCAL",
        )
    }
