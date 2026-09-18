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
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalIsTv
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.component.Material3MenuGroup
import com.metrolist.android.ui.component.Material3MenuItemData
import com.metrolist.android.ui.component.SwipeGestureHandler
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.ui.menu.rememberSpeedDialToggle
import com.metrolist.android.ui.utils.playSong
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.android.viewmodels.PlayerViewModel
import com.metrolist.android.viewmodels.SearchViewModel
import com.metrolist.innertubex.utils.YouTubeUrlParser
import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.Navigator
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.ui.screens.SearchContent
import com.metrolist.shared.ui.screens.SearchScreen
import com.metrolist.shared.ui.screens.searchContentText
import com.metrolist.shared.ui.screens.searchScreenText
import com.metrolist.shared.utils.parseYouTubeUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    navigator: Navigator,
    initialQuery: String? = null,
    onSearchResultsVisible: (Boolean) -> Unit = {},
    searchViewModel: SearchViewModel = koinViewModel(),
    playerViewModel: PlayerViewModel = koinViewModel(),
) {
    val searchUiState by searchViewModel.uiState.collectAsState()
    val query = searchUiState.query
    val isQuerySubmitted = searchUiState.isQuerySubmitted
    val selectedFilterState = searchUiState.selectedFilter

    LaunchedEffect(isQuerySubmitted) {
        onSearchResultsVisible(isQuerySubmitted)
    }

    val playerUiState by playerViewModel.uiState.collectAsState()
    val playerConnection = LocalPlayerConnection.current
    val itemContainer: @Composable (YTItem, @Composable () -> Unit) -> Unit = { item, content ->
        if (item is SongItem) {
            SwipeGestureHandler(
                onSwipeLeft = { playerConnection?.addToQueue(item) },
                onSwipeRight = { playerConnection?.addToQueue(item, playNext = true) },
                enabled = Settings.shared.swipeToSong,
                content = content,
            )
        } else {
            content()
        }
    }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resources = LocalResources.current

    var showSongMenu by remember { mutableStateOf<SongItem?>(null) }
    var showAlbumMenu by remember { mutableStateOf<AlbumItem?>(null) }
    var showArtistMenu by remember { mutableStateOf<ArtistItem?>(null) }
    var showPlaylistMenu by remember { mutableStateOf<PlaylistItem?>(null) }

    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val isTv = LocalIsTv.current
    val density = LocalDensity.current
    val fullWindowWidth =
        with(density) {
            LocalWindowInfo.current.containerSize.width
                .toDp()
        }
    val safeStartPadding =
        WindowInsets.safeDrawing
            .asPaddingValues()
            .calculateStartPadding(LocalLayoutDirection.current)
    val imeBottomInset = with(density) { WindowInsets.ime.getBottom(this).toDp() }
    val isImeVisible = imeBottomInset > 0.dp
    val bottomOverlayInset = maxOf(imeBottomInset, miniPlayerInset)
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val voiceSearchEnabled = Settings.shared.voiceSearchEnabled
    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }
    var predictiveBackInProgress by remember { mutableStateOf(false) }
    var suppressNextContentTransition by remember { mutableStateOf(false) }
    var showFloatingAction by remember { mutableStateOf(true) }

    val dismissKeyboardAndFocus = {
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
    }

    DisposableEffect(Unit) {
        onDispose {
            dismissKeyboardAndFocus()
            onSearchResultsVisible(false)
        }
    }

    val fabNestedScrollConnection =
        remember {
            object : NestedScrollConnection {
                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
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
        dismissKeyboardAndFocus()
        selectedFilterState?.let { searchViewModel.clearFilter() }
        searchViewModel.resetSearch()
    }

    LaunchedEffect(Unit) {
        searchViewModel.refreshSearchHistory()
    }

    val routeYouTubeUrl: (String) -> Boolean = { text ->
        dismissKeyboardAndFocus()
        when (val parsed = parseYouTubeUrl(text)) {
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
        contentWindowInsets = WindowInsets(0),
    ) { paddingValues ->
        BoxWithConstraints(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .nestedScroll(fabNestedScrollConnection),
            contentAlignment = Alignment.TopCenter,
        ) {
            val searchBarEndPadding =
                if (isQuerySubmitted) {
                    safeStartPadding
                } else {
                    (fullWindowWidth - maxWidth).coerceAtLeast(0.dp)
                }
            if (backProgress > 0f) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .widthIn(max = 1400.dp)
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            .graphicsLayer {
                                alpha = backProgress
                                val scale = 0.96f + (0.04f * backProgress)
                                scaleX = scale
                                scaleY = scale
                            },
                ) {
                    val sharedText = searchContentText()
                    SearchContent(
                        uiState =
                            searchUiState.copy(
                                query = "",
                                isQuerySubmitted = false,
                                hasSearched = false,
                                searchSuggestions = null,
                            ),
                        text = sharedText,
                        onItemClick = { item ->
                            dismissKeyboardAndFocus()
                            when (item) {
                                is SongItem -> playSong(item, playerConnection, scope)
                                is AlbumItem -> navigator.navigate(Screen.Album(item.id))
                                is ArtistItem -> navigator.navigate(Screen.Artist(item.id))
                                is PlaylistItem -> navigator.navigate(Screen.Playlist(item.id))
                                else -> Unit
                            }
                        },
                        onItemLongClick = { item ->
                            when (item) {
                                is SongItem -> showSongMenu = item
                                is AlbumItem -> showAlbumMenu = item
                                is ArtistItem -> showArtistMenu = item
                                is PlaylistItem -> showPlaylistMenu = item
                                else -> Unit
                            }
                        },
                        onHistoryItemClick = { historyItem ->
                            dismissKeyboardAndFocus()
                            searchViewModel.searchFromHistory(historyItem)
                        },
                        onHistoryItemInsert = { historyItem ->
                            searchViewModel.onQueryChange(historyItem)
                            focusRequester.requestFocus()
                            keyboardController?.show()
                        },
                        onRemoveHistoryItem = searchViewModel::removeSearchHistoryItem,
                        onClearHistory = searchViewModel::clearSearchHistory,
                        onRemoveRecentItem = searchViewModel::removeRecentPlayedSearchSong,
                        onClearRecentItems = searchViewModel::clearRecentPlayedSearchSongs,
                        onFilterSelected = {},
                        onLoadMore = {},
                        currentSongId = playerUiState.currentSong?.id,
                        isPlaying = playerUiState.isPlaying,
                        contentPadding = PaddingValues(bottom = bottomOverlayInset),
                        onArtistClick = { artistId ->
                            dismissKeyboardAndFocus()
                            navigator.navigate(Screen.Artist(artistId))
                        },
                        onAlbumClick = { albumId ->
                            dismissKeyboardAndFocus()
                            navigator.navigate(Screen.Album(albumId))
                        },
                        itemContainer = itemContainer,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .widthIn(max = 1400.dp)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .then(
                            if (isQuerySubmitted) {
                                Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            } else {
                                Modifier
                            },
                        ).graphicsLayer {
                            if (backProgress > 0f) {
                                translationX = size.width * 0.32f * backProgress
                                alpha = 1f - (0.28f * backProgress)
                                val scale = 1f - (0.04f * backProgress)
                                scaleX = scale
                                scaleY = scale
                            }
                        },
            ) {
                SearchScreen(
                    uiState = searchUiState,
                    text = searchScreenText(),
                    onQueryChange = searchViewModel::onQueryChange,
                    onSearch = submitSearch,
                    onBack = returnToMainSearch,
                    onItemClick = { item ->
                        dismissKeyboardAndFocus()
                        when (item) {
                            is SongItem -> {
                                searchViewModel.addPlayedSearchSong(item)
                                playSong(item, playerConnection, scope)
                            }

                            is AlbumItem -> {
                                navigator.navigate(Screen.Album(item.id))
                            }

                            is ArtistItem -> {
                                navigator.navigate(Screen.Artist(item.id))
                            }

                            is PlaylistItem -> {
                                navigator.navigate(Screen.Playlist(item.id))
                            }

                            is PodcastItem -> {
                                navigator.navigate(Screen.Podcast(item.id))
                            }

                            is EpisodeItem -> {
                                playSong(item.toSongItem(), playerConnection, scope)
                            }

                            else -> {}
                        }
                    },
                    onItemLongClick = { item ->
                        when (item) {
                            is SongItem -> showSongMenu = item
                            is AlbumItem -> showAlbumMenu = item
                            is ArtistItem -> showArtistMenu = item
                            is PlaylistItem -> showPlaylistMenu = item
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
                    onFilterSelected = { filter ->
                        if (filter == null) searchViewModel.clearFilter() else searchViewModel.searchFiltered(filter)
                    },
                    onLoadMore = searchViewModel::loadMoreFilteredResults,
                    currentSongId = playerUiState.currentSong?.id,
                    isPlaying = playerUiState.isPlaying,
                    contentPadding = PaddingValues(bottom = bottomOverlayInset + 24.dp),
                    onArtistClick = { artistId ->
                        dismissKeyboardAndFocus()
                        navigator.navigate(Screen.Artist(artistId))
                    },
                    onAlbumClick = { albumId ->
                        dismissKeyboardAndFocus()
                        navigator.navigate(Screen.Album(albumId))
                    },
                    onShuffleClick = { item ->
                        dismissKeyboardAndFocus()
                        if (item is ArtistItem) {
                            scope.launch {
                                GlobalYouTubeRepository.instance.getArtistSongs(item.id).shuffled().takeIf { it.isNotEmpty() }?.let {
                                    playerConnection?.playQueue(it, 0, item.title)
                                }
                            }
                        }
                    },
                    onMixClick = { item ->
                        dismissKeyboardAndFocus()
                        if (item is ArtistItem) {
                            scope.launch {
                                GlobalYouTubeRepository.instance.startArtistRadio(item.id).takeIf { it.isNotEmpty() }?.let {
                                    playerConnection?.playQueue(it, 0, "${item.title} Radio")
                                }
                            }
                        }
                    },
                    itemContainer = itemContainer,
                    onMicrophoneClick =
                        if (voiceSearchEnabled) {
                            launchVoiceSearch
                        } else {
                            { navigator.navigate(Screen.Recognition) }
                        },
                    focusRequester = focusRequester,
                    searchBarEndPadding = searchBarEndPadding,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            AnimatedVisibility(
                visible = showFloatingAction && !isImeVisible,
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
            onGoToArtist = { navigator.navigate(Screen.Artist(it)) },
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
                        playerConnection?.playQueue(it, 0, album.title, finite = true)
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
                        ?.let { playerConnection?.playQueue(it, 0, playlist.title, finite = true) }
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
                        ?.let { playerConnection?.playQueue(it, 0, playlist.title, finite = true) }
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
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))

            Material3MenuGroup(
                items =
                    listOf(
                        Material3MenuItemData(
                            icon = { Icon(MetrolistIcons.Filled.PlayArrow, contentDescription = null) },
                            title = { Text(stringResource(R.string.play_album)) },
                            onClick = onPlayAlbum,
                        ),
                        Material3MenuItemData(
                            icon = { Icon(MetrolistIcons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                            title = { Text(stringResource(R.string.add_to_queue)) },
                            onClick = onAddToQueue,
                        ),
                        Material3MenuItemData(
                            icon = { Icon(MetrolistIcons.Outlined.Share, contentDescription = null) },
                            title = { Text(stringResource(R.string.share)) },
                            onClick = onShare,
                        ),
                        Material3MenuItemData(
                            icon = { Icon(MetrolistIcons.Filled.PushPin, contentDescription = null) },
                            title = {
                                Text(
                                    stringResource(
                                        if (speedDialToggle.isPinned) {
                                            R.string.remove_from_speed_dial
                                        } else {
                                            R.string.pin_to_speed_dial
                                        },
                                    ),
                                )
                            },
                            onClick = {
                                speedDialToggle.toggle()
                                onDismiss()
                            },
                        ),
                    ),
            )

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
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))

            Material3MenuGroup(
                items =
                    listOf(
                        Material3MenuItemData(
                            icon = { Icon(MetrolistIcons.Filled.Shuffle, contentDescription = null) },
                            title = { Text(stringResource(R.string.shuffle_artist)) },
                            onClick = onShuffleArtist,
                        ),
                        Material3MenuItemData(
                            icon = { Icon(MetrolistIcons.Outlined.Share, contentDescription = null) },
                            title = { Text(stringResource(R.string.share)) },
                            onClick = onShare,
                        ),
                        Material3MenuItemData(
                            icon = { Icon(MetrolistIcons.Filled.PushPin, contentDescription = null) },
                            title = {
                                Text(
                                    stringResource(
                                        if (speedDialToggle.isPinned) {
                                            R.string.remove_from_speed_dial
                                        } else {
                                            R.string.pin_to_speed_dial
                                        },
                                    ),
                                )
                            },
                            onClick = {
                                speedDialToggle.toggle()
                                onDismiss()
                            },
                        ),
                    ),
            )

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
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))

            Material3MenuGroup(
                items =
                    listOf(
                        Material3MenuItemData(
                            icon = { Icon(MetrolistIcons.Filled.PlayArrow, contentDescription = null) },
                            title = { Text(stringResource(R.string.play_playlist)) },
                            onClick = onPlayPlaylist,
                        ),
                        Material3MenuItemData(
                            icon = { Icon(MetrolistIcons.Filled.Shuffle, contentDescription = null) },
                            title = { Text(stringResource(R.string.shuffle_playlist)) },
                            onClick = onShufflePlaylist,
                        ),
                        Material3MenuItemData(
                            icon = { Icon(MetrolistIcons.Outlined.Share, contentDescription = null) },
                            title = { Text(stringResource(R.string.share)) },
                            onClick = onShare,
                        ),
                        Material3MenuItemData(
                            icon = { Icon(MetrolistIcons.Filled.PushPin, contentDescription = null) },
                            title = {
                                Text(
                                    stringResource(
                                        if (speedDialToggle.isPinned) {
                                            R.string.remove_from_speed_dial
                                        } else {
                                            R.string.pin_to_speed_dial
                                        },
                                    ),
                                )
                            },
                            onClick = {
                                speedDialToggle.toggle()
                                onDismiss()
                            },
                        ),
                    ),
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

private fun Context.copyTextToClipboard(
    label: String,
    text: String,
) {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}
