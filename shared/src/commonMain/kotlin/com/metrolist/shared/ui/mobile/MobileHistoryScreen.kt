@file:Suppress("FunctionName")

package com.metrolist.shared.ui.mobile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.deleteHistoryEvents
import com.metrolist.shared.db.entities.EventWithSong
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.db.updateHistorySong
import com.metrolist.shared.db.visibleHistoryEvents
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.delete_failed
import com.metrolist.shared.generated.resources.error
import com.metrolist.shared.model.HistoryEntryUi
import com.metrolist.shared.model.HistorySortMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.defaultDirection
import com.metrolist.shared.model.filterAndSortHistory
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.screens.HistoryContent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MobileHistoryScreen(
    database: MusicDatabase,
    playbackController: PlaybackController,
    onBack: () -> Unit,
    formatMonth: (Long) -> String,
    onSongMenu: (SongItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val eventRows by remember(database) { database.dao().events().visibleHistoryEvents() }.collectAsState(emptyList())
    var query by remember { mutableStateOf("") }
    var sortDirection by remember { mutableStateOf(SortDirection.DESCENDING) }
    var sortMode by remember { mutableStateOf(HistorySortMode.NEWEST) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var isDeleting by remember { mutableStateOf(false) }
    var failedDeletion by remember { mutableStateOf<Pair<Set<String>, Boolean>?>(null) }
    var failedUpdate by remember { mutableStateOf<(() -> Unit)?>(null) }
    val entries = remember(eventRows) { eventRows.map(EventWithSong::toHistoryEntry) }
    LaunchedEffect(entries) {
        selectedIds = selectedIds.intersect(entries.map { it.id }.toSet())
    }
    val displayedEntries =
        remember(entries, query, sortMode, sortDirection) {
            entries.filterAndSortHistory(
                query = query,
                sortMode = sortMode,
                direction = sortDirection,
                extractTitle = HistoryEntryUi::title,
                extractArtists = HistoryEntryUi::artists,
                extractAlbum = HistoryEntryUi::album,
                extractPlayedAt = HistoryEntryUi::playedAt,
                extractPlayTimeMs = HistoryEntryUi::playTimeMs,
            )
        }

    fun deleteEntries(
        ids: Set<String>,
        alsoRemote: Boolean,
    ) {
        if (ids.isEmpty() || isDeleting) return
        val events = eventRows.filter { it.event.id.toString() in ids }.map { it.event }
        isDeleting = true
        failedDeletion = null
        failedUpdate = null
        scope.launch {
            try {
                database.deleteHistoryEvents(
                    events,
                    if (alsoRemote) GlobalYouTubeRepository.instance::removeHistoryItems else null,
                )
                selectedIds = emptySet()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                failedDeletion = ids to alsoRemote
            } finally {
                isDeleting = false
            }
        }
    }

    fun updateEntry(
        songId: String,
        title: String,
        artists: String,
        album: String?,
    ) {
        failedUpdate = null
        failedDeletion = null
        scope.launch {
            try {
                database.updateHistorySong(songId, title, artists, album)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                failedUpdate = { updateEntry(songId, title, artists, album) }
            }
        }
    }

    HistoryContent(
        entries = entries,
        displayedEntries = displayedEntries,
        query = query,
        sortMode = sortMode,
        sortDirection = sortDirection,
        onSortDirectionChange = { sortDirection = it },
        selectedIds = selectedIds,
        isLoading = false,
        isDeleting = isDeleting,
        error =
            when {
                failedDeletion != null -> stringResource(Res.string.delete_failed)
                failedUpdate != null -> stringResource(Res.string.error)
                else -> null
            },
        canDeleteRemote = GlobalYouTubeRepository.instance.isYouTubeHistoryAvailable(),
        onQueryChange = { query = it },
        onSortChange = {
            sortMode = it
            sortDirection = it.defaultDirection
        },
        onRefresh = { failedDeletion?.let { deleteEntries(it.first, it.second) } ?: failedUpdate?.invoke() },
        onPlay = { entry ->
            eventRows
                .firstOrNull { it.event.id.toString() == entry.id }
                ?.song
                ?.toSongItem()
                ?.let(playbackController::play)
        },
        onSongMenu = { entry ->
            eventRows
                .firstOrNull { it.event.id.toString() == entry.id }
                ?.song
                ?.toSongItem()
                ?.let(onSongMenu)
        },
        onToggleSelection = { id -> selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id },
        onSelectAll = { selectedIds = it },
        onUpdate = { entry, title, artists, album -> updateEntry(entry.songId, title, artists, album) },
        onDelete = { entry, alsoRemote -> deleteEntries(setOf(entry.id), alsoRemote) },
        onDeleteSelected = ::deleteEntries,
        onNavigateBack = onBack,
        formatMonth = formatMonth,
        modifier = modifier,
        canRefresh = false,
    )
}

private fun EventWithSong.toHistoryEntry() =
    HistoryEntryUi(
        id = event.id.toString(),
        songId = event.songId,
        title = song.title,
        artists = song.orderedArtists.joinToString(", ") { it.name },
        album = song.song.albumName,
        thumbnailUrl = song.thumbnailUrl,
        playedAt = event.timestamp.toInstant(TimeZone.UTC).toEpochMilliseconds(),
        remoteFeedbackToken = event.remoteFeedbackToken,
        playTimeMs = event.playTime.takeIf { event.playTimeKnown },
    )
