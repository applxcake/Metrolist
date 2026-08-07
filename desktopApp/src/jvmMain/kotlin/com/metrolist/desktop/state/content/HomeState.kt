/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.metrolist.shared.api.musicvideo.MusicVideoResolver
import com.metrolist.shared.api.musicvideo.MusicVideoResult
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.HomePageData
import com.metrolist.shared.model.MUSIC_VIDEO_TYPE_VIDEO
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.viewmodels.HomeViewModel
import com.metrolist.shared.viewmodels.LibraryViewModel
import com.metrolist.shared.viewmodels.toSongItem
import kotlin.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.context.GlobalContext

object HomeState {
    private const val MAX_SCROLL_STATES = 32
    private const val VIDEO_PICK_CANDIDATES = 20
    private const val VIDEO_PICKS_LIMIT = 18
    private const val MOST_PLAYED_WINDOW_MS = 30L * 24 * 60 * 60 * 1000
    private val database: MusicDatabase by lazy { GlobalContext.get().get() }
    private val homeViewModel = HomeViewModel(database, AppState.scope)
    private val libraryViewModel = LibraryViewModel(AppState.scope, database)
    private val musicVideoResolver = MusicVideoResolver()
    private var mostPlayedSongsJob: Job? = null
    private var lastMostPlayedSongsSignature: String? = null
    var uiState by mutableStateOf(HomeViewModel.HomeUiState())
        private set
    var mostPlayedSongsItems by mutableStateOf<List<SongItem>>(emptyList())
        private set
    var mostViewedVideosItems by mutableStateOf<List<SongItem>>(emptyList())
        private set
    var isHomeLoading by mutableStateOf(false)
    var isLoadingMore by mutableStateOf(false)
    var homeError by mutableStateOf<String?>(null)
    var homePageData by mutableStateOf(HomePageData())
    var selectedChip by mutableStateOf<Chip?>(null)
    var librarySections by mutableStateOf<Map<String, List<YTItem>>>(emptyMap())
    private var unfilteredLibraryItems: List<YTItem> = emptyList()
    var isLibraryLoading by mutableStateOf(true)
        private set

    // Scroll position cache stores only necessary instead of full state
    private val listScrollPositions = boundedStateCache<Pair<Int, Int>>()
    private val gridScrollPositions = boundedStateCache<Pair<Int, Int>>()

    init {
        AppState.scope.launch {
            homeViewModel.uiState.collect { state ->
                uiState = state
                homePageData =
                    HomePageData(
                        chips = state.chips,
                        sections = state.data.orEmpty(),
                        continuation = state.continuation,
                    )
                selectedChip = state.selectedChip
                isHomeLoading = state.isLoading || state.isRefreshing
                isLoadingMore = state.isLoadingMore
                homeError = state.error
                if (state.data != null) {
                    val signature = state.speedDialItems.joinToString(",") { it.id }
                    if (signature != lastMostPlayedSongsSignature) {
                        lastMostPlayedSongsSignature = signature
                        refreshMostPlayedSongs()
                    }
                }
            }
        }
        AppState.scope.launch {
            refreshMostPlayedSongs()
        }
        AppState.scope.launch {
            BlockedContent.version.drop(1).collect {
                applyBlockedContentFilter()
            }
        }
        AppState.scope.launch {
            libraryViewModel.uiState.collect { state ->
                unfilteredLibraryItems = state.items
                librarySections = mapOf("Library" to BlockedContent.filterItems(unfilteredLibraryItems))
                isLibraryLoading = state.isLoading || state.isRefreshing
            }
        }
    }

    fun saveListScroll(
        key: String,
        index: Int,
        offset: Int,
    ) {
        listScrollPositions[key] = index to offset
    }

    fun saveGridScroll(
        key: String,
        index: Int,
        offset: Int,
    ) {
        gridScrollPositions[key] = index to offset
    }

    fun restoreListScroll(key: String): Pair<Int, Int> = listScrollPositions.getOrPut(key) { 0 to 0 }

    fun restoreGridScroll(key: String): Pair<Int, Int> = gridScrollPositions.getOrPut(key) { 0 to 0 }

    fun refreshMostPlayedSongs() {
        mostPlayedSongsJob?.cancel()
        mostPlayedSongsJob =
            AppState.scope.launch {
                val apiSongs = uiState.speedDialItems.filterIsInstance<SongItem>()
                val now = Clock.System.now().toEpochMilliseconds()
                
                database
                    .dao()
                    .mostPlayedSongs(fromTimeStamp = now - MOST_PLAYED_WINDOW_MS, limit = VIDEO_PICK_CANDIDATES)
                    .collect { mostPlayed ->
                        val localSongs = BlockedContent.filterSongs(
                            mostPlayed.map { it.toSongItem() } + PlayerState.likedSongs
                        )
                        
                        val candidates = (apiSongs + localSongs)
                            .filterNot { it.isPodcast }
                            .distinctBy { it.id }
                            .take(VIDEO_PICK_CANDIDATES)
                            
                        mostPlayedSongsItems = candidates.filterNot { it.isVideoSong }.take(VIDEO_PICKS_LIMIT)

                        val videoCandidates = candidates.filter { it.isVideoSong }.toMutableList()
                        if (videoCandidates.size < VIDEO_PICKS_LIMIT) {
                            val needed = VIDEO_PICKS_LIMIT - videoCandidates.size
                            val extraVideos = candidates
                                .filterNot { it.isVideoSong }
                                .mapNotNull { resolveVideoForPick(it) }
                                .take(needed)
                            videoCandidates.addAll(extraVideos)
                        }
                        mostViewedVideosItems = videoCandidates.take(VIDEO_PICKS_LIMIT)
                    }
            }
    }

    private suspend fun resolveVideoForPick(song: SongItem): SongItem? {
        if (song.isVideoSong) return song
        return when (val result = musicVideoResolver.resolveMusicVideo(song)) {
            is MusicVideoResult.Found ->
                song.copy(
                    id = result.videoId,
                    musicVideoType = MUSIC_VIDEO_TYPE_VIDEO,
                    thumbnail = song.thumbnail,
                )

            else -> null
        }
    }

    @Composable
    fun rememberListState(key: String): LazyListState {
        val (savedIndex, savedOffset) = restoreListScroll(key)
        val state = remember(key) { LazyListState(savedIndex, savedOffset) }

        LaunchedEffect(state) {
            snapshotFlow { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }
                .collect { (index, offset) ->
                    saveListScroll(key, index, offset)
                }
        }

        DisposableEffect(key) {
            onDispose {
                saveListScroll(key, state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset)
            }
        }

        return state
    }

    @Composable
    fun rememberGridState(key: String): LazyGridState {
        val (savedIndex, savedOffset) = restoreGridScroll(key)
        val state = remember(key) { LazyGridState(savedIndex, savedOffset) }

        LaunchedEffect(state) {
            snapshotFlow { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }
                .collect { (index, offset) ->
                    saveGridScroll(key, index, offset)
                }
        }

        DisposableEffect(key) {
            onDispose {
                saveGridScroll(key, state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset)
            }
        }

        return state
    }

    private fun <T> boundedStateCache() =
        object : LinkedHashMap<String, T>(MAX_SCROLL_STATES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, T>?): Boolean = size > MAX_SCROLL_STATES
        }

    fun fetchHomeData(
        params: String? = null,
        onComplete: () -> Unit = {},
    ) {
        val chip = params?.let { value -> uiState.chips.firstOrNull { it.params == value } }
        if (chip != null) {
            homeViewModel.toggleChip(chip)
            onComplete()
        } else {
            homeViewModel.refresh(onComplete)
        }
    }

    fun loadMoreSections() = homeViewModel.loadMoreSections()

    fun refresh() = fetchHomeData(selectedChip?.params)

    fun toggleChip(chip: Chip?) {
        homeViewModel.toggleChip(chip)
    }

    fun pinSpeedDialItem(item: YTItem) = homeViewModel.pinSpeedDialItem(item)

    fun unpinSpeedDialItem(id: String) = homeViewModel.unpinSpeedDialItem(id)

    fun moveSpeedDialItemEarlier(id: String) = homeViewModel.moveSpeedDialItemEarlier(id)

    fun moveSpeedDialItemLater(id: String) = homeViewModel.moveSpeedDialItemLater(id)

    fun setSpeedDialSurprisePinned(pinned: Boolean) = homeViewModel.setSpeedDialSurprisePinned(pinned)

    fun fetchLibraryData(force: Boolean = false) = libraryViewModel.refresh(force)

    fun createPlaylist(
        name: String,
        onResult: (Result<String>) -> Unit,
    ) {
        AppState.scope.launch {
            val result = withContext(Dispatchers.IO) { GlobalYouTubeRepository.instance.createPlaylist(name) }
            result.onSuccess { playlistId ->
                withContext(Dispatchers.IO) {
                    database.dao().insert(
                        PlaylistEntity(
                            name = name.trim(),
                            browseId = playlistId.removePrefix("VL"),
                            isEditable = true,
                            isAutoSync = true,
                        ),
                    )
                }
                fetchLibraryData(force = true)
            }
            onResult(result)
        }
    }

    fun renamePlaylist(
        playlist: PlaylistItem,
        name: String,
        onResult: (Result<Unit>) -> Unit,
    ) {
        AppState.scope.launch {
            val result =
                withContext(Dispatchers.IO) {
                    GlobalYouTubeRepository.instance.renamePlaylist(playlist.id, name).also { mutation ->
                        mutation.onSuccess {
                            database.dao().findPlaylistEntity(playlist.id)?.let { entity ->
                                database.dao().update(entity.copy(name = name.trim()))
                            }
                        }
                    }
                }
            if (result.isSuccess) fetchLibraryData(force = true)
            onResult(result)
        }
    }

    fun deletePlaylist(
        playlist: PlaylistItem,
        onResult: (Result<Unit>) -> Unit,
    ) {
        AppState.scope.launch {
            val result =
                withContext(Dispatchers.IO) {
                    GlobalYouTubeRepository.instance.deletePlaylist(playlist.id).also { mutation ->
                        mutation.onSuccess {
                            database.dao().findPlaylistEntity(playlist.id)?.let { database.dao().delete(it) }
                        }
                    }
                }
            if (result.isSuccess) fetchLibraryData(force = true)
            onResult(result)
        }
    }

    private fun applyBlockedContentFilter() {
        librarySections = mapOf("Library" to BlockedContent.filterItems(unfilteredLibraryItems))
    }
}
