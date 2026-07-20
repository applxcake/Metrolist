package com.metrolist.android.ui.screens

import com.metrolist.shared.ui.icons.MetrolistIcons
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.IconButton
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.LocalIsTv
import com.metrolist.android.data.HistoryEntry
import com.metrolist.android.playback.LocalPlayerConnection
import kotlinx.coroutines.launch
import com.metrolist.android.viewmodels.HistoryViewModel
import com.metrolist.android.viewmodels.HistorySortMode
import com.metrolist.android.viewmodels.presentHistory
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.components.images.AsyncImage
import org.koin.androidx.compose.koinViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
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
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val isTv = LocalIsTv.current
    val pullToRefreshState = rememberPullToRefreshState()

    val refresh: () -> Unit = {
        isRefreshing = true
        scope.launch {
            viewModel.loadHistory()
            isRefreshing = false
        }
    }

    val displayedEntries = remember(uiState.entries, uiState.query, uiState.sortMode) {
        presentHistory(uiState.entries, uiState.query, uiState.sortMode)
    }
    val displayedIds = remember(displayedEntries) { displayedEntries.mapTo(mutableSetOf()) { it.id } }
    val grouped = remember(displayedEntries, uiState.sortMode) {
        if (uiState.sortMode == HistorySortMode.NEWEST || uiState.sortMode == HistorySortMode.OLDEST) {
            groupHistoryByDate(displayedEntries)
        } else {
            linkedMapOf("" to displayedEntries)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Listening History") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (isTv) {
                        IconButton(onClick = refresh, enabled = !isRefreshing) {
                            Icon(MetrolistIcons.Outlined.Refresh, contentDescription = "Refresh history")
                        }
                    }
                },
            )
        },
    ) { paddingValues ->
        val miniPlayerInset = LocalMiniPlayerBottomInset.current

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = refresh,
            state = pullToRefreshState,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = pullToRefreshState,
                    isRefreshing = isRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            },
            modifier = Modifier.fillMaxSize().padding(paddingValues),
        ) {
            when {
                uiState.isLoading && !isRefreshing -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Loading...", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "No play history yet",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp + miniPlayerInset),
                    ) {
                        item(key = "history_controls") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = uiState.query,
                                    onValueChange = viewModel::setQuery,
                                    label = { Text("Search history") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box {
                                        TextButton(onClick = { sortMenuExpanded = true }) {
                                            Text("Sort: ${uiState.sortMode.label}")
                                        }
                                        DropdownMenu(
                                            expanded = sortMenuExpanded,
                                            onDismissRequest = { sortMenuExpanded = false },
                                        ) {
                                            HistorySortMode.entries.forEach { mode ->
                                                DropdownMenuItem(
                                                    text = { Text(mode.label) },
                                                    onClick = {
                                                        viewModel.setSortMode(mode)
                                                        sortMenuExpanded = false
                                                    },
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    TextButton(
                                        onClick = { viewModel.selectAll(displayedIds) },
                                        enabled = displayedIds.isNotEmpty(),
                                    ) {
                                        Text(if (displayedIds.isNotEmpty() && displayedIds.all(uiState.selectedIds::contains)) "Deselect all" else "Select all")
                                    }
                                    if (uiState.selectedIds.isNotEmpty()) {
                                        TextButton(onClick = { showBulkDelete = true }) {
                                            Text("Delete (${uiState.selectedIds.size})", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                                if (displayedEntries.isEmpty()) {
                                    Text(
                                        "No history matches your search",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(8.dp),
                                    )
                                }
                            }
                        }
                        grouped.forEach { (header, sectionEntries) ->
                            if (header.isNotEmpty()) {
                                item(key = header) {
                                    Text(
                                        header,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 4.dp),
                                    )
                                }
                            }
                            itemsIndexed(
                                sectionEntries,
                                key = { _, e -> "${e.id}_${e.playedAt}" },
                            ) { _, entry ->
                                HistoryEntryRow(
                                    entry = entry,
                                    onPlay = {
                                        playerConnection.playSong(
                                            SongItem(
                                                id = entry.songId,
                                                title = entry.title,
                                                artists = listOf(ArtistTiny(
                                                    id = null,
                                                    name = entry.artists.split(", ").firstOrNull() ?: entry.artists,
                                                )),
                                                album = null,
                                                thumbnail = entry.thumbnailUrl,
                                            ),
                                            url = "",
                                        )
                                    },
                                    onEdit = { editingEntry = entry },
                                    onDelete = { deletingEntry = entry },
                                    selected = entry.id in uiState.selectedIds,
                                    onToggleSelection = { viewModel.toggleSelection(entry.id) },
                                )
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
                    onDeleteLocal = {
                        deletingEntry = null
                        viewModel.deleteEntry(entry.id, deleteRemote = false)
                    },
                    onDeleteRemote = {
                        deletingEntry = null
                        viewModel.deleteEntry(entry.id, deleteRemote = true)
                    },
                )
            }

            if (showBulkDelete) {
                BulkDeleteHistoryDialog(
                    count = uiState.selectedIds.size,
                    canDeleteRemote = uiState.canDeleteRemote && uiState.entries.any {
                        it.id in uiState.selectedIds && !it.remoteFeedbackToken.isNullOrBlank()
                    },
                    onDismiss = { showBulkDelete = false },
                    onDeleteLocal = {
                        showBulkDelete = false
                        viewModel.deleteEntries(uiState.selectedIds, deleteRemote = false)
                    },
                    onDeleteRemote = {
                        showBulkDelete = false
                        viewModel.deleteEntries(uiState.selectedIds, deleteRemote = true)
                    },
                )
            }

            if (uiState.isDeleting) {
                AlertDialog(
                    onDismissRequest = {},
                    title = { Text("Deleting history item") },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ContainedLoadingIndicator(modifier = Modifier.size(32.dp))
                            Spacer(Modifier.width(16.dp))
                            Text("Please wait while the history entry is removed.")
                        }
                    },
                    confirmButton = {},
                )
            }
        }
    }
}

@Composable
private fun HistoryEntryRow(
    entry: HistoryEntry,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    selected: Boolean,
    onToggleSelection: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable(onClick = onPlay),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                url = entry.thumbnailUrl ?: "",
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${entry.artists}${if (entry.album != null) " • ${entry.album}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    historyRelativeTime(entry.playedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(8.dp))
            Checkbox(checked = selected, onCheckedChange = { onToggleSelection() })
            IconButton(onClick = onEdit) {
                Icon(MetrolistIcons.Outlined.Edit, "Edit", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onDelete) {
                Icon(MetrolistIcons.Outlined.Delete, "Delete", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun BulkDeleteHistoryDialog(
    count: Int,
    canDeleteRemote: Boolean,
    onDismiss: () -> Unit,
    onDeleteLocal: () -> Unit,
    onDeleteRemote: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete $count history items?") },
        text = { Text("This action cannot be undone.") },
        confirmButton = {
            TextButton(onClick = onDeleteLocal) { Text("Delete locally") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                TextButton(onClick = onDeleteRemote, enabled = canDeleteRemote) {
                    Text("Delete from YouTube too", color = MaterialTheme.colorScheme.error)
                }
            }
        },
    )
}

@Composable
private fun DeleteHistoryDialog(
    entry: HistoryEntry,
    canDeleteRemote: Boolean,
    onDismiss: () -> Unit,
    onDeleteLocal: () -> Unit,
    onDeleteRemote: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete history item?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Remove \"${entry.title}\" from your listening history.")
                if (!canDeleteRemote) {
                    Text(
                        "Remote deletion is unavailable until this item has synced from YouTube while you are signed in.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDeleteLocal) {
                Text("Delete locally")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                TextButton(
                    onClick = onDeleteRemote,
                    enabled = canDeleteRemote,
                ) {
                    Text("Delete from YouTube too", color = MaterialTheme.colorScheme.error)
                }
            }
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Scrobble Metadata") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = artists,
                    onValueChange = { artists = it },
                    label = { Text("Artists") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text("Album") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(title, artists, album.takeIf { it.isNotBlank() }) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

private fun groupHistoryByDate(entries: List<HistoryEntry>): Map<String, List<HistoryEntry>> {
    val now = LocalDate.now()
    val tz = ZoneId.systemDefault()
    val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy")
    val result = LinkedHashMap<String, List<HistoryEntry>>()
    for (entry in entries) {
        val date = Instant.ofEpochMilli(entry.playedAt).atZone(tz).toLocalDate()
        val bucket = when {
            date == now -> "Today"
            date == now.minusDays(1) -> "Yesterday"
            date.isAfter(now.minusDays(7)) -> "This Week"
            date.isAfter(now.minusDays(14)) -> "Last Week"
            else -> date.format(monthFmt)
        }
        @Suppress("UNCHECKED_CAST")
        (result.getOrPut(bucket) { mutableListOf() } as MutableList<HistoryEntry>).add(entry)
    }
    return result
}

private fun historyRelativeTime(ms: Long): String {
    val diff = (System.currentTimeMillis() - ms).coerceAtLeast(0L)
    return when {
        diff < 60_000L -> "just now"
        diff < 3_600_000L -> "${diff / 60_000}m ago"
        diff < 86_400_000L -> "${diff / 3_600_000}h ago"
        else -> "${diff / 86_400_000}d ago"
    }
}
