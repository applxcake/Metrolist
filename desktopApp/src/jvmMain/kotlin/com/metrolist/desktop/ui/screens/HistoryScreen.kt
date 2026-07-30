/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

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
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.history.HistoryScreenState
import com.metrolist.desktop.utils.HistoryEntry
import com.metrolist.shared.model.HistorySortMode
import com.metrolist.shared.model.filterAndSortHistory
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.HistoryFilterBar
import com.metrolist.shared.ui.components.HistoryFilterBarText
import com.metrolist.shared.ui.components.HistoryEntryRow
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.MdSpacing
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen() {
    val state = remember { HistoryScreenState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            state.groupRefreshKey++
            state.nowMs = System.currentTimeMillis()
        }
    }

    LaunchedEffect(state.query) {
        delay(300)
        state.debouncedQuery = state.query
    }

    LaunchedEffect(state.refreshKey) {
        state.loadHistory(scope)
    }

    val displayedEntries = remember(state.entries, state.debouncedQuery, state.sortMode) {
        state.entries.filterAndSortHistory(
            query = state.debouncedQuery,
            sortMode = state.sortMode,
            extractTitle = { it.title },
            extractArtists = { it.artists },
            extractAlbum = { it.album },
            extractPlayedAt = { it.playedAt },
            extractPlayTimeMs = { null },
        )
    }
    val displayedIds = remember(displayedEntries) { displayedEntries.mapTo(mutableSetOf()) { it.id } }
    val grouped =
        remember(displayedEntries, state.sortMode, state.groupRefreshKey) {
            if (state.sortMode == HistorySortMode.NEWEST || state.sortMode == HistorySortMode.OLDEST) {
                groupHistoryByDate(displayedEntries)
            } else {
                linkedMapOf("" to displayedEntries)
            }
        }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("History", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { paddingValues ->
        Box(
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            contentAlignment = Alignment.TopCenter,
        ) {
            when {
                state.isLoading -> {
                    LoadingScreen()
                }

                state.entries.isEmpty() -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            MetrolistIcons.Outlined.History,
                            null,
                            modifier = Modifier.size(MdSpacing.xl),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                        )
                        Spacer(Modifier.height(MdSpacing.sm))
                        Text(
                            "No play history yet",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(MdSpacing.xs))
                        FilledTonalIconButton(onClick = { state.refreshKey++ }) {
                            Icon(MetrolistIcons.Outlined.Refresh, contentDescription = "Refresh history")
                        }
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
                            contentPadding = PaddingValues(
                                start = if (isWide) 0.dp else MdSpacing.sm,
                                end = if (isWide) 0.dp else MdSpacing.sm,
                                top = MdSpacing.xs,
                                bottom = MdSpacing.sm,
                            ),
                        ) {
                            item(key = "history_controls") {
                                HistoryFilterBar(
                                    text = HistoryFilterBarText(
                                        searchLabel = "Search history",
                                        sortLabels = HistorySortMode.entries.associateWith {
                                            when (it) {
                                                HistorySortMode.NEWEST -> "Newest"
                                                HistorySortMode.OLDEST -> "Oldest"
                                                HistorySortMode.TITLE -> "Title"
                                                HistorySortMode.ARTIST -> "Artist"
                                                HistorySortMode.PLAY_TIME -> "Play time"
                                            }
                                        },
                                        sortOptions = "Sort options",
                                        select = "Select",
                                        unselect = "Unselect",
                                        selectAll = "Select all",
                                        deselectAll = "Deselect all",
                                        delete = { count -> "Delete ($count)" },
                                    ),
                                    query = state.query,
                                    onQueryChange = { state.query = it },
                                    sort = state.sortMode,
                                    onSortChange = { state.sortMode = it },
                                    isSelectMode = state.isSelectMode,
                                    onSelectModeChange = {
                                        state.isSelectMode = it
                                        if (!it) state.selectedIds = emptySet()
                                    },
                                    selectedCount = state.selectedIds.size,
                                    selectAllEnabled = displayedIds.isNotEmpty(),
                                    allDisplayedSelected = displayedIds.isNotEmpty() && displayedIds.all(state.selectedIds::contains),
                                    onSelectAll = {
                                        state.selectedIds =
                                            if (displayedIds.isNotEmpty() && displayedIds.all(state.selectedIds::contains)) {
                                                state.selectedIds - displayedIds
                                            } else {
                                                state.selectedIds + displayedIds
                                            }
                                    },
                                    onDeleteSelected = { state.showBulkDelete = true },
                                )
                                if (displayedEntries.isEmpty() && state.debouncedQuery.isNotBlank()) {
                                    Text(
                                        "No history matches your search",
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
                                            modifier = Modifier.padding(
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
                                        relativeTimeText = historyRelativeTime(entry.playedAt, state.nowMs),
                                        isSelected = entry.id in state.selectedIds,
                                        isSelectMode = state.isSelectMode,
                                        onPlay = { PlayerState.playFromId(entry.songId) },
                                        onToggleSelection = {
                                            state.selectedIds = if (entry.id in state.selectedIds) state.selectedIds - entry.id else state.selectedIds + entry.id
                                        },
                                        onEdit = { state.editingEntry = entry },
                                        onDelete = { state.deletingEntry = entry },
                                        editText = "Edit",
                                        deleteText = "Delete",
                                    )
                                }
                            }
                        }
                    }
                }
            }

            state.editingEntry?.let { entry ->
                EditHistoryDialog(
                    entry = entry,
                    onDismiss = { state.editingEntry = null },
                    onSave = { title, artists, album ->
                        state.updateEntry(entry, title, artists, album, scope)
                    },
                )
            }

            state.deletingEntry?.let { entry ->
                DeleteHistoryDialog(
                    entry = entry,
                    canDeleteRemote = state.canDeleteEntryRemote(entry),
                    onDismiss = { state.deletingEntry = null },
                    onDelete = { alsoRemote ->
                        state.deleteEntry(entry, alsoRemote, scope)
                    },
                )
            }

            if (state.showBulkDelete) {
                BulkDeleteHistoryDialog(
                    count = state.selectedIds.size,
                    canDeleteRemote = state.bulkCanDeleteRemote(state.entries, state.selectedIds),
                    onDismiss = { state.showBulkDelete = false },
                    onDelete = { alsoRemote ->
                        val ids = state.selectedIds
                        state.deleteEntries(ids, alsoRemote, scope)
                    },
                )
            }

            if (state.isDeleting) {
                AlertDialog(
                    onDismissRequest = {},
                    title = { Text("Deleting history item") },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ContainedLoadingIndicator(modifier = Modifier.size(MdSpacing.lg))
                            Spacer(Modifier.width(MdSpacing.sm))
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
private fun EditHistoryDialog(
    entry: HistoryEntry,
    onDismiss: () -> Unit,
    onSave: (String, String, String?) -> Unit,
) {
    var title by remember { mutableStateOf(entry.title) }
    var artists by remember { mutableStateOf(entry.artists) }
    var album by remember { mutableStateOf(entry.album ?: "") }
    var showValidationErrors by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit metadata") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    isError = showValidationErrors && title.isBlank(),
                    supportingText = if (showValidationErrors && title.isBlank()) { { Text("Required") } } else { null },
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
            Button(onClick = {
                if (title.isBlank()) {
                    showValidationErrors = true
                } else {
                    onSave(title.trim(), artists.trim(), album.trim().takeIf { it.isNotBlank() })
                }
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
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
        title = { Text("Delete $count history items?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                Text("This action cannot be undone.")
                if (canDeleteRemote) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = alsoRemote, onCheckedChange = { alsoRemote = it })
                        Spacer(Modifier.width(MdSpacing.xxs))
                        Text("Also delete from YouTube")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onDelete(alsoRemote) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) { Text("Delete") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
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
        title = { Text("Delete history item?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                Text("Remove \"${entry.title}\" from your listening history.")
                if (canDeleteRemote) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = alsoRemote, onCheckedChange = { alsoRemote = it })
                        Spacer(Modifier.width(MdSpacing.xxs))
                        Text("Also delete from YouTube")
                    }
                } else {
                    Text(
                        "Remote deletion is unavailable until this item has synced from YouTube while you are signed in.",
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
            ) { Text("Delete") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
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
        val bucket =
            when {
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

private fun historyRelativeTime(ms: Long, nowMs: Long): String {
    val diff = nowMs - ms
    return when {
        diff < 60_000L -> "just now"
        diff < 3_600_000L -> "${diff / 60_000}m ago"
        diff < 86_400_000L -> "${diff / 3_600_000}h ago"
        else -> "${diff / 86_400_000}d ago"
    }
}
