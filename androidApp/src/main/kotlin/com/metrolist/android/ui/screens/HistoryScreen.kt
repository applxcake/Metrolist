package com.metrolist.android.ui.screens

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExpandedFullScreenContainedSearchBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberContainedSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalIsTv
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.data.HistoryEntry
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.viewmodels.HistoryViewModel
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.HistorySortMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.HistoryEntryRow
import com.metrolist.shared.ui.components.HistoryFilterBar
import com.metrolist.shared.ui.components.HistoryFilterBarText
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.MdSpacing
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, FlowPreview::class)
@Composable
fun HistoryScreen(
    onNavigateBack: () -> Unit,
    viewModel: HistoryViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val playerConnection = LocalPlayerConnection.current ?: return
    var editingEntry by remember { mutableStateOf<HistoryEntry?>(null) }
    var deletingEntry by remember { mutableStateOf<HistoryEntry?>(null) }
    var showBulkDelete by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val isTv = LocalIsTv.current
    val pullToRefreshState = rememberPullToRefreshState()

    val refresh: () -> Unit = {
        viewModel.loadHistory()
    }

    val displayedEntries = uiState.displayedEntries
    val displayedIds = remember(displayedEntries) { displayedEntries.mapTo(mutableSetOf()) { it.id } }
    var isSelectMode by remember { mutableStateOf(false) }
    val todayLabel = stringResource(R.string.today)
    val yesterdayLabel = stringResource(R.string.yesterday)
    val thisWeekLabel = stringResource(R.string.this_week)
    val lastWeekLabel = stringResource(R.string.last_week)
    var groupRefreshKey by remember { mutableStateOf(0) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            groupRefreshKey++
            nowMs = System.currentTimeMillis()
        }
    }

    val grouped =
        remember(displayedEntries, uiState.sortMode, todayLabel, yesterdayLabel, thisWeekLabel, lastWeekLabel, groupRefreshKey) {
            if (uiState.sortMode == HistorySortMode.NEWEST || uiState.sortMode == HistorySortMode.OLDEST) {
                groupHistoryByDate(displayedEntries, todayLabel, yesterdayLabel, thisWeekLabel, lastWeekLabel)
            } else {
                linkedMapOf("" to displayedEntries)
            }
        }

    val textFieldState = rememberTextFieldState(initialText = uiState.query)
    val searchBarState = rememberContainedSearchBarState()
    val scrollBehavior = SearchBarDefaults.enterAlwaysSearchBarScrollBehavior()

    LaunchedEffect(uiState.query) {
        if (textFieldState.text.toString() != uiState.query) {
            textFieldState.setTextAndPlaceCursorAtEnd(uiState.query)
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .debounce(300)
            .distinctUntilChanged()
            .collect { viewModel.setQuery(it) }
    }

    val appBarWithSearchColors =
        SearchBarDefaults.appBarWithSearchColors(
            searchBarColors = SearchBarDefaults.containedColors(state = searchBarState),
        )

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppBarWithSearch(
                scrollBehavior = scrollBehavior,
                state = searchBarState,
                colors = appBarWithSearchColors,
                inputField = {
                    SearchBarDefaults.InputField(
                        textFieldState = textFieldState,
                        searchBarState = searchBarState,
                        colors = appBarWithSearchColors.searchBarColors.inputFieldColors,
                        onSearch = { scope.launch { searchBarState.animateToCollapsed() } },
                        placeholder = { Text(stringResource(R.string.search_history)) },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                actions = {
                    if (isTv) {
                        IconButton(onClick = refresh, enabled = !uiState.isLoading) {
                            Icon(
                                MetrolistIcons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.history_refresh),
                            )
                        }
                    }
                },
            )
            ExpandedFullScreenContainedSearchBar(
                state = searchBarState,
                inputField = {
                    SearchBarDefaults.InputField(
                        textFieldState = textFieldState,
                        searchBarState = searchBarState,
                        colors = appBarWithSearchColors.searchBarColors.inputFieldColors,
                        onSearch = { scope.launch { searchBarState.animateToCollapsed() } },
                        placeholder = { Text(stringResource(R.string.search_history)) },
                    )
                },
                colors = appBarWithSearchColors.searchBarColors,
            ) {
                if (displayedEntries.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding =
                            PaddingValues(
                                start = MdSpacing.sm,
                                end = MdSpacing.sm,
                                top = MdSpacing.xs,
                                bottom = MdSpacing.sm,
                            ),
                    ) {
                        itemsIndexed(
                            displayedEntries,
                            key = { _, e -> "${e.id}_${e.playedAt}" },
                        ) { _, entry ->
                            HistoryEntryRow(
                                title = entry.title,
                                artists = entry.artists,
                                album = entry.album,
                                thumbnailUrl = entry.thumbnailUrl,
                                relativeTimeText = historyRelativeTime(entry.playedAt, nowMs),
                                isSelected = entry.id in uiState.selectedIds,
                                isSelectMode = false,
                                onPlay = {
                                    scope.launch { searchBarState.animateToCollapsed() }
                                    playerConnection.playSong(
                                        SongItem(
                                            id = entry.songId,
                                            title = entry.title,
                                            artists =
                                                listOf(
                                                    ArtistTiny(
                                                        id = null,
                                                        name = entry.artists.split(", ").firstOrNull() ?: entry.artists,
                                                    ),
                                                ),
                                            album = null,
                                            thumbnail = entry.thumbnailUrl,
                                        ),
                                        url = "",
                                    )
                                },
                                onToggleSelection = {},
                                onDelete = {},
                            )
                        }
                    }
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(R.string.history_no_search_results),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
    ) { paddingValues ->
        val miniPlayerInset = LocalMiniPlayerBottomInset.current

        PullToRefreshBox(
            isRefreshing = uiState.isLoading,
            onRefresh = refresh,
            state = pullToRefreshState,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = pullToRefreshState,
                    isRefreshing = uiState.isLoading,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            },
            modifier = Modifier.fillMaxSize().padding(paddingValues),
        ) {
            when {
                uiState.error != null && uiState.entries.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(uiState.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                        Button(onClick = refresh) { Text(stringResource(R.string.retry)) }
                    }
                }

                uiState.isLoading && uiState.entries.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(R.string.loading),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                uiState.entries.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxSize().focusGroup().focusRestorer(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            MetrolistIcons.Outlined.History,
                            null,
                            modifier = Modifier.size(MdSpacing.xl),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                        )
                        Spacer(Modifier.height(MdSpacing.sm))
                        Text(
                            stringResource(R.string.history_empty),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                else -> {
                    BoxWithConstraints(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        val isWide = maxWidth >= 600.dp
                        val contentWidth =
                            if (isWide) {
                                Modifier.widthIn(max = 840.dp)
                            } else {
                                Modifier.fillMaxWidth()
                            }

                        LazyColumn(
                            modifier = contentWidth,
                            contentPadding =
                                PaddingValues(
                                    start = if (isWide) 0.dp else MdSpacing.sm,
                                    end = if (isWide) 0.dp else MdSpacing.sm,
                                    top = MdSpacing.xs,
                                    bottom = MdSpacing.sm + miniPlayerInset,
                                ),
                        ) {
                            item(key = "history_controls") {
                                val deleteSelected = stringResource(R.string.delete_selected_count)
                                HistoryFilterBar(
                                    text =
                                        HistoryFilterBarText(
                                            searchLabel = stringResource(R.string.search_history),
                                            sortLabels =
                                                HistorySortMode.entries.associateWith {
                                                    stringResource(
                                                        when (it) {
                                                            HistorySortMode.NEWEST -> R.string.collection_sort_newest
                                                            HistorySortMode.OLDEST -> R.string.collection_sort_oldest
                                                            HistorySortMode.TITLE -> R.string.title
                                                            HistorySortMode.ARTIST -> R.string.artist
                                                            HistorySortMode.PLAY_TIME -> R.string.history_sort_listening_time
                                                        },
                                                    )
                                                },
                                            sortOptions = stringResource(R.string.sort_options),
                                            select = stringResource(R.string.select),
                                            unselect = stringResource(R.string.unselect),
                                            selectAll = stringResource(R.string.select_all),
                                            deselectAll = stringResource(R.string.deselect_all),
                                            delete = { count -> deleteSelected.format(count) },
                                        ),
                                    query = uiState.query,
                                    onQueryChange = viewModel::setQuery,
                                    sort = uiState.sortMode,
                                    onSortChange = viewModel::setSortMode,
                                    isSelectMode = isSelectMode,
                                    onSelectModeChange = { isSelectMode = it },
                                    selectedCount = uiState.selectedIds.size,
                                    selectAllEnabled = displayedIds.isNotEmpty(),
                                    allDisplayedSelected = displayedIds.isNotEmpty() && displayedIds.all(uiState.selectedIds::contains),
                                    onSelectAll = { viewModel.selectAll(displayedIds) },
                                    onDeleteSelected = { showBulkDelete = true },
                                    showSearch = false,
                                )
                                if (displayedEntries.isEmpty()) {
                                    Text(
                                        stringResource(R.string.history_no_search_results),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(MdSpacing.xs),
                                    )
                                }
                            }
                            grouped.forEach { (header, sectionEntries) ->
                                if (header.isNotEmpty()) {
                                    item(key = header) {
                                        Text(
                                            header,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier =
                                                Modifier.padding(
                                                    start = if (isWide) 0.dp else MdSpacing.xxs,
                                                    end = if (isWide) 0.dp else MdSpacing.xxs,
                                                    top = MdSpacing.sm,
                                                    bottom = MdSpacing.xxs,
                                                ),
                                        )
                                    }
                                }
                                itemsIndexed(
                                    sectionEntries,
                                    key = { _, e -> "${e.id}_${e.playedAt}" },
                                ) { _, entry ->
                                    HistoryEntryRow(
                                        title = entry.title,
                                        artists = entry.artists,
                                        album = entry.album,
                                        thumbnailUrl = entry.thumbnailUrl,
                                        relativeTimeText = historyRelativeTime(entry.playedAt, nowMs),
                                        isSelected = entry.id in uiState.selectedIds,
                                        isSelectMode = isSelectMode,
                                        onPlay = {
                                            playerConnection.playSong(
                                                SongItem(
                                                    id = entry.songId,
                                                    title = entry.title,
                                                    artists =
                                                        listOf(
                                                            ArtistTiny(
                                                                id = null,
                                                                name = entry.artists.split(", ").firstOrNull() ?: entry.artists,
                                                            ),
                                                        ),
                                                    album = null,
                                                    thumbnail = entry.thumbnailUrl,
                                                ),
                                                url = "",
                                            )
                                        },
                                        onToggleSelection = { viewModel.toggleSelection(entry.id) },
                                        onEdit = { editingEntry = entry },
                                        onDelete = { deletingEntry = entry },
                                        editText = stringResource(R.string.edit),
                                        deleteText = stringResource(R.string.delete),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            editingEntry?.let { entry ->
                EditHistoryDialog(
                    entry = entry,
                    onDismiss = { editingEntry = null },
                    onSave = { title, artists, album ->
                        viewModel.updateEntry(entry.id, title, artists, album)
                        editingEntry = null
                    },
                )
            }

            deletingEntry?.let { entry ->
                DeleteHistoryDialog(
                    entry = entry,
                    canDeleteRemote = uiState.canDeleteRemote && !entry.remoteFeedbackToken.isNullOrBlank(),
                    onDismiss = { deletingEntry = null },
                    onDelete = { alsoRemote ->
                        deletingEntry = null
                        viewModel.deleteEntry(entry.id, deleteRemote = alsoRemote)
                    },
                )
            }

            if (showBulkDelete) {
                BulkDeleteHistoryDialog(
                    count = uiState.selectedIds.size,
                    canDeleteRemote =
                        uiState.canDeleteRemote &&
                            uiState.entries.any {
                                it.id in uiState.selectedIds && !it.remoteFeedbackToken.isNullOrBlank()
                            },
                    onDismiss = { showBulkDelete = false },
                    onDelete = { alsoRemote ->
                        showBulkDelete = false
                        viewModel.deleteEntries(uiState.selectedIds, deleteRemote = alsoRemote)
                    },
                )
            }

            if (uiState.isDeleting) {
                AlertDialog(
                    onDismissRequest = {},
                    title = { Text(stringResource(R.string.history_deleting_title)) },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ContainedLoadingIndicator(modifier = Modifier.size(MdSpacing.lg))
                            Spacer(Modifier.width(MdSpacing.sm))
                            Text(stringResource(R.string.history_deleting_message))
                        }
                    },
                    confirmButton = {},
                )
            }
        }
    }
}

@Composable
private fun BulkDeleteHistoryDialog(
    count: Int,
    canDeleteRemote: Boolean,
    onDismiss: () -> Unit,
    onDelete: (Boolean) -> Unit,
) {
    var alsoRemote by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pluralStringResource(R.plurals.history_delete_items_title, count, count)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                Text(stringResource(R.string.action_cannot_be_undone))
                if (canDeleteRemote) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = alsoRemote, onCheckedChange = { alsoRemote = it })
                        Spacer(Modifier.width(MdSpacing.xxs))
                        Text(stringResource(R.string.history_also_delete_from_youtube))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onDelete(alsoRemote) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.delete)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun DeleteHistoryDialog(
    entry: HistoryEntry,
    canDeleteRemote: Boolean,
    onDismiss: () -> Unit,
    onDelete: (Boolean) -> Unit,
) {
    var alsoRemote by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.history_delete_item_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                Text(stringResource(R.string.history_remove_item_message, entry.title))
                if (canDeleteRemote) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = alsoRemote, onCheckedChange = { alsoRemote = it })
                        Spacer(Modifier.width(MdSpacing.xxs))
                        Text(stringResource(R.string.history_also_delete_from_youtube))
                    }
                } else {
                    Text(
                        stringResource(R.string.history_remote_delete_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onDelete(alsoRemote) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.delete)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun EditHistoryDialog(
    entry: HistoryEntry,
    onDismiss: () -> Unit,
    onSave: (String, String, String?) -> Unit,
) {
    var title by remember { mutableStateOf(entry.title) }
    var artists by remember { mutableStateOf(entry.artists) }
    var album by remember { mutableStateOf(entry.album ?: "") }
    var showValidationErrors by remember { mutableStateOf(false) }
    val required = stringResource(R.string.required)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.history_edit_metadata_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.title)) },
                    isError = showValidationErrors && title.isBlank(),
                    supportingText =
                        if (showValidationErrors && title.isBlank()) {
                            { Text(required) }
                        } else {
                            null
                        },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = artists,
                    onValueChange = { artists = it },
                    label = { Text(stringResource(R.string.artists)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text(stringResource(R.string.album)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isBlank()) {
                    showValidationErrors = true
                } else {
                    onSave(title.trim(), artists.trim(), album.trim().takeIf { it.isNotBlank() })
                }
            }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

private fun groupHistoryByDate(
    entries: List<HistoryEntry>,
    todayLabel: String,
    yesterdayLabel: String,
    thisWeekLabel: String,
    lastWeekLabel: String,
): Map<String, List<HistoryEntry>> {
    val now = LocalDate.now()
    val tz = ZoneId.systemDefault()
    val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy")
    val result = LinkedHashMap<String, List<HistoryEntry>>()
    for (entry in entries) {
        val date = Instant.ofEpochMilli(entry.playedAt).atZone(tz).toLocalDate()
        val bucket =
            when {
                date == now -> todayLabel
                date == now.minusDays(1) -> yesterdayLabel
                date.isAfter(now.minusDays(7)) -> thisWeekLabel
                date.isAfter(now.minusDays(14)) -> lastWeekLabel
                else -> date.format(monthFmt)
            }
        @Suppress("UNCHECKED_CAST")
        (result.getOrPut(bucket) { mutableListOf() } as MutableList<HistoryEntry>).add(entry)
    }
    return result
}

@Composable
private fun historyRelativeTime(
    ms: Long,
    nowMs: Long,
): String {
    val diff = (nowMs - ms).coerceAtLeast(0L)
    return when {
        diff < 60_000L -> {
            stringResource(R.string.history_just_now)
        }

        diff < 3_600_000L -> {
            val minutes = (diff / 60_000).toInt()
            pluralStringResource(R.plurals.history_minutes_ago, minutes, minutes)
        }

        diff < 86_400_000L -> {
            val hours = (diff / 3_600_000).toInt()
            pluralStringResource(R.plurals.history_hours_ago, hours, hours)
        }

        else -> {
            val days = (diff / 86_400_000).toInt()
            pluralStringResource(R.plurals.history_days_ago, days, days)
        }
    }
}
