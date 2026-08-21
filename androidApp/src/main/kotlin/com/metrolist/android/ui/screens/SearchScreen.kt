/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Interactive Search Screen - Complete stuff/app implementation with navigation and actions
 */

package com.metrolist.android.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalIsTv
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.Navigator
import com.metrolist.android.ui.Screen
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.components.primitives.ArtworkImage
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.ui.menu.rememberSpeedDialToggle
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.android.ui.utils.artistArtworkShape
import com.metrolist.android.ui.utils.playSong
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.android.viewmodels.PlayerViewModel
import com.metrolist.android.viewmodels.SearchViewModel
import com.metrolist.shared.api.innertube.utils.YouTubeUrlParser
import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.constants.NavigationBarHeight
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SearchSuggestions
import com.metrolist.shared.model.SearchSummaryPage
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.ChipShelf
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.ComponentShapes
import com.metrolist.shared.viewmodels.SearchPresentation
import com.metrolist.shared.viewmodels.searchPresentation
import com.valentinilk.shimmer.shimmer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import androidx.compose.material3.SearchBar as MaterialSearchBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    navigator: Navigator,
    initialQuery: String? = null,
    searchViewModel: SearchViewModel = koinViewModel(),
    playerViewModel: PlayerViewModel = koinViewModel(),
) {
    val searchUiState by searchViewModel.uiState.collectAsState()
    val query = searchUiState.query
    val isSearching = searchUiState.isSearching
    val isQuerySubmitted = searchUiState.isQuerySubmitted
    val searchSummary = searchUiState.searchSummary
    val filteredResults = searchUiState.filteredResults
    val selectedFilterState = searchUiState.selectedFilter
    val searchHistory = searchUiState.searchHistory
    val recentSearchItems = searchUiState.recentSearchItems
    val hasSearched = searchUiState.hasSearched
    val searchSuggestions = searchUiState.searchSuggestions
    val isLoadingMore = searchUiState.isLoadingMore

    val playerUiState by playerViewModel.uiState.collectAsState()
    val currentSong = playerUiState.currentSong
    val isPlaying = playerUiState.isPlaying
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resources = LocalResources.current

    var showSongMenu by remember { mutableStateOf<SongItem?>(null) }
    var showAlbumMenu by remember { mutableStateOf<AlbumItem?>(null) }
    var showArtistMenu by remember { mutableStateOf<ArtistItem?>(null) }
    var showPlaylistMenu by remember { mutableStateOf<PlaylistItem?>(null) }

    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val isTv = LocalIsTv.current
    val isKeyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val bottomOverlayInset =
        if (isKeyboardVisible) {
            0.dp
        } else if (miniPlayerInset > 0.dp) {
            miniPlayerInset
        } else {
            NavigationBarHeight
        }
    val focusRequester = remember { FocusRequester() }
    val predictivePreviewFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val voiceSearchEnabled = Settings.shared.voiceSearchEnabled
    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }
    var predictiveBackInProgress by remember { mutableStateOf(false) }
    var suppressNextContentTransition by remember { mutableStateOf(false) }
    var showFloatingAction by remember { mutableStateOf(true) }
    val fabNestedScrollConnection =
        remember {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (source == NestedScrollSource.UserInput) {
                        when {
                            available.y < -1f -> showFloatingAction = false
                            available.y > 1f -> showFloatingAction = true
                        }
                    }
                    return Offset.Zero
                }
            }
        }

    val returnToMainSearch = {
        selectedFilterState?.let { searchViewModel.clearFilter() }
        searchViewModel.resetSearch()
    }

    val routeYouTubeUrl: (String) -> Boolean = { text ->
        when (val parsed = YouTubeUrlParser.parse(text)) {
            null -> {
                false
            }

            is YouTubeUrlParser.ParsedUrl.Video -> {
                scope.launch {
                    val info =
                        runCatching {
                            GlobalYouTubeRepository.instance.getSongPlayerInformation(parsed.id)
                        }.getOrNull()
                    val song =
                        SongItem(
                            id = parsed.id,
                            title = info?.title ?: parsed.id,
                            thumbnail = info?.thumbnail,
                            artists = listOf(ArtistTiny(id = null, name = info?.artist ?: resources.getString(R.string.youtube_music))),
                            album = null,
                            duration = info?.durationSeconds,
                        )
                    playerConnection?.playSong(song, "")
                }
                searchViewModel.resetSearch()
                true
            }

            is YouTubeUrlParser.ParsedUrl.Playlist -> {
                searchViewModel.resetSearch()
                navigator.navigate(Screen.Playlist(parsed.id))
                true
            }

            is YouTubeUrlParser.ParsedUrl.Album -> {
                searchViewModel.resetSearch()
                navigator.navigate(Screen.Album(parsed.id))
                true
            }

            is YouTubeUrlParser.ParsedUrl.Artist -> {
                searchViewModel.resetSearch()
                navigator.navigate(Screen.Artist(parsed.id))
                true
            }
        }
    }
    val submitSearch: (String) -> Unit = { searchText ->
        val normalized = searchText.trim()
        if (normalized.isNotEmpty()) {
            keyboardController?.hide()
            focusManager.clearFocus(force = true)
            if (!routeYouTubeUrl(normalized)) {
                searchViewModel.onQueryChange(normalized)
                searchViewModel.searchQuery(normalized)
            }
        }
    }
    val voiceSearchLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                result.data
                    ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                    ?.firstOrNull()
                    ?.let(submitSearch)
            }
        }
    val launchVoiceSearch = {
        val intent =
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PROMPT, resources.getString(R.string.voice_search_prompt))
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
        if (intent.resolveActivity(context.packageManager) != null) {
            voiceSearchLauncher.launch(intent)
        } else {
            Toast.makeText(context, R.string.voice_search_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(initialQuery) {
        val queryFromIntent = initialQuery?.trim().orEmpty()
        if (queryFromIntent.isNotEmpty() && queryFromIntent != query) {
            submitSearch(queryFromIntent)
        }
    }

    PredictiveBackHandler(enabled = isQuerySubmitted) { progress ->
        try {
            progress.collect { backEvent ->
                predictiveBackInProgress = true
                predictiveBackProgress = backEvent.progress
            }
            suppressNextContentTransition = true
            returnToMainSearch()
            predictiveBackProgress = 0f
            predictiveBackInProgress = false
        } catch (_: CancellationException) {
            predictiveBackProgress = 0f
            predictiveBackInProgress = false
            // Gesture was cancelled; keep showing the submitted results.
        }
    }

    LaunchedEffect(isQuerySubmitted, initialQuery, isTv) {
        if (isTv) {
            keyboardController?.hide()
        } else if (!isQuerySubmitted && initialQuery.isNullOrBlank()) {
            focusRequester.requestFocus()
        }
    }

    LaunchedEffect(isQuerySubmitted) {
        if (isQuerySubmitted) {
            if (isTv) {
                focusRequester.requestFocus()
                keyboardController?.hide()
            } else {
                keyboardController?.hide()
                focusManager.clearFocus(force = true)
            }
        } else {
            predictiveBackProgress = 0f
            predictiveBackInProgress = false
        }
    }

    val backProgress = if (isQuerySubmitted && predictiveBackInProgress) predictiveBackProgress else 0f

    LaunchedEffect(isQuerySubmitted, suppressNextContentTransition) {
        if (!isQuerySubmitted && suppressNextContentTransition) {
            suppressNextContentTransition = false
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
    ) { paddingValues ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .nestedScroll(fabNestedScrollConnection),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (backProgress > 0f) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .graphicsLayer {
                                alpha = backProgress
                                val scale = 0.96f + (0.04f * backProgress)
                                scaleX = scale
                                scaleY = scale
                            },
                ) {
                    SearchBar(
                        query = "",
                        onQueryChange = {},
                        onSearch = {},
                        onClear = {},
                        onBack = {},
                        onMicrophoneClick =
                            if (voiceSearchEnabled) {
                                launchVoiceSearch
                            } else {
                                { navigator.navigate(Screen.Recognition) }
                            },
                        microphoneContentDescription =
                            stringResource(
                                if (voiceSearchEnabled) R.string.voice_search else R.string.recognize_music,
                            ),
                        isQuerySubmitted = false,
                        focusRequester = predictivePreviewFocusRequester,
                    )

                    SearchEmptyState(
                        recentSearchItems = recentSearchItems,
                        searchHistory = searchHistory,
                        onRecentItemClick = { item ->
                            when (item) {
                                is SongItem -> playSong(item, playerConnection, scope)
                                is AlbumItem -> navigator.navigate(Screen.Album(item.id))
                                is ArtistItem -> navigator.navigate(Screen.Artist(item.id))
                                is PlaylistItem -> navigator.navigate(Screen.Playlist(item.id))
                                else -> Unit
                            }
                        },
                        onHistoryItemClick = searchViewModel::searchFromHistory,
                        onHistoryItemInsert = { historyItem ->
                            searchViewModel.onQueryChange(historyItem)
                            focusRequester.requestFocus()
                            keyboardController?.show()
                        },
                        onRemoveHistoryItem = searchViewModel::removeSearchHistoryItem,
                        onClearHistory = searchViewModel::clearSearchHistory,
                        onRemoveRecentItem = searchViewModel::removeRecentPlayedSearchSong,
                        onClearRecentItems = searchViewModel::clearRecentPlayedSearchSongs,
                        bottomContentPadding = bottomOverlayInset,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .widthIn(max = 840.dp)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .graphicsLayer {
                            if (backProgress > 0f) {
                                translationX = size.width * 0.32f * backProgress
                                alpha = 1f - (0.28f * backProgress)
                                val scale = 1f - (0.04f * backProgress)
                                scaleX = scale
                                scaleY = scale
                            }
                        },
            ) {
                SearchBar(
                    query = query,
                    onQueryChange = searchViewModel::onQueryChange,
                    onSearch = submitSearch,
                    onClear = {
                        searchViewModel.onQueryChange("")
                    },
                    onBack = returnToMainSearch,
                    onMicrophoneClick =
                        if (voiceSearchEnabled) {
                            launchVoiceSearch
                        } else {
                            { navigator.navigate(Screen.Recognition) }
                        },
                    microphoneContentDescription =
                        stringResource(
                            if (voiceSearchEnabled) R.string.voice_search else R.string.recognize_music,
                        ),
                    isQuerySubmitted = isQuerySubmitted,
                    focusRequester = focusRequester,
                )

                val contentState = searchPresentation(query, isQuerySubmitted, searchSuggestions != null)

                AnimatedContent(
                    targetState = contentState,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        if (suppressNextContentTransition) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0)) using SizeTransform(clip = false)
                        } else {
                            (
                                fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                                    slideInVertically(
                                        animationSpec =
                                            spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow,
                                            ),
                                    ) { it / 18 }
                            ) togetherWith
                                (
                                    fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                                        slideOutVertically(
                                            animationSpec =
                                                spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMedium,
                                                ),
                                        ) { -it / 24 }
                                ) using SizeTransform(clip = false)
                        }
                    },
                    label = "Search content transition",
                ) { state ->
                    when (state) {
                        SearchPresentation.SUGGESTIONS -> {
                            searchSuggestions?.let { suggestions ->
                                SearchSuggestionsList(
                                    suggestions = suggestions,
                                    onSuggestionClick = submitSearch,
                                    onSuggestionInsert = { suggestion ->
                                        searchViewModel.onQueryChange(suggestion)
                                        focusRequester.requestFocus()
                                        keyboardController?.show()
                                    },
                                    bottomContentPadding = bottomOverlayInset,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }

                        SearchPresentation.IDLE -> {
                            SearchEmptyState(
                                recentSearchItems = recentSearchItems,
                                searchHistory = searchHistory,
                                onRecentItemClick = { item ->
                                    when (item) {
                                        is SongItem -> playSong(item, playerConnection, scope)
                                        is AlbumItem -> navigator.navigate(Screen.Album(item.id))
                                        is ArtistItem -> navigator.navigate(Screen.Artist(item.id))
                                        is PlaylistItem -> navigator.navigate(Screen.Playlist(item.id))
                                        else -> Unit
                                    }
                                },
                                onHistoryItemClick = submitSearch,
                                onHistoryItemInsert = { historyItem ->
                                    searchViewModel.onQueryChange(historyItem)
                                    focusRequester.requestFocus()
                                    keyboardController?.show()
                                },
                                onRemoveHistoryItem = searchViewModel::removeSearchHistoryItem,
                                onClearHistory = searchViewModel::clearSearchHistory,
                                onRemoveRecentItem = searchViewModel::removeRecentPlayedSearchSong,
                                onClearRecentItems = searchViewModel::clearRecentPlayedSearchSongs,
                                bottomContentPadding = bottomOverlayInset,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        SearchPresentation.RESULTS -> {
                            SearchResultsList(
                                selectedFilter = selectedFilterState,
                                onFilterSelected = { filter ->
                                    if (filter == null) {
                                        selectedFilterState?.let { searchViewModel.clearFilter() }
                                    } else {
                                        searchViewModel.searchFiltered(filter)
                                    }
                                },
                                isSearching = isSearching,
                                isLoadingMore = isLoadingMore,
                                searchSummary = searchSummary,
                                filteredResults = filteredResults,
                                onLoadMore = searchViewModel::loadMoreFilteredResults,
                                currentSong = currentSong,
                                isPlaying = isPlaying,
                                hasSearched = hasSearched,
                                query = query,
                                onSongClick = { song ->
                                    searchViewModel.addPlayedSearchSong(song)
                                    playSong(song, playerConnection, scope)
                                },
                                onSongMenuClick = { showSongMenu = it },
                                onAlbumClick = { album ->
                                    navigator.navigate(Screen.Album(album.id))
                                },
                                onAlbumMenuClick = { showAlbumMenu = it },
                                onArtistClick = { artist ->
                                    navigator.navigate(Screen.Artist(artist.id))
                                },
                                onArtistMenuClick = { showArtistMenu = it },
                                onPlaylistClick = { playlist ->
                                    navigator.navigate(Screen.Playlist(playlist.id))
                                },
                                onPlaylistMenuClick = { showPlaylistMenu = it },
                                onPodcastClick = { podcast ->
                                    navigator.navigate(Screen.Podcast(podcast.id))
                                },
                                onEpisodeClick = { episode ->
                                    playSong(episode.toSongItem(), playerConnection, scope)
                                },
                                bottomContentPadding = bottomOverlayInset,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showFloatingAction,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = bottomOverlayInset + 16.dp),
            ) {
                FloatingActionButton(
                    onClick = { navigator.navigate(Screen.Recognition) },
                    shape = RoundedCornerShape(12.dp),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.Equalizer,
                        contentDescription = stringResource(R.string.recognize_music),
                    )
                }
            }
        }
    }

    showSongMenu?.let { song ->
        SongMenu(
            song = song,
            isLiked = SongLikeState.isLiked(song.id),
            onDismiss = { showSongMenu = null },
            onPlayNext = { playerConnection?.addToQueue(song, playNext = true) },
            onAddToQueue = { playerConnection?.addToQueue(song) },
            onLike = { SongLikeState.toggleLike(song) },
            onShare = {
                val shareIntent =
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${song.id}")
                    }
                val chooser = Intent.createChooser(shareIntent, resources.getString(R.string.share_song))
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivitySafely(chooser)
            },
            onGoToAlbum = { song.album?.id?.let { navigator.navigate(Screen.Album(it)) } },
            onGoToArtist = {
                song.artists
                    .firstOrNull()
                    ?.id
                    ?.let { navigator.navigate(Screen.Artist(it)) }
            },
        )
    }

    showAlbumMenu?.let { album ->
        AlbumContextMenu(
            album = album,
            onDismiss = { showAlbumMenu = null },
            onPlayAlbum = {
                showAlbumMenu = null
                scope.launch {
                    GlobalYouTubeRepository.instance.getAlbum(album.id)?.songs?.takeIf { it.isNotEmpty() }?.let {
                        playerConnection?.playQueue(it, 0, album.title)
                    }
                }
            },
            onAddToQueue = {
                showAlbumMenu = null
                scope.launch {
                    GlobalYouTubeRepository.instance.getAlbum(album.id)?.songs.orEmpty().forEach {
                        playerConnection?.addToQueue(it)
                    }
                }
            },
            onShare = {
                showAlbumMenu = null
                context.copyTextToClipboard(resources.getString(R.string.album_link), "https://music.youtube.com/browse/${album.id}")
            },
        )
    }

    showArtistMenu?.let { artist ->
        ArtistContextMenu(
            artist = artist,
            onDismiss = { showArtistMenu = null },
            onShuffleArtist = {
                showArtistMenu = null
                scope.launch {
                    GlobalYouTubeRepository.instance.getArtistSongs(artist.id).shuffled().takeIf { it.isNotEmpty() }?.let {
                        playerConnection?.playQueue(it, 0, artist.title)
                    }
                }
            },
            onShare = {
                showArtistMenu = null
                context.copyTextToClipboard(resources.getString(R.string.artist_link), "https://music.youtube.com/channel/${artist.id}")
            },
        )
    }

    showPlaylistMenu?.let { playlist ->
        PlaylistContextMenu(
            playlist = playlist,
            onDismiss = { showPlaylistMenu = null },
            onPlayPlaylist = {
                showPlaylistMenu = null
                scope.launch {
                    GlobalYouTubeRepository.instance
                        .getPlaylist(playlist.id)
                        .playlistSongs()
                        .takeIf { it.isNotEmpty() }
                        ?.let { playerConnection?.playQueue(it, 0, playlist.title) }
                }
            },
            onShufflePlaylist = {
                showPlaylistMenu = null
                scope.launch {
                    GlobalYouTubeRepository.instance
                        .getPlaylist(playlist.id)
                        .playlistSongs()
                        .shuffled()
                        .takeIf { it.isNotEmpty() }
                        ?.let { playerConnection?.playQueue(it, 0, playlist.title) }
                }
            },
            onShare = {
                showPlaylistMenu = null
                context.copyTextToClipboard(
                    resources.getString(R.string.playlist_link),
                    "https://music.youtube.com/playlist?list=${playlist.id.removePrefix("VL")}",
                )
            },
        )
    }
}

@Composable
private fun SearchEnterMotion(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = true,
        enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)),
        modifier = modifier,
    ) {
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
    onMicrophoneClick: () -> Unit,
    microphoneContentDescription: String,
    isQuerySubmitted: Boolean,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val searchBarColors =
        SearchBarDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    val textFieldState = rememberTextFieldState(initialText = query)
    val latestQuery by rememberUpdatedState(query)
    val latestOnQueryChange by rememberUpdatedState(onQueryChange)

    LaunchedEffect(query) {
        if (textFieldState.text.toString() != query) {
            textFieldState.setTextAndPlaceCursorAtEnd(query)
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .collect { text ->
                if (text != latestQuery) {
                    latestOnQueryChange(text)
                }
            }
    }

    // Results are rendered by SearchScreen, so keep the Material container collapsed while the
    // input field remains focusable and uses search-field semantics.
    MaterialSearchBar(
        inputField = {
            SearchBarDefaults.InputField(
                state = textFieldState,
                onSearch = onSearch,
                expanded = true,
                onExpandedChange = {},
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_songs_artists_podcasts),
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                    )
                },
                leadingIcon = {
                    if (isQuerySubmitted) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    } else {
                        Icon(
                            imageVector = MetrolistIcons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                },
                trailingIcon = {
                    AnimatedContent(
                        targetState = query.isNotEmpty(),
                        label = "Search trailing actions",
                    ) { hasQuery ->
                        if (hasQuery) {
                            IconButton(
                                onClick = onClear,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = MetrolistIcons.Default.Clear,
                                    contentDescription = stringResource(R.string.clear),
                                )
                            }
                        } else {
                            IconButton(
                                onClick = onMicrophoneClick,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = MetrolistIcons.Rounded.Mic,
                                    contentDescription = microphoneContentDescription,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                },
                colors = searchBarColors.inputFieldColors,
            )
        },
        expanded = false,
        onExpandedChange = {},
        modifier =
            modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec =
                        spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                ).padding(horizontal = 16.dp, vertical = 4.dp),
        colors = searchBarColors,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        windowInsets = WindowInsets(0),
        content = {},
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchEmptyState(
    recentSearchItems: List<YTItem>,
    searchHistory: List<String>,
    onRecentItemClick: (YTItem) -> Unit,
    onHistoryItemClick: (String) -> Unit,
    onHistoryItemInsert: (String) -> Unit,
    onRemoveHistoryItem: (String) -> Unit = {},
    onClearHistory: () -> Unit,
    onRemoveRecentItem: (YTItem) -> Unit,
    onClearRecentItems: () -> Unit,
    bottomContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    var historyItemToRemove by remember { mutableStateOf<String?>(null) }
    var recentItemToRemove by remember { mutableStateOf<YTItem?>(null) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    var confirmClearRecent by remember { mutableStateOf(false) }
    val removeRecentSearchLabel = stringResource(R.string.remove_recent_search_action)
    val removeRecentItemLabel = stringResource(R.string.remove_recent_search_item_action)

    historyItemToRemove?.let { item ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.remove_recent_search_question),
            text = stringResource(R.string.remove_recent_search_description, item),
            onConfirm = {
                onRemoveHistoryItem(item)
                historyItemToRemove = null
            },
            onDismiss = { historyItemToRemove = null },
        )
    }

    recentItemToRemove?.let { item ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.remove_from_recent_question),
            text = stringResource(R.string.remove_recent_search_item_description, item.title),
            onConfirm = {
                onRemoveRecentItem(item)
                recentItemToRemove = null
            },
            onDismiss = { recentItemToRemove = null },
        )
    }

    if (confirmClearHistory) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.clear_recent_searches_question),
            text = stringResource(R.string.delete_all_recent_searches_question),
            onConfirm = {
                onClearHistory()
                confirmClearHistory = false
            },
            onDismiss = { confirmClearHistory = false },
        )
    }

    if (confirmClearRecent) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.clear_recent_from_searches_question),
            text = stringResource(R.string.delete_all_recent_from_searches_question),
            onConfirm = {
                onClearRecentItems()
                confirmClearRecent = false
            },
            onDismiss = { confirmClearRecent = false },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 8.dp + bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        if (recentSearchItems.isNotEmpty()) {
            item {
                RecentSectionTitle(
                    title = stringResource(R.string.recent_from_searches),
                    onClearClick = { confirmClearRecent = true },
                )
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    modifier = Modifier.focusGroup().focusRestorer(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                ) {
                    items(recentSearchItems.take(10), key = { it.id }) { item ->
                        RecentSearchItemCard(
                            item = item,
                            onClick = { onRecentItemClick(item) },
                            onLongClickLabel = removeRecentItemLabel,
                            onLongClick = { recentItemToRemove = item },
                        )
                    }
                }
            }
        }

        if (searchHistory.isNotEmpty()) {
            item {
                RecentSectionTitle(
                    title = stringResource(R.string.recent_searches),
                    onClearClick = { confirmClearHistory = true },
                )
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    searchHistory.take(8).forEach { historyItem ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp)
                                    .combinedClickable(
                                        onClick = { onHistoryItemClick(historyItem) },
                                        onLongClickLabel = removeRecentSearchLabel,
                                        onLongClick = { historyItemToRemove = historyItem },
                                    ).padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Icon(
                                MetrolistIcons.Outlined.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                            Text(
                                text = historyItem,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            IconButton(
                                onClick = { onHistoryItemInsert(historyItem) },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.use_search_text),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp).rotate(45f),
                                )
                            }
                        }
                    }
                }
            }
        } else if (recentSearchItems.isEmpty()) {
            item {
                Box(
                    modifier = Modifier.fillParentMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.start_typing_to_search_music),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentSectionTitle(
    title: String,
    onClearClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onClearClick) {
            Icon(
                imageVector = MetrolistIcons.Default.Close,
                contentDescription = stringResource(R.string.clear_section, title),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ConfirmDeleteDialog(
    title: String,
    text: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentSearchItemCard(
    item: YTItem,
    onClick: () -> Unit,
    onLongClickLabel: String,
    onLongClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .width(115.dp)
                .combinedClickable(
                    onClick = onClick,
                    onLongClickLabel = onLongClickLabel,
                    onLongClick = onLongClick,
                ),
    ) {
        ArtworkImage(
            url = item.thumbnail,
            modifier = Modifier.size(115.dp),
            shape = ComponentShapes.ThumbnailShape,
            contentScale = ContentScale.Crop,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
        )
        val subtitle = searchItemSubtitle(item)
        if (subtitle.isNotEmpty()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SearchSuggestionsList(
    suggestions: SearchSuggestions,
    onSuggestionClick: (String) -> Unit,
    onSuggestionInsert: (String) -> Unit,
    bottomContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val querySuggestions = suggestions.queries.take(5)
    val recommendedItems = suggestions.recommendedItems.take(6)

    LazyColumn(
        modifier =
            modifier
                .fillMaxWidth()
                .imePadding()
                .focusGroup()
                .focusRestorer(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp + bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Query suggestions
        if (querySuggestions.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.suggestions),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
                )
            }
            itemsIndexed(querySuggestions, key = { index, suggestion -> "${suggestion}_$index" }) { index, suggestion ->
                SearchSuggestionRow(
                    suggestion = suggestion,
                    shape = searchListItemShape(index, querySuggestions.size),
                    onClick = { onSuggestionClick(suggestion) },
                    onInsertClick = { onSuggestionInsert(suggestion) },
                )
            }
        }

        // Recommended items
        if (recommendedItems.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.recommended),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 10.dp),
                )
            }
            itemsIndexed(recommendedItems, key = { index, item -> "${item.id}_$index" }) { index, item ->
                SearchRecommendationRow(
                    item = item,
                    index = index,
                    shape = searchListItemShape(index, recommendedItems.size),
                    onClick = { onSuggestionClick(item.title) },
                )
            }
        }
    }
}

@Composable
private fun SearchSuggestionRow(
    suggestion: String,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    onInsertClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .tvFocusHighlight(shape)
                    .border(
                        width = if (isFocused) 2.dp else 0.dp,
                        color = if (isFocused) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
                        shape = shape,
                    ).onPreviewKeyEvent { event ->
                        if (isFocused &&
                            event.type == KeyEventType.KeyUp &&
                            (event.key == Key.Enter || event.key == Key.DirectionCenter)
                        ) {
                            onClick()
                            true
                        } else {
                            false
                        }
                    }.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    ).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(100.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        MetrolistIcons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = suggestion,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onInsertClick,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.use_suggestion),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp).rotate(45f),
                )
            }
        }
    }
}

@Composable
private fun SearchRecommendationRow(
    item: YTItem,
    index: Int,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
) {
    val artworkShape =
        when (item) {
            is ArtistItem -> artistArtworkShape(index, item.title)
            is PodcastItem -> RoundedCornerShape(100.dp)
            else -> ComponentShapes.ThumbnailShape
        }

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .tvFocusHighlight(shape)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ArtworkImage(
                url = item.thumbnail,
                modifier = Modifier.size(52.dp),
                shape = artworkShape,
                contentScale = ContentScale.Crop,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = quickSearchItemSubtitle(item),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun searchListItemShape(
    index: Int,
    itemCount: Int,
): RoundedCornerShape =
    when {
        itemCount == 1 -> {
            RoundedCornerShape(ComponentShapes.SearchExteriorCornerRadius)
        }

        index == 0 -> {
            RoundedCornerShape(
                topStart = ComponentShapes.SearchExteriorCornerRadius,
                topEnd = ComponentShapes.SearchExteriorCornerRadius,
                bottomStart = ComponentShapes.SearchItemCornerRadius,
                bottomEnd = ComponentShapes.SearchItemCornerRadius,
            )
        }

        index == itemCount - 1 -> {
            RoundedCornerShape(
                topStart = ComponentShapes.SearchItemCornerRadius,
                topEnd = ComponentShapes.SearchItemCornerRadius,
                bottomStart = ComponentShapes.SearchExteriorCornerRadius,
                bottomEnd = ComponentShapes.SearchExteriorCornerRadius,
            )
        }

        else -> {
            RoundedCornerShape(ComponentShapes.SearchItemCornerRadius)
        }
    }

@Composable
private fun SearchResultsList(
    selectedFilter: SearchFilter?,
    onFilterSelected: (SearchFilter?) -> Unit,
    isSearching: Boolean,
    isLoadingMore: Boolean,
    searchSummary: SearchSummaryPage?,
    filteredResults: com.metrolist.shared.model.SearchResultPage?,
    onLoadMore: () -> Unit,
    currentSong: PlayerViewModel.SongUiModel?,
    isPlaying: Boolean,
    hasSearched: Boolean,
    query: String,
    onSongClick: (SongItem) -> Unit,
    onSongMenuClick: (SongItem) -> Unit,
    onAlbumClick: (AlbumItem) -> Unit,
    onAlbumMenuClick: (AlbumItem) -> Unit,
    onArtistClick: (ArtistItem) -> Unit,
    onArtistMenuClick: (ArtistItem) -> Unit,
    onPlaylistClick: (PlaylistItem) -> Unit,
    onPlaylistMenuClick: (PlaylistItem) -> Unit,
    onPodcastClick: (PodcastItem) -> Unit,
    onEpisodeClick: (EpisodeItem) -> Unit,
    bottomContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val summaries = searchSummary?.summaries.orEmpty()
    val filteredItems = filteredResults?.items.orEmpty()
    val showingFilteredResults = selectedFilter != null && filteredResults != null
    val allResultsEmpty = summaries.all { it.items.isEmpty() }
    val showNoResults = hasSearched && !isSearching && if (showingFilteredResults) filteredItems.isEmpty() else allResultsEmpty
    val listState = rememberLazyListState()

    LaunchedEffect(selectedFilter, filteredResults?.continuation, filteredItems.size, isLoadingMore) {
        snapshotFlow {
            listState.layoutInfo.totalItemsCount > 0 && !listState.canScrollForward
        }.distinctUntilChanged().collect { atEnd ->
            if (atEnd && showingFilteredResults && filteredResults.continuation != null && !isLoadingMore) {
                onLoadMore()
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.focusGroup().focusRestorer(),
        contentPadding = PaddingValues(bottom = 24.dp + bottomContentPadding),
    ) {
        item(key = "search_filter_chips") {
            ChipShelf(
                options = searchFilterOptions.filterNot { it == SearchFilter.VIDEO && Settings.shared.hideVideoSongs },
                selectedOption = selectedFilter,
                onSelectionChange = onFilterSelected,
                label = ::searchFilterLabel,
                allLabel = stringResource(R.string.filter_all),
            )
        }

        if (isSearching) {
            item(key = "search_shimmer") {
                SearchEnterMotion {
                    SearchResultsShimmer()
                }
            }
            return@LazyColumn
        }

        if (showNoResults) {
            item(key = "no_results") {
                SearchEnterMotion(modifier = Modifier.fillParentMaxSize()) {
                    NoResultsFound(modifier = Modifier.fillParentMaxSize())
                }
            }
            return@LazyColumn
        }

        if (showingFilteredResults) {
            item(key = "filtered_results") {
                SearchEnterMotion {
                    SearchResultGroup(
                        items = filteredItems,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        onSongClick = onSongClick,
                        onSongMenuClick = onSongMenuClick,
                        onAlbumClick = onAlbumClick,
                        onAlbumMenuClick = onAlbumMenuClick,
                        onArtistClick = onArtistClick,
                        onArtistMenuClick = onArtistMenuClick,
                        onPlaylistClick = onPlaylistClick,
                        onPlaylistMenuClick = onPlaylistMenuClick,
                        onPodcastClick = onPodcastClick,
                        onEpisodeClick = onEpisodeClick,
                    )
                }
            }
            if (isLoadingMore) {
                item(key = "filtered_results_loading") {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(80.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ContainedLoadingIndicator()
                    }
                }
            }
        } else {
            summaries.forEachIndexed { index, summary ->
                if (summary.items.isNotEmpty()) {
                    item(key = "section_${index}_${summary.title}") {
                        SearchEnterMotion {
                            SearchResultGroup(
                                title = searchSectionTitle(summary.title, index),
                                items = summary.items,
                                currentSong = currentSong,
                                isPlaying = isPlaying,
                                onSongClick = onSongClick,
                                onSongMenuClick = onSongMenuClick,
                                onAlbumClick = onAlbumClick,
                                onAlbumMenuClick = onAlbumMenuClick,
                                onArtistClick = onArtistClick,
                                onArtistMenuClick = onArtistMenuClick,
                                onPlaylistClick = onPlaylistClick,
                                onPlaylistMenuClick = onPlaylistMenuClick,
                                onPodcastClick = onPodcastClick,
                                onEpisodeClick = onEpisodeClick,
                            )
                        }
                    }
                    item(key = "section_gap_$index") {
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultGroup(
    title: String? = null,
    items: List<YTItem>,
    currentSong: PlayerViewModel.SongUiModel?,
    isPlaying: Boolean,
    onSongClick: (SongItem) -> Unit,
    onSongMenuClick: (SongItem) -> Unit,
    onAlbumClick: (AlbumItem) -> Unit,
    onAlbumMenuClick: (AlbumItem) -> Unit,
    onArtistClick: (ArtistItem) -> Unit,
    onArtistMenuClick: (ArtistItem) -> Unit,
    onPlaylistClick: (PlaylistItem) -> Unit,
    onPlaylistMenuClick: (PlaylistItem) -> Unit,
    onPodcastClick: (PodcastItem) -> Unit,
    onEpisodeClick: (EpisodeItem) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (title != null) {
            SectionHeader(title = title)
        }
        items.forEach { item ->
            SearchResultItem(
                item = item,
                currentSong = currentSong,
                isPlaying = isPlaying,
                onSongClick = onSongClick,
                onSongMenuClick = onSongMenuClick,
                onAlbumClick = onAlbumClick,
                onAlbumMenuClick = onAlbumMenuClick,
                onArtistClick = onArtistClick,
                onArtistMenuClick = onArtistMenuClick,
                onPlaylistClick = onPlaylistClick,
                onPlaylistMenuClick = onPlaylistMenuClick,
                onPodcastClick = onPodcastClick,
                onEpisodeClick = onEpisodeClick,
            )
        }
    }
}

@Composable
private fun SearchResultsShimmer() {
    Column(
        modifier = Modifier.fillMaxWidth().shimmer(),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        repeat(3) { sectionIndex ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Spacer(
                    modifier =
                        Modifier
                            .padding(start = 16.dp, top = 16.dp, bottom = 4.dp)
                            .width(if (sectionIndex == 0) 160.dp else 112.dp)
                            .height(30.dp)
                            .clip(ComponentShapes.SmallThumbnailShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                )
                repeat(if (sectionIndex == 0) 2 else 4) {
                    SearchResultItemPlaceholder()
                }
            }
        }
    }
}

@Composable
private fun SearchResultItemPlaceholder() {
    Row(
        modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(
            modifier =
                Modifier
                    .size(48.dp)
                    .clip(ComponentShapes.MenuItemShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Spacer(
                modifier =
                    Modifier
                        .fillMaxWidth(0.78f)
                        .height(14.dp)
                        .clip(ComponentShapes.MenuItemShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
            )
            Spacer(
                modifier =
                    Modifier
                        .fillMaxWidth(0.48f)
                        .height(12.dp)
                        .clip(ComponentShapes.MenuItemShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        }
        Spacer(
            modifier =
                Modifier
                    .size(width = 4.dp, height = 28.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
        )
    }
}

@Composable
private fun SearchResultItem(
    item: YTItem,
    currentSong: PlayerViewModel.SongUiModel?,
    isPlaying: Boolean,
    onSongClick: (SongItem) -> Unit,
    onSongMenuClick: (SongItem) -> Unit,
    onAlbumClick: (AlbumItem) -> Unit,
    onAlbumMenuClick: (AlbumItem) -> Unit,
    onArtistClick: (ArtistItem) -> Unit,
    onArtistMenuClick: (ArtistItem) -> Unit,
    onPlaylistClick: (PlaylistItem) -> Unit,
    onPlaylistMenuClick: (PlaylistItem) -> Unit,
    onPodcastClick: (PodcastItem) -> Unit,
    onEpisodeClick: (EpisodeItem) -> Unit,
) {
    val isCurrentSong = item is SongItem && item.id == currentSong?.id
    val isActiveSong = isPlaying && isCurrentSong
    val onClick = {
        when (item) {
            is SongItem -> onSongClick(item)
            is AlbumItem -> onAlbumClick(item)
            is ArtistItem -> onArtistClick(item)
            is PlaylistItem -> onPlaylistClick(item)
            is PodcastItem -> onPodcastClick(item)
            is EpisodeItem -> onEpisodeClick(item)
            else -> Unit
        }
    }
    val onMenuClick = {
        when (item) {
            is SongItem -> onSongMenuClick(item)
            is AlbumItem -> onAlbumMenuClick(item)
            is ArtistItem -> onArtistMenuClick(item)
            is PlaylistItem -> onPlaylistMenuClick(item)
            else -> Unit
        }
    }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onClick)
                .semantics { role = Role.Button }
                .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ArtworkImage(
            url = item.thumbnail,
            modifier = Modifier.size(48.dp),
            shape = ComponentShapes.MenuItemShape,
            contentScale = ContentScale.Crop,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = if (isActiveSong) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = searchItemSubtitle(item)
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (item is SongItem || item is AlbumItem || item is ArtistItem || item is PlaylistItem) {
            IconButton(
                onClick = onMenuClick,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = MetrolistIcons.Default.MoreVert,
                    contentDescription = stringResource(R.string.more_options),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 36.dp)
                .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
    }
}

@Composable
private fun searchSectionTitle(
    title: String,
    index: Int,
): String =
    when {
        index == 0 -> stringResource(R.string.top_results)
        title.equals("Songs", ignoreCase = true) -> stringResource(R.string.tracks)
        else -> title
    }

@Composable
private fun searchFilterLabel(filter: SearchFilter): String =
    stringResource(
        when (filter) {
            SearchFilter.SONG -> R.string.tracks
            SearchFilter.VIDEO -> R.string.filter_videos
            SearchFilter.ALBUM -> R.string.filter_albums
            SearchFilter.ARTIST -> R.string.filter_artists
            SearchFilter.FEATURED_PLAYLIST -> R.string.filter_featured_playlists
            SearchFilter.COMMUNITY_PLAYLIST -> R.string.filter_community_playlists
            SearchFilter.PODCAST -> R.string.podcasts
            SearchFilter.EPISODE -> R.string.episodes
            SearchFilter.PROFILE -> R.string.profiles
        },
    )

private fun searchItemSubtitle(item: YTItem): String =
    when (item) {
        is SongItem -> {
            listOfNotNull(
                item.artists.joinToString(", ") { it.name }.takeIf { it.isNotBlank() },
                item.duration?.let(::formatDuration),
            ).joinToString(" · ")
        }

        is AlbumItem -> {
            listOfNotNull(
                item.artists.joinToString(", ") { it.name }.takeIf { it.isNotBlank() },
                item.year,
            ).joinToString(" · ")
        }

        is ArtistItem -> {
            item.monthlyListeners ?: item.subscribers.orEmpty()
        }

        is PlaylistItem -> {
            listOfNotNull(item.author, item.songCount).joinToString(" · ")
        }

        is PodcastItem -> {
            listOfNotNull(item.author, item.episodeCount).joinToString(" · ")
        }

        is EpisodeItem -> {
            listOfNotNull(
                item.author?.name,
                item.publishDateText,
                item.duration?.let(::formatDuration),
            ).joinToString(" · ")
        }

        else -> {
            ""
        }
    }

@Composable
private fun quickSearchItemSubtitle(item: YTItem): String {
    val type =
        when (item) {
            is SongItem -> stringResource(R.string.track)
            is AlbumItem -> stringResource(R.string.album)
            is ArtistItem -> stringResource(R.string.artist)
            is PlaylistItem -> stringResource(R.string.playlist)
            is PodcastItem -> stringResource(R.string.podcast)
            is EpisodeItem -> stringResource(R.string.episode)
            else -> null
        }
    return listOfNotNull(type, searchItemSubtitle(item).takeIf { it.isNotBlank() }).joinToString(" · ")
}

private fun formatDuration(durationSec: Long): String {
    val minutes = durationSec / 60
    val seconds = durationSec % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

@Composable
private fun NoResultsFound(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize().padding(top = 72.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Surface(
                shape = ComponentShapes.AlbumArtShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(width = 136.dp, height = 112.dp).rotate(-45f),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        MetrolistIcons.Outlined.Search,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp).rotate(45f),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
            Text(
                text = stringResource(R.string.no_results),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

// Context Menus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongContextMenu(
    song: SongItem,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
) {
    val speedDialToggle = rememberSpeedDialToggle(song)
    AdaptiveModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(16.dp))

            MenuAction(stringResource(R.string.play_next), MetrolistIcons.Filled.SkipNext, onPlayNext)
            MenuAction(stringResource(R.string.add_to_queue), MetrolistIcons.AutoMirrored.Filled.QueueMusic, onAddToQueue)
            MenuAction(stringResource(R.string.add_to_playlist), MetrolistIcons.AutoMirrored.Filled.PlaylistAdd, onAddToPlaylist)
            speedDialToggle.let { toggle ->
                MenuAction(
                    stringResource(if (toggle.isPinned) R.string.remove_from_speed_dial else R.string.pin_to_speed_dial),
                    MetrolistIcons.Filled.PushPin,
                ) {
                    toggle.toggle()
                    onDismiss()
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlbumContextMenu(
    album: AlbumItem,
    onDismiss: () -> Unit,
    onPlayAlbum: () -> Unit,
    onAddToQueue: () -> Unit,
    onShare: () -> Unit,
) {
    val speedDialToggle = rememberSpeedDialToggle(album)
    AdaptiveModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = album.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(16.dp))

            MenuAction(stringResource(R.string.play_album), MetrolistIcons.Filled.PlayArrow, onPlayAlbum)
            MenuAction(stringResource(R.string.add_to_queue), MetrolistIcons.AutoMirrored.Filled.QueueMusic, onAddToQueue)
            MenuAction(stringResource(R.string.share), MetrolistIcons.Outlined.Share, onShare)
            speedDialToggle.let { toggle ->
                MenuAction(
                    stringResource(if (toggle.isPinned) R.string.remove_from_speed_dial else R.string.pin_to_speed_dial),
                    MetrolistIcons.Filled.PushPin,
                ) {
                    toggle.toggle()
                    onDismiss()
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArtistContextMenu(
    artist: ArtistItem,
    onDismiss: () -> Unit,
    onShuffleArtist: () -> Unit,
    onShare: () -> Unit,
) {
    val speedDialToggle = rememberSpeedDialToggle(artist)
    AdaptiveModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = artist.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(16.dp))

            MenuAction(stringResource(R.string.shuffle_artist), MetrolistIcons.Filled.Shuffle, onShuffleArtist)
            MenuAction(stringResource(R.string.share), MetrolistIcons.Outlined.Share, onShare)
            speedDialToggle.let { toggle ->
                MenuAction(
                    stringResource(if (toggle.isPinned) R.string.remove_from_speed_dial else R.string.pin_to_speed_dial),
                    MetrolistIcons.Filled.PushPin,
                ) {
                    toggle.toggle()
                    onDismiss()
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistContextMenu(
    playlist: PlaylistItem,
    onDismiss: () -> Unit,
    onPlayPlaylist: () -> Unit,
    onShufflePlaylist: () -> Unit,
    onShare: () -> Unit,
) {
    val speedDialToggle = rememberSpeedDialToggle(playlist)
    AdaptiveModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = playlist.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(16.dp))

            MenuAction(stringResource(R.string.play_playlist), MetrolistIcons.Filled.PlayArrow, onPlayPlaylist)
            MenuAction(stringResource(R.string.shuffle_playlist), MetrolistIcons.Filled.Shuffle, onShufflePlaylist)
            MenuAction(stringResource(R.string.share), MetrolistIcons.Outlined.Share, onShare)
            speedDialToggle.let { toggle ->
                MenuAction(
                    stringResource(if (toggle.isPinned) R.string.remove_from_speed_dial else R.string.pin_to_speed_dial),
                    MetrolistIcons.Filled.PushPin,
                ) {
                    toggle.toggle()
                    onDismiss()
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MenuAction(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    ListItem(
        modifier = Modifier.clickable { onClick() },
        headlineContent = { Text(title) },
        leadingContent = { Icon(icon, contentDescription = null) },
    )
}

private fun Context.copyTextToClipboard(
    label: String,
    text: String,
) {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

private val searchFilterOptions =
    listOf(
        SearchFilter.SONG,
        SearchFilter.ALBUM,
        SearchFilter.ARTIST,
        SearchFilter.FEATURED_PLAYLIST,
        SearchFilter.VIDEO,
        SearchFilter.PODCAST,
        SearchFilter.EPISODE,
        SearchFilter.PROFILE,
    )
