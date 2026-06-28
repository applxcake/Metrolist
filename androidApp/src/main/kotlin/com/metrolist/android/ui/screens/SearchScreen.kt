/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Interactive Search Screen - Complete stuff/app implementation with navigation and actions
 */

package com.metrolist.android.ui.screens

import com.metrolist.shared.ui.icons.MetrolistIcons
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.ui.Navigator
import com.metrolist.android.ui.Screen
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.constants.NavigationBarHeight
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.component.InteractiveAlbumItem
import com.metrolist.android.ui.component.InteractiveArtistItem
import com.metrolist.android.ui.component.InteractivePlaylistItem
import com.metrolist.android.ui.component.InteractiveSongItem
import com.metrolist.android.ui.utils.playSong
import com.metrolist.android.viewmodels.PlayerViewModel
import com.metrolist.android.viewmodels.SearchMode
import com.metrolist.android.viewmodels.SearchViewModel
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SearchResultPage
import com.metrolist.shared.model.SearchSuggestions
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.SearchSummaryPage
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    navigator: Navigator,
    searchViewModel: SearchViewModel = koinViewModel(),
    playerViewModel: PlayerViewModel = koinViewModel(),
) {
    val query by searchViewModel.query.collectAsState()
    val searchMode by searchViewModel.searchMode.collectAsState()
    val isSearching by searchViewModel.isSearching.collectAsState()
    val isQuerySubmitted by searchViewModel.isQuerySubmitted.collectAsState()
    val searchSummary by searchViewModel.searchSummary.collectAsState()
    val filteredResults by searchViewModel.filteredResults.collectAsState()
    val selectedFilterState by searchViewModel.selectedFilter.collectAsState()
    val searchHistory by searchViewModel.searchHistory.collectAsState()
    val hasSearched by searchViewModel.hasSearched.collectAsState()
    val searchSuggestions by searchViewModel.searchSuggestions.collectAsState()

    val playerUiState by playerViewModel.uiState.collectAsState()
    val currentSong = playerUiState.currentSong
    val isPlaying = playerUiState.isPlaying
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()

    var showSongMenu by remember { mutableStateOf<SongItem?>(null) }
    var showAlbumMenu by remember { mutableStateOf<AlbumItem?>(null) }
    var showArtistMenu by remember { mutableStateOf<ArtistItem?>(null) }
    var showPlaylistMenu by remember { mutableStateOf<PlaylistItem?>(null) }

    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(
                    PaddingValues(
                        bottom = NavigationBarHeight + miniPlayerInset,
                    ),
                ),
    ) {
        SearchBar(
            query = query,
            onQueryChange = searchViewModel::onQueryChange,
            onSearch = { (searchViewModel::searchQuery)(query) },
            onClear = {
                searchViewModel.onQueryChange("")
            },
            onBack = {
                selectedFilterState?.let { searchViewModel.clearFilter() }
                searchViewModel.resetSearch()
            },
            onModeToggle = searchViewModel::toggleSearchMode,
            searchMode = searchMode,
            isQuerySubmitted = isQuerySubmitted,
            focusRequester = focusRequester,
        )

        SearchModeTabs(
            searchMode = searchMode,
            onModeToggle = searchViewModel::toggleSearchMode,
        )

        when {
            isSearching -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    SearchLoadingIndicator()
                }
            }

            !isQuerySubmitted -> {
                if (query.length >= 2 && searchSuggestions != null) {
                    SearchSuggestionsList(
                        suggestions = searchSuggestions!!,
                        query = query,
                        onSuggestionClick = { searchViewModel.searchQuery(it) },
                        onHistoryItemClick = searchViewModel::searchFromHistory,
                        onClearHistory = searchViewModel::clearSearchHistory,
                        onRemoveHistoryItem = searchViewModel::removeSearchHistoryItem,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    SearchEmptyState(
                        searchHistory = searchHistory,
                        onHistoryItemClick = searchViewModel::searchFromHistory,
                        onClearHistory = searchViewModel::clearSearchHistory,
                        onRemoveHistoryItem = searchViewModel::removeSearchHistoryItem,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            else -> {
                Column {
                    SearchFilterChips(
                        selectedFilter = selectedFilterState,
                        onFilterSelected = { filter ->
                            if (filter == null) {
                                selectedFilterState?.let { searchViewModel.clearFilter() }
                            } else {
                                searchViewModel.searchFiltered(filter)
                            }
                        },
                        modifier = Modifier.padding(vertical = 8.dp),
                    )

                    SearchResultsList(
                        searchSummary = searchSummary,
                        filteredResults = filteredResults,
                        selectedFilter = selectedFilterState,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        hasSearched = hasSearched,
                        query = query,
                        onSongClick = { song ->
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
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchModeTabs(
    searchMode: SearchMode,
    onModeToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabIndex = if (searchMode == SearchMode.ONLINE) 0 else 1

    PrimaryTabRow(
        selectedTabIndex = tabIndex,
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.primary,
        divider = {},
    ) {
        Tab(
            selected = tabIndex == 0,
            onClick = { if (tabIndex != 0) onModeToggle() },
            text = {
                Text(
                    "YouTube Music",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (tabIndex == 0) FontWeight.Medium else FontWeight.Normal,
                )
            },
            selectedContentColor = MaterialTheme.colorScheme.primary,
            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Tab(
            selected = tabIndex == 1,
            onClick = { if (tabIndex != 1) onModeToggle() },
            text = {
                Text(
                    "Library",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (tabIndex == 1) FontWeight.Medium else FontWeight.Normal,
                )
            },
            selectedContentColor = MaterialTheme.colorScheme.primary,
            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
    onModeToggle: () -> Unit,
    searchMode: SearchMode,
    isQuerySubmitted: Boolean,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.weight(1f).height(56.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = if (isQuerySubmitted) onBack else onModeToggle,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = if (isQuerySubmitted)
                            MetrolistIcons.AutoMirrored.Filled.ArrowBack
                        else if (searchMode == SearchMode.ONLINE)
                            MetrolistIcons.Default.Search
                        else
                            MetrolistIcons.Default.LibraryMusic,
                        contentDescription = if (isQuerySubmitted) "Back" else "Search mode",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }

                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.weight(1f).focusRequester(focusRequester),
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    singleLine = true,
                    decorationBox = { innerTextField ->
                        Box {
                            if (query.isEmpty()) {
                                Text(
                                    text = if (searchMode == SearchMode.ONLINE)
                                        "Search YouTube Music"
                                    else
                                        "Search library",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            innerTextField()
                        }
                    },
                )

                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            MetrolistIcons.Default.Clear,
                            contentDescription = "Clear",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(56.dp),
        ) {
            IconButton(
                onClick = onModeToggle,
                modifier = Modifier.fillMaxSize(),
            ) {
                Icon(
                    MetrolistIcons.Rounded.Mic,
                    contentDescription = "Voice search",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun SearchLoadingIndicator(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Searching...",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SearchEmptyState(
    searchHistory: List<String>,
    onHistoryItemClick: (String) -> Unit,
    onClearHistory: () -> Unit,
    onRemoveHistoryItem: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
            if (searchHistory.isEmpty()) {
                Box(
                    modifier = modifier,
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Icon(
                        MetrolistIcons.Default.MusicNote,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    )
                    Text(
                        text = "Find songs, albums, artists",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Start typing to search your music",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                }
            }
            return
        }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Recent Searches",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                )
                TextButton(onClick = onClearHistory) {
                    Text("Clear All")
                }
            }
        }

        items(searchHistory.take(8)) { historyItem ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onHistoryItemClick(historyItem) }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        MetrolistIcons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = historyItem,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(
                        onClick = { onRemoveHistoryItem(historyItem) },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Default.Close,
                            contentDescription = "Remove",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSuggestionsList(
    suggestions: SearchSuggestions,
    query: String,
    onSuggestionClick: (String) -> Unit,
    onHistoryItemClick: (String) -> Unit,
    onClearHistory: () -> Unit,
    onRemoveHistoryItem: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        // Query suggestions
        if (suggestions.queries.isNotEmpty()) {
            item {
                Text(
                    text = "Suggestions",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                )
            }
            items(suggestions.queries.take(5)) { suggestion ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSuggestionClick(suggestion) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            MetrolistIcons.Outlined.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = suggestion,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Recommended items
        if (suggestions.recommendedItems.isNotEmpty()) {
            item {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Recommended",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                )
            }
            items(suggestions.recommendedItems.take(6)) { item ->
                com.metrolist.android.ui.components.YtGridItem(
                    item = item,
                    onClick = { onSuggestionClick(item.title) },
                    imageSize = 56.dp,
                )
            }
        }
    }
}

@Composable
private fun SearchFilterChips(
    selectedFilter: SearchFilter?,
    onFilterSelected: (SearchFilter?) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        items(searchFilterOptions) { filter ->
            val isSelected = selectedFilter == filter
            Surface(
                shape = RoundedCornerShape(100.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.height(32.dp),
            ) {
                Row(
                    modifier = Modifier
                        .clickable {
                            if (isSelected) onFilterSelected(null) else onFilterSelected(filter)
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        filter.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchResultsList(
    searchSummary: SearchSummaryPage?,
    filteredResults: com.metrolist.shared.model.SearchResultPage?,
    selectedFilter: SearchFilter?,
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
    modifier: Modifier = Modifier,
) {
    if (selectedFilter != null && filteredResults != null) {
        FilteredResultsList(
            items = filteredResults.items,
            hasSearched = hasSearched,
            query = query,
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
            modifier = modifier,
        )
        return
    }

    val summaries = searchSummary?.summaries.orEmpty()
    val allResultsEmpty = summaries.all { it.items.isEmpty() }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        if (hasSearched && allResultsEmpty) {
            item {
                NoResultsFound(query = query)
            }
        }

        summaries.forEachIndexed { index, summary ->
            if (summary.items.isNotEmpty()) {
                item(key = "header_${index}_${summary.title}") {
                    SectionHeader(title = summary.title)
                }

                items(summary.items, key = { item -> "${index}_${summary.title}_${item.id}" }) { item ->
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
                    )
                }
            }
        }
    }
}

@Composable
private fun FilteredResultsList(
    items: List<YTItem>,
    hasSearched: Boolean,
    query: String,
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
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        if (hasSearched && items.isEmpty()) {
            item {
                NoResultsFound(query = query)
            }
        }

        items(items, key = { it.id }) { item ->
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
            )
        }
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
) {
    val playerConnection = LocalPlayerConnection.current

    when (item) {
        is SongItem -> InteractiveSongItem(
            song = item,
            isPlaying = isPlaying && item.id == currentSong?.id,
            isCurrentSong = item.id == currentSong?.id,
            onPlayClick = onSongClick,
            onMenuClick = onSongMenuClick,
            onSwipeAddToQueue = { playerConnection?.addToQueue(it) },
            onSwipePlayNext = { playerConnection?.addToQueue(it, playNext = true) },
        )
        is AlbumItem -> InteractiveAlbumItem(
            album = item,
            onAlbumClick = onAlbumClick,
            onMenuClick = onAlbumMenuClick,
        )
        is ArtistItem -> InteractiveArtistItem(
            artist = item,
            onArtistClick = onArtistClick,
            onMenuClick = onArtistMenuClick,
        )
        is PlaylistItem -> InteractivePlaylistItem(
            playlist = item,
            onPlaylistClick = onPlaylistClick,
            onMenuClick = onPlaylistMenuClick,
        )
        else -> {}
    }
}

@Composable
private fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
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
private fun NoResultsFound(
    query: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            MetrolistIcons.Default.SearchOff,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "No results found",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "Try searching for \"$query\" with different keywords",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        )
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
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(16.dp))

            MenuAction("Play next", MetrolistIcons.Filled.SkipNext, onPlayNext)
            MenuAction("Add to queue", MetrolistIcons.AutoMirrored.Filled.QueueMusic, onAddToQueue)
            MenuAction("Add to playlist", MetrolistIcons.AutoMirrored.Filled.PlaylistAdd, onAddToPlaylist)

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
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = album.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(16.dp))

            MenuAction("Play album", MetrolistIcons.Filled.PlayArrow, onPlayAlbum)
            MenuAction("Add to queue", MetrolistIcons.AutoMirrored.Filled.QueueMusic, onAddToQueue)

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArtistContextMenu(
    artist: ArtistItem,
    onDismiss: () -> Unit,
    onPlayArtistRadio: () -> Unit,
    onShuffleArtist: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = artist.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(16.dp))

            MenuAction("Play artist radio", MetrolistIcons.Filled.Radio, onPlayArtistRadio)
            MenuAction("Shuffle artist", MetrolistIcons.Filled.Shuffle, onShuffleArtist)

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
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = playlist.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(16.dp))

            MenuAction("Play playlist", MetrolistIcons.Filled.PlayArrow, onPlayPlaylist)
            MenuAction("Shuffle playlist", MetrolistIcons.Filled.Shuffle, onShufflePlaylist)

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

private val searchFilterOptions =
    listOf(
        SearchFilter.SONG,
        SearchFilter.ALBUM,
        SearchFilter.ARTIST,
        SearchFilter.FEATURED_PLAYLIST,
        SearchFilter.VIDEO,
        SearchFilter.PODCAST,
        SearchFilter.PROFILE,
    )
