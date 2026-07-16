/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.utils.HistoryEntry
import com.metrolist.desktop.utils.HistoryRepository
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal enum class DesktopHistorySortMode(val label: String) {
    NEWEST("Newest"), OLDEST("Oldest"), TITLE("Title"), ARTIST("Artist")
}

internal fun presentDesktopHistory(
    entries: List<HistoryEntry>,
    query: String,
    sortMode: DesktopHistorySortMode,
): List<HistoryEntry> {
    val normalized = query.trim()
    val filtered = if (normalized.isEmpty()) entries else entries.filter { entry ->
        entry.title.contains(normalized, ignoreCase = true) ||
            entry.artists.contains(normalized, ignoreCase = true) ||
            entry.album?.contains(normalized, ignoreCase = true) == true
    }
    return when (sortMode) {
        DesktopHistorySortMode.NEWEST -> filtered.sortedByDescending(HistoryEntry::playedAt)
        DesktopHistorySortMode.OLDEST -> filtered.sortedBy(HistoryEntry::playedAt)
        DesktopHistorySortMode.TITLE -> filtered.sortedBy { it.title.lowercase() }
        DesktopHistorySortMode.ARTIST -> filtered.sortedBy { it.artists.lowercase() }
    }
}

@Composable
fun HistoryScreen(colorScheme: ColorScheme) {
    var entries by remember { mutableStateOf(PlayerState.historyEntries) }
    var isLoading by remember { mutableStateOf(true) }
    var refreshKey by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    var editingEntry by remember { mutableStateOf<HistoryEntry?>(null) }
    var deletingEntry by remember { mutableStateOf<HistoryEntry?>(null) }
    var isDeleting by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(DesktopHistorySortMode.NEWEST) }
    var sortExpanded by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<Long>()) }
    var showBulkDelete by remember { mutableStateOf(false) }

    LaunchedEffect(refreshKey) {
        isLoading = true
        val fresh = withContext(Dispatchers.IO) {
            HistoryRepository.syncFromYouTubeHistory()
            HistoryRepository.getRecentHistory(Int.MAX_VALUE)
        }
        entries = fresh
        selectedIds = selectedIds.intersect(fresh.mapTo(mutableSetOf()) { it.id })
        isLoading = false
    }

    val displayedEntries = remember(entries, query, sortMode) { presentDesktopHistory(entries, query, sortMode) }
    val displayedIds = remember(displayedEntries) { displayedEntries.mapTo(mutableSetOf()) { it.id } }
    val grouped = remember(displayedEntries, sortMode) {
        if (sortMode == DesktopHistorySortMode.NEWEST || sortMode == DesktopHistorySortMode.OLDEST) {
            groupHistoryByDate(displayedEntries)
        } else {
            linkedMapOf("" to displayedEntries)
        }
    }

    Box(Modifier.fillMaxSize()) {
        when {
            isLoading -> {
                LoadingScreen()
            }

            entries.isEmpty() -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        MetrolistIcons.Outlined.History,
                        null,
                        modifier = Modifier.size(64.dp),
                        tint = colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "No play history yet",
                        color = colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                    FilledTonalIconButton(onClick = { refreshKey++ }) {
                        Icon(MetrolistIcons.Outlined.Refresh, contentDescription = "Refresh history")
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    item(key = "history_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "History",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            FilledTonalIconButton(onClick = { refreshKey++ }) {
                                Icon(MetrolistIcons.Outlined.Refresh, contentDescription = "Refresh history")
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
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
                                    TextButton(onClick = { sortExpanded = true }) { Text("Sort: ${sortMode.label}") }
                                    DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                                        DesktopHistorySortMode.entries.forEach { mode ->
                                            DropdownMenuItem(
                                                text = { Text(mode.label) },
                                                onClick = { sortMode = mode; sortExpanded = false },
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                TextButton(
                                    onClick = {
                                        selectedIds = if (displayedIds.isNotEmpty() && displayedIds.all(selectedIds::contains)) {
                                            selectedIds - displayedIds
                                        } else {
                                            selectedIds + displayedIds
                                        }
                                    },
                                    enabled = displayedIds.isNotEmpty(),
                                ) {
                                    Text(if (displayedIds.isNotEmpty() && displayedIds.all(selectedIds::contains)) "Deselect all" else "Select all")
                                }
                                if (selectedIds.isNotEmpty()) {
                                    TextButton(onClick = { showBulkDelete = true }) {
                                        Text("Delete (${selectedIds.size})", color = colorScheme.error)
                                    }
                                }
                            }
                            if (displayedEntries.isEmpty()) {
                                Text("No history matches your search", color = colorScheme.onSurfaceVariant)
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
                                    color = colorScheme.primary,
                                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 4.dp),
                                )
                            }
                        }
                        itemsIndexed(
                            sectionEntries,
                            key = { _, e -> "${e.id}_${e.playedAt}" },
                        ) { _, entry ->
                            HistoryEntryRow(
                                entry,
                                colorScheme,
                                onEdit = { editingEntry = entry },
                                onDelete = { deletingEntry = entry },
                                selected = entry.id in selectedIds,
                                onToggleSelection = {
                                    selectedIds = if (entry.id in selectedIds) selectedIds - entry.id else selectedIds + entry.id
                                },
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
                    scope.launch(Dispatchers.IO) {
                        HistoryRepository.updateHistoryEntry(entry.id, title, artists, album)
                        val fresh = HistoryRepository.getRecentHistory(500)
                        withContext(Dispatchers.Main) {
                            entries = fresh
                            PlayerState.refreshHistory()
                            editingEntry = null
                        }
                    }
                },
            )
        }

        deletingEntry?.let { entry ->
            DeleteHistoryDialog(
                entry = entry,
                colorScheme = colorScheme,
                canDeleteRemote = GlobalYouTubeRepository.instance.isYouTubeHistoryAvailable() && !entry.remoteFeedbackToken.isNullOrBlank(),
                onDismiss = { deletingEntry = null },
                onDeleteLocal = {
                    deletingEntry = null
                    isDeleting = true
                    scope.launch(Dispatchers.IO) {
                        try {
                            HistoryRepository.deleteHistoryEntry(entry.id, deleteRemote = false)
                            val fresh = HistoryRepository.getRecentHistory(500)
                            withContext(Dispatchers.Main) {
                                entries = fresh
                                PlayerState.refreshHistory()
                            }
                        } finally {
                            withContext(Dispatchers.Main) { isDeleting = false }
                        }
                    }
                },
                onDeleteRemote = {
                    deletingEntry = null
                    isDeleting = true
                    scope.launch(Dispatchers.IO) {
                        try {
                            HistoryRepository.deleteHistoryEntry(entry.id, deleteRemote = true)
                            val fresh = HistoryRepository.getRecentHistory(500)
                            withContext(Dispatchers.Main) {
                                entries = fresh
                                PlayerState.refreshHistory()
                            }
                        } finally {
                            withContext(Dispatchers.Main) { isDeleting = false }
                        }
                    }
                },
            )
        }

        if (showBulkDelete) {
            val canDeleteRemote = GlobalYouTubeRepository.instance.isYouTubeHistoryAvailable() && entries.any {
                it.id in selectedIds && !it.remoteFeedbackToken.isNullOrBlank()
            }
            BulkDeleteHistoryDialog(
                count = selectedIds.size,
                colorScheme = colorScheme,
                canDeleteRemote = canDeleteRemote,
                onDismiss = { showBulkDelete = false },
                onDelete = { deleteRemote ->
                    val ids = selectedIds
                    showBulkDelete = false
                    isDeleting = true
                    scope.launch(Dispatchers.IO) {
                        try {
                            HistoryRepository.deleteHistoryEntries(ids, deleteRemote)
                            val fresh = HistoryRepository.getRecentHistory(500)
                            withContext(Dispatchers.Main) {
                                entries = fresh
                                selectedIds = emptySet()
                                PlayerState.refreshHistory()
                            }
                        } finally {
                            withContext(Dispatchers.Main) { isDeleting = false }
                        }
                    }
                },
            )
        }

        if (isDeleting) {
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

@Composable
private fun HistoryEntryRow(
    entry: HistoryEntry,
    colorScheme: ColorScheme,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    selected: Boolean,
    onToggleSelection: () -> Unit,
) {
    Surface(
        onClick = { PlayerState.playFromId(entry.songId) },
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                url = entry.thumbnailUrl ?: "",
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    entry.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${entry.artists}${if (entry.album != null) " · ${entry.album}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    historyRelativeTime(entry.playedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                )
            }
            Checkbox(checked = selected, onCheckedChange = { onToggleSelection() })
            IconButton(onClick = onEdit) {
                Icon(MetrolistIcons.Outlined.Edit, "Edit", modifier = Modifier.size(18.dp), tint = colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onDelete) {
                Icon(MetrolistIcons.Outlined.Delete, "Delete", modifier = Modifier.size(18.dp), tint = colorScheme.error.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun BulkDeleteHistoryDialog(
    count: Int,
    colorScheme: ColorScheme,
    canDeleteRemote: Boolean,
    onDismiss: () -> Unit,
    onDelete: (Boolean) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete $count history items?") },
        text = { Text("This action cannot be undone.") },
        confirmButton = { TextButton(onClick = { onDelete(false) }) { Text("Delete locally") } },
        dismissButton = {
            Row {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                TextButton(onClick = { onDelete(true) }, enabled = canDeleteRemote) {
                    Text("Delete from YouTube too", color = colorScheme.error)
                }
            }
        },
    )
}

@Composable
private fun DeleteHistoryDialog(
    entry: HistoryEntry,
    colorScheme: ColorScheme,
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
                        color = colorScheme.onSurfaceVariant,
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
                    Text("Delete from YouTube too", color = colorScheme.error)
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

private fun historyRelativeTime(ms: Long): String {
    val diff = System.currentTimeMillis() - ms
    return when {
        diff < 60_000L -> "just now"
        diff < 3_600_000L -> "${diff / 60_000}m ago"
        diff < 86_400_000L -> "${diff / 3_600_000}h ago"
        else -> "${diff / 86_400_000}d ago"
    }
}
