package com.metrolist.shared.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SearchResultPage
import com.metrolist.shared.model.SearchSuggestions
import com.metrolist.shared.model.SearchSummaryPage
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.ui.components.ChipShelf
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.YTGridItem
import com.metrolist.shared.ui.components.YTListItem
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.viewmodels.SearchViewModel.SearchUiState
import kotlinx.coroutines.flow.distinctUntilChanged

data class SearchContentText(
    val search: String,
    val suggestions: String,
    val recommended: String,
    val recentSearches: String,
    val recentFromSearches: String,
    val clear: String,
    val clearHistory: String,
    val useSearchText: String,
    val startTypingToSearch: String,
    val noResultsFound: String,
    val filterAll: String,
    val filterSongs: String,
    val filterAlbums: String,
    val filterArtists: String,
    val filterPlaylists: String,
    val filterVideos: String,
    val filterPodcasts: String,
)

@Composable
fun SearchContent(
    uiState: SearchUiState,
    text: SearchContentText,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onHistoryItemClick: (String) -> Unit,
    onHistoryItemInsert: (String) -> Unit,
    onClearHistory: () -> Unit,
    onFilterSelected: (SearchFilter?) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val isSearching = uiState.isSearching
    val hasSearched = uiState.hasSearched
    val query = uiState.query
    val suggestions = uiState.searchSuggestions

    when {
        !hasSearched && query.isEmpty() -> {
            SearchEmptyState(
                recentSearchItems = uiState.recentSearchItems,
                searchHistory = uiState.searchHistory,
                onRecentItemClick = onItemClick,
                onHistoryItemClick = onHistoryItemClick,
                onHistoryItemInsert = onHistoryItemInsert,
                onClearHistory = onClearHistory,
                text = text,
                modifier = modifier,
                contentPadding = contentPadding,
            )
        }

        !hasSearched && query.isNotEmpty() && suggestions != null -> {
            SearchSuggestionsList(
                suggestions = suggestions,
                onSuggestionClick = onHistoryItemClick,
                onSuggestionInsert = onHistoryItemInsert,
                text = text,
                modifier = modifier,
                contentPadding = contentPadding,
            )
        }

        else -> {
            SearchResultsList(
                uiState = uiState,
                onFilterSelected = onFilterSelected,
                onItemClick = onItemClick,
                onItemLongClick = onItemLongClick,
                onLoadMore = onLoadMore,
                text = text,
                listState = listState,
                modifier = modifier,
                contentPadding = contentPadding,
            )
        }
    }
}

@Composable
private fun SearchEmptyState(
    recentSearchItems: List<YTItem>,
    searchHistory: List<String>,
    onRecentItemClick: (YTItem) -> Unit,
    onHistoryItemClick: (String) -> Unit,
    onHistoryItemInsert: (String) -> Unit,
    onClearHistory: () -> Unit,
    text: SearchContentText,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        if (recentSearchItems.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = text.recentFromSearches,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                ) {
                    items(recentSearchItems.take(10), key = { it.id }) { item ->
                        Box(Modifier.width(120.dp)) {
                            YTGridItem(
                                item = item,
                                onClick = { onRecentItemClick(item) },
                                onLongClick = { /* TODO */ },
                                imageSize = 120.dp,
                            )
                        }
                    }
                }
            }
        }

        if (searchHistory.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = text.recentSearches,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = text.clear,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable(onClick = onClearHistory),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    searchHistory.take(8).forEach { historyItem ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { onHistoryItemClick(historyItem) },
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
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { onHistoryItemInsert(historyItem) },
                            ) {
                                Icon(
                                    imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = text.useSearchText,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp).rotate(45f),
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
                        text = text.startTypingToSearch,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchSuggestionsList(
    suggestions: SearchSuggestions,
    onSuggestionClick: (String) -> Unit,
    onSuggestionInsert: (String) -> Unit,
    text: SearchContentText,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val querySuggestions = suggestions.queries.take(10)
    val recommendedItems = suggestions.recommendedItems.take(5)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (querySuggestions.isNotEmpty()) {
            item {
                Text(
                    text = text.suggestions,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
                )
            }
            items(querySuggestions) { suggestion ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onSuggestionClick(suggestion) }
                            .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Icon(
                        MetrolistIcons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = suggestion,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { onSuggestionInsert(suggestion) },
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = text.useSearchText,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp).rotate(45f),
                        )
                    }
                }
            }
        }

        if (recommendedItems.isNotEmpty()) {
            item {
                Text(
                    text = text.recommended,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                )
            }
            items(recommendedItems) { item ->
                YTListItem(
                    item = item,
                    onClick = { onSuggestionClick(item.title) },
                )
            }
        }
    }
}

@Composable
private fun SearchResultsList(
    uiState: SearchUiState,
    onFilterSelected: (SearchFilter?) -> Unit,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onLoadMore: () -> Unit,
    text: SearchContentText,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val selectedFilter = uiState.selectedFilter
    val isSearching = uiState.isSearching
    val isLoadingMore = uiState.isLoadingMore
    val searchSummary = uiState.searchSummary
    val filteredResults = uiState.filteredResults
    val hasSearched = uiState.hasSearched

    val summaries = searchSummary?.summaries.orEmpty()
    val filteredItems = filteredResults?.items.orEmpty()
    val showingFilteredResults = selectedFilter != null && filteredResults != null
    val allResultsEmpty = summaries.all { it.items.isEmpty() }
    val showNoResults = hasSearched && !isSearching && if (showingFilteredResults) filteredItems.isEmpty() else allResultsEmpty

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
        modifier = modifier.fillMaxSize().focusGroup().focusRestorer(),
        contentPadding = contentPadding,
    ) {
        item(key = "search_filter_chips") {
            ChipShelf(
                options = SearchFilter.entries.toList(),
                selectedOption = selectedFilter,
                onSelectionChange = onFilterSelected,
                label = { filter ->
                    when (filter) {
                        SearchFilter.SONG -> text.filterSongs
                        SearchFilter.ALBUM -> text.filterAlbums
                        SearchFilter.ARTIST -> text.filterArtists
                        SearchFilter.COMMUNITY_PLAYLIST, SearchFilter.FEATURED_PLAYLIST -> text.filterPlaylists
                        SearchFilter.VIDEO -> text.filterVideos
                        SearchFilter.PODCAST -> text.filterPodcasts
                        else -> filter.name
                    }
                },
                allLabel = text.filterAll,
            )
        }

        if (isSearching) {
            item(key = "search_loading") {
                Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                    ContainedLoadingIndicator()
                }
            }
            return@LazyColumn
        }

        if (showNoResults) {
            item(key = "no_results") {
                Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text.noResultsFound, style = MaterialTheme.typography.titleMedium)
                }
            }
            return@LazyColumn
        }

        if (showingFilteredResults) {
            items(filteredItems) { item ->
                YTListItem(
                    item = item,
                    onClick = { onItemClick(item) },
                    onLongClick = { onItemLongClick(item) },
                )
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
                    if (summary.title.isNotBlank()) {
                        item(key = "section_${index}_${summary.title}") {
                            Text(
                                text = summary.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                            )
                        }
                    }
                    items(summary.items) { item ->
                        YTListItem(
                            item = item,
                            onClick = { onItemClick(item) },
                            onLongClick = { onItemLongClick(item) },
                        )
                    }
                    item(key = "section_gap_$index") {
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}
