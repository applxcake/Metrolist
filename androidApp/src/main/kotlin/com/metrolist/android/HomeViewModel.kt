package com.metrolist.android

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

data class CommunityPlaylistItem(
    val playlist: PlaylistItem,
)

data class UserPlaylist(
    val id: String,
    val name: String,
    val thumbnailUrl: String?,
    val songCount: Int?,
    val author: String? = null,
    val isAutoPlaylist: Boolean = false,
)

class HomeViewModel(private val database: MusicDatabase) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadHomeData()
    }

    private fun loadHomeData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }

            try {
                // Fetch home page data and playlists in parallel
                val homePageDataDeferred =
                    async { GlobalYouTubeRepository.instance.getHomePageData() }
                val userPlaylistsDeferred = async { fetchUserPlaylists() }
                val accountInfoDeferred =
                    async { GlobalYouTubeRepository.instance.getAccountInfo() }

                val homePageData = homePageDataDeferred.await()
                val userPlaylists = userPlaylistsDeferred.await()
                val accountInfo = accountInfoDeferred.await()

                // Map sections to specific categories based on title patterns
                val sections = homePageData.sections

                _uiState.update { state ->
                    state.copy(
                        data = sections,
                        isLoading = false,
                        chips = homePageData.chips,
                        // Try to identify sections by their titles
                        /* TODO: find a better way to do this since this is a pretty bad idea */
                        trending = findSectionSongs(
                            sections,
                            listOf("trending", "trend", "hot", "popular")
                        ),
                        quickPicks = findSectionSongs(
                            sections,
                            listOf("Quick picks", "quickpick", "for you", "made for you")
                        ),
                        newReleases = findSectionAlbums(
                            sections,
                            listOf("new release", "new album", "just released")
                        ),
                        keepListening = findSectionSongs(
                            sections,
                            listOf("Listen again", "listen again", "Recently played")
                        ),
                        forgottenFavorites = findSectionSongs(
                            sections,
                            listOf("Forgotten favorites", "favorites")
                        ),
                        communityPlaylist = findCommunityPlaylists(sections),
                        moodsAndGenres = findMoodsAndGenres(sections),
                        podcasts = findSectionPodcasts(sections, listOf("podcast", "episode")),
                        similarRecommendations = findSimilarRecommendations(sections),
                        recapPlaylists = findRecapPlaylists(sections),
                        // User library
                        userPlaylists = userPlaylists,
                        // Generic sections for anything we couldn't categorize
                        sections = sections.filter { !isSectionCategorized(it) },
                        // TODO: Fetch from database once implemented
                        recentlyPlayed = emptyList(),
                        accountName = accountInfo?.name,
                        accountThumbnail = accountInfo?.thumbnailUrl,
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.message) }
            }
        }
    }

    private suspend fun fetchUserPlaylists(): List<UserPlaylist> {
        val playlists = mutableListOf<UserPlaylist>()

        // Add Liked Music (auto playlist)
        val likedSongsCount = database.dao().likedSongsCount().first()
        playlists.add(
            UserPlaylist(
                id = "LM",
                name = "Liked Music",
                thumbnailUrl = null,
                songCount = likedSongsCount,
                isAutoPlaylist = true,
            ),
        )

        // Fetch local playlists from database
        try {
            val localPlaylists = database.dao().allPlaylists().first()
            playlists.addAll(
                localPlaylists.map { playlist ->
                    UserPlaylist(
                        id = playlist.id,
                        name = playlist.name,
                        thumbnailUrl = playlist.thumbnailUrl,
                        songCount = playlist.remoteSongCount,
                        author = null,
                        isAutoPlaylist = playlist.remoteSongCount == null,
                    )
                },
            )
        } catch (e: Exception) {
            Timber.e(e,"Failed to fetch local playlists!")
        }

        // Fetch YouTube Music playlists
        try {
            val ytPlaylists = GlobalYouTubeRepository.instance.getUserPlaylists()
            // Add YouTube playlists that aren't already in the list
            ytPlaylists.forEach { ytPlaylist ->
                if (playlists.none { it.id == ytPlaylist.id }) {
                    playlists.add(
                        UserPlaylist(
                            id = ytPlaylist.id,
                            name = ytPlaylist.title,
                            thumbnailUrl = ytPlaylist.thumbnail,
                            songCount = ytPlaylist.songCount?.toIntOrNull(),
                            author = ytPlaylist.author,
                            isAutoPlaylist = false,
                        ),
                    )
                }
            }
        } catch (e: Exception) {
            Timber.e(e,"Failed to YouTube music playlists!")
        }

        return playlists
    }

    fun refresh(onComplete: () -> Unit) {
        try {
            loadHomeData()
        } finally {
            onComplete()
        }
    }

    fun toggleChip(chip: Chip?) {
        if (_uiState.value.selectedChip?.title == chip?.title) {
            _uiState.update { it.copy(selectedChip = null) }
            loadHomeData()
        } else {
            _uiState.update { it.copy(selectedChip = chip) }
            chip?.params?.let { params ->
                loadHomeWithParams(params)
            }
        }
    }

    fun setFilter(filter: String?) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    private fun loadHomeWithParams(params: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val homePageData = GlobalYouTubeRepository.instance.getHomePageData(params)
                val sections = homePageData.sections

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        chips = homePageData.chips,
                        trending = findSectionSongs(
                            sections,
                            listOf("trending", "trend", "hot", "popular")
                        ),
                        quickPicks = findSectionSongs(
                            sections,
                            listOf("Quick picks", "quick picks")
                        ),
                        newReleases = findSectionAlbums(
                            sections,
                            listOf("new release", "new album", "just released")
                        ),
                        keepListening = findSectionSongs(
                            sections,
                            listOf("Listen again", "listen again", "Recently played")
                        ),
                        forgottenFavorites = findSectionSongs(
                            sections,
                            listOf("Forgotten favorites", "favorites")
                        ),
                        communityPlaylist = findCommunityPlaylists(sections),
                        moodsAndGenres = findMoodsAndGenres(sections),
                        podcasts = findSectionPodcasts(sections, listOf("podcast", "episode")),
                        similarRecommendations = findSimilarRecommendations(sections),
                        recapPlaylists = findRecapPlaylists(sections),
                        sections = sections.filter { !isSectionCategorized(it) },
                        recentlyPlayed = emptyList(),
                        // Keep existing user playlists
                        userPlaylists = state.userPlaylists,
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.message) }
            }
        }
    }

    // Helper functions to categorize sections
    private fun findSectionSongs(
        sections: List<HomeSection>,
        keywords: List<String>,
    ): List<SongItem> =
        sections
            .find { section ->
                keywords.any { keyword ->
                    section.title.contains(keyword)
                }
            }?.items
            ?.filterIsInstance<SongItem>() ?: emptyList()

    private fun findSectionAlbums(
        sections: List<HomeSection>,
        keywords: List<String>,
    ): List<AlbumItem> =
        sections
            .find { section ->
                keywords.any { keyword ->
                    section.title.contains(keyword)
                }
            }?.items
            ?.filterIsInstance<AlbumItem>() ?: emptyList()

    private fun findMoodsAndGenres(sections: List<HomeSection>): List<Genre> {
        val genreSection =
            sections.find { section ->
                section.title.contains("mood") ||
                        section.title.contains("genre") ||
                        section.title.contains("vibe")
            }

        return genreSection?.items?.mapNotNull { item ->
            when (item) {
                is PlaylistItem -> Genre(item.title, item.id, item.thumbnail)
                else -> null
            }
        } ?: emptyList()
    }

    private fun findSectionPodcasts(
        sections: List<HomeSection>,
        keywords: List<String>,
    ): List<PodcastItem> =
        sections
            .find { section ->
                keywords.any { keyword ->
                    section.title.lowercase().contains(keyword)
                }
            }?.items
            ?.filterIsInstance<PodcastItem>() ?: emptyList()

    private fun findSimilarRecommendations(sections: List<HomeSection>): List<SimilarRecommendation> =
        sections
            .filter { section ->
                section.title.contains("similar") ||
                        section.title.contains("like") ||
                        section.title.contains("because you listened")
            }.map { section ->
                val artistName = section.title.replace(
                    Regex("(?i)(similar to|because you listened to|like|more like)"),
                    ""
                ).trim()
                val songs = section.items.filterIsInstance<SongItem>()
                val artistItem =
                    section.items.filterIsInstance<ArtistItem>().firstOrNull()
                        ?: ArtistItem(
                            id = "",
                            title = artistName,
                            thumbnail =
                                songs
                                    .firstOrNull()
                                    ?.artists
                                    ?.firstOrNull()
                                    ?.thumbnail,
                        )
                SimilarRecommendation(artistItem, songs)
            }

    private fun findRecapPlaylists(sections: List<HomeSection>): List<PlaylistItem> =
        sections
            .find { section ->
                section.title.lowercase().contains("recap") ||
                        section.title.lowercase().contains("rewind") ||
                        section.title.lowercase().contains("wrapped")
            }?.items
            ?.filterIsInstance<PlaylistItem>() ?: emptyList()

    private fun findCommunityPlaylists(sections: List<HomeSection>): List<PlaylistItem> =
        sections
            .find { section ->
                section.title.contains("community") ||
                        section.title.contains("from the community")
            }?.items
            ?.filterIsInstance<PlaylistItem>() ?: emptyList()

    private fun isSectionCategorized(section: HomeSection): Boolean {
        val title = section.title.lowercase()
        return title.contains("\\b(?:[Tt]rend(?:ing)?|[Qq]uick [Pp]icks?|[Ff]or [Yy]ou|[Nn]ew (?:[Rr]elease|[Aa]lbum)|[Mm]ood|[Gg]enre|[Pp]odcasts?|[Ee]pisodes?|[Ss]imilar|[Rr]ecap|[Rr]ewind|[Ww]rapped|(?:[Ff]rom [Tt]he )?[Cc]ommunity|(?:[Ff]orgotten )?[Ff]avorites)\\b".toRegex())
    }

    data class HomeUiState(
        val data: List<HomeSection>? = null,
        val isLoading: Boolean = false,
        val error: String? = null,
        val accountName: String? = null,
        val accountThumbnail: String? = null,
        val selectedFilter: String? = null,
        val selectedChip: Chip? = null,
        val chips: List<Chip> = emptyList(),
        // Specific sections
        val trending: List<SongItem> = emptyList(),
        val quickPicks: List<SongItem> = emptyList(),
        val newReleases: List<AlbumItem> = emptyList(),
        val keepListening: List<SongItem> = emptyList(),
        val forgottenFavorites: List<SongItem> = emptyList(),
        val communityPlaylist: List<PlaylistItem> = emptyList(),
        val moodsAndGenres: List<Genre> = emptyList(),
        val recentlyPlayed: List<SongItem> = emptyList(),
        val recapPlaylists: List<PlaylistItem> = emptyList(),
        val podcasts: List<PodcastItem> = emptyList(),
        val similarRecommendations: List<SimilarRecommendation> = emptyList(),
        // User library
        val userPlaylists: List<UserPlaylist> = emptyList(),
        // Uncategorized sections
        val sections: List<HomeSection> = emptyList(),
    )

    data class Genre(
        val name: String,
        val id: String,
        val thumbnail: String? = null,
    )

    data class SimilarRecommendation(
        val artist: ArtistItem,
        val songs: List<SongItem>,
    )
}
