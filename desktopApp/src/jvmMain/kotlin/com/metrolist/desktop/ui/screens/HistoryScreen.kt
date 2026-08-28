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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_cannot_undone
import com.metrolist.shared.generated.resources.album
import com.metrolist.shared.generated.resources.also_delete_from_youtube
import com.metrolist.shared.generated.resources.artist
import com.metrolist.shared.generated.resources.artists
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.collection_sort_newest
import com.metrolist.shared.generated.resources.collection_sort_oldest
import com.metrolist.shared.generated.resources.days_ago
import com.metrolist.shared.generated.resources.delete
import com.metrolist.shared.generated.resources.delete_history_item_confirm
import com.metrolist.shared.generated.resources.delete_history_items_confirm
import com.metrolist.shared.generated.resources.delete_selected_count
import com.metrolist.shared.generated.resources.deleting_history_item
import com.metrolist.shared.generated.resources.deleting_history_wait
import com.metrolist.shared.generated.resources.deselect_all
import com.metrolist.shared.generated.resources.edit_metadata
import com.metrolist.shared.generated.resources.group_last_week
import com.metrolist.shared.generated.resources.group_this_week
import com.metrolist.shared.generated.resources.group_today
import com.metrolist.shared.generated.resources.group_yesterday
import com.metrolist.shared.generated.resources.hours_ago
import com.metrolist.shared.generated.resources.just_now
import com.metrolist.shared.generated.resources.minutes_ago
import com.metrolist.shared.generated.resources.no_play_history_yet
import com.metrolist.shared.generated.resources.play_time
import com.metrolist.shared.generated.resources.refresh_history
import com.metrolist.shared.generated.resources.remote_deletion_unavailable
import com.metrolist.shared.generated.resources.remove_from_history_confirm
import com.metrolist.shared.generated.resources.required
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.generated.resources.search_history
import com.metrolist.shared.generated.resources.select
import com.metrolist.shared.generated.resources.select_all
import com.metrolist.shared.generated.resources.sort_options
import com.metrolist.shared.generated.resources.title
import com.metrolist.shared.generated.resources.unselect
import com.metrolist.shared.model.HistorySortMode
import com.metrolist.shared.model.filterAndSortHistory
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.HistoryEntryRow
import com.metrolist.shared.ui.components.HistoryFilterBar
import com.metrolist.shared.ui.components.HistoryFilterBarText
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.MdSpacing
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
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

    val displayedEntries =
        remember(state.entries, state.debouncedQuery, state.sortMode) {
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
    val todayText = stringResource(Res.string.group_today)
    val yesterdayText = stringResource(Res.string.group_yesterday)
    val thisWeekText = stringResource(Res.string.group_this_week)
    val lastWeekText = stringResource(Res.string.group_last_week)
    val grouped =
        remember(displayedEntries, state.sortMode, state.groupRefreshKey, todayText, yesterdayText, thisWeekText, lastWeekText) {
            if (state.sortMode == HistorySortMode.NEWEST || state.sortMode == HistorySortMode.OLDEST) {
                groupHistoryByDate(displayedEntries, todayText, yesterdayText, thisWeekText, lastWeekText)
            } else {
                linkedMapOf("" to displayedEntries)
            }
        }

    Box(
        modifier = Modifier.fillMaxSize(),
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
                        stringResource(Res.string.no_play_history_yet),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(MdSpacing.xs))
                    FilledTonalIconButton(onClick = { state.refreshKey++ }) {
                        Icon(MetrolistIcons.Outlined.Refresh, contentDescription = stringResource(Res.string.refresh_history))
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
                        contentPadding =
                            PaddingValues(
                                start = if (isWide) 0.dp else MdSpacing.sm,
                                end = if (isWide) 0.dp else MdSpacing.sm,
                                top = MdSpacing.xs,
                                bottom = MdSpacing.sm,
                            ),
                    ) {
                        item(key = "history_controls") {
                            val deleteFmt = stringResource(Res.string.delete_selected_count)
                            HistoryFilterBar(
                                text =
                                    HistoryFilterBarText(
                                        searchLabel = stringResource(Res.string.search_history),
                                        sortLabels =
                                            HistorySortMode.entries.associateWith {
                                                when (it) {
                                                    HistorySortMode.NEWEST -> stringResource(Res.string.collection_sort_newest)
                                                    HistorySortMode.OLDEST -> stringResource(Res.string.collection_sort_oldest)
                                                    HistorySortMode.TITLE -> stringResource(Res.string.title)
                                                    HistorySortMode.ARTIST -> stringResource(Res.string.artist)
                                                    HistorySortMode.PLAY_TIME -> stringResource(Res.string.play_time)
                                                }
                                            },
                                        sortOptions = stringResource(Res.string.sort_options),
                                        select = stringResource(Res.string.select),
                                        unselect = stringResource(Res.string.unselect),
                                        selectAll = stringResource(Res.string.select_all),
                                        deselectAll = stringResource(Res.string.deselect_all),
                                        delete = { String.format(deleteFmt, it) },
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
                                selectAllEnabled = displayedEntries.isNotEmpty(),
                                allDisplayedSelected = state.selectedIds.size == displayedEntries.size && displayedEntries.isNotEmpty(),
                                onSelectAll = {
                                    if (state.selectedIds.size == displayedEntries.size) {
                                        state.selectedIds = emptySet()
                                    } else {
                                        state.selectedIds = displayedIds
                                    }
                                },
                                onDeleteSelected = { state.showBulkDelete = true },
                            )
                        }

                        grouped.forEach { (date, entries) ->
                            if (date.isNotEmpty()) {
                                item(key = "header_$date") {
                                    Text(
                                        text = date,
                                        modifier = Modifier.fillMaxWidth().padding(MdSpacing.sm),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }

                            itemsIndexed(entries, key = { _, it -> it.id }) { _, entry ->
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
                                        val current = state.selectedIds.toMutableSet()
                                        if (entry.id in current) current.remove(entry.id) else current.add(entry.id)
                                        state.selectedIds = current
                                    },
                                    onEdit = { state.editingEntry = entry },
                                    onDelete = { state.deletingEntry = entry },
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
                title = { Text(stringResource(Res.string.deleting_history_item)) },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ContainedLoadingIndicator(modifier = Modifier.size(MdSpacing.lg))
                        Spacer(Modifier.width(MdSpacing.sm))
                        Text(stringResource(Res.string.deleting_history_wait))
                    }
                },
                confirmButton = {},
            )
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
        title = { Text(stringResource(Res.string.edit_metadata)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(Res.string.title)) },
                    isError = showValidationErrors && title.isBlank(),
                    supportingText =
                        if (showValidationErrors && title.isBlank()) {
                            { Text(stringResource(Res.string.required)) }
                        } else {
                            null
                        },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = artists,
                    onValueChange = { artists = it },
                    label = { Text(stringResource(Res.string.artists)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text(stringResource(Res.string.album)) },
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
                Text(stringResource(Res.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) }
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
        title = { Text(pluralStringResource(Res.plurals.delete_history_items_confirm, count, count)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                Text(stringResource(Res.string.action_cannot_undone))
                if (canDeleteRemote) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = alsoRemote, onCheckedChange = { alsoRemote = it })
                        Spacer(Modifier.width(MdSpacing.xxs))
                        Text(stringResource(Res.string.also_delete_from_youtube))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onDelete(alsoRemote) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(Res.string.delete)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) }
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
        title = { Text(stringResource(Res.string.delete_history_item_confirm)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                Text(stringResource(Res.string.remove_from_history_confirm, entry.title))
                if (canDeleteRemote) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = alsoRemote, onCheckedChange = { alsoRemote = it })
                        Spacer(Modifier.width(MdSpacing.xxs))
                        Text(stringResource(Res.string.also_delete_from_youtube))
                    }
                } else {
                    Text(
                        stringResource(Res.string.remote_deletion_unavailable),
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
            ) { Text(stringResource(Res.string.delete)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) }
        },
    )
}

private fun groupHistoryByDate(
    entries: List<HistoryEntry>,
    today: String,
    yesterday: String,
    thisWeek: String,
    lastWeek: String,
): Map<String, List<HistoryEntry>> {
    val now = LocalDate.now()
    val tz = ZoneId.systemDefault()
    val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy")
    val result = LinkedHashMap<String, List<HistoryEntry>>()
    for (entry in entries) {
        val date = Instant.ofEpochMilli(entry.playedAt).atZone(tz).toLocalDate()
        val bucket =
            when {
                date == now -> today
                date == now.minusDays(1) -> yesterday
                date.isAfter(now.minusDays(7)) -> thisWeek
                date.isAfter(now.minusDays(14)) -> lastWeek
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
    val diff = nowMs - ms
    return when {
        diff < 60_000L -> stringResource(Res.string.just_now)
        diff < 3_600_000L -> stringResource(Res.string.minutes_ago, diff / 60_000L)
        diff < 86_400_000L -> stringResource(Res.string.hours_ago, diff / 3_600_000L)
        else -> stringResource(Res.string.days_ago, diff / 86_400_000L)
    }
}
