package com.metrolist.shared.ui.mobile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.metrolist.shared.api.PlaylistSongAlreadyPresentException
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playlist.addSongToStoredPlaylist
import com.metrolist.shared.playlist.createStoredLocalPlaylist
import com.metrolist.shared.playlist.createStoredPlaylist
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Emitted once a batch add finishes so callers can confirm the result to the user. */
data class PlaylistAddCompletion(
    val playlistName: String,
    val count: Int,
)

internal class MobilePlaylistWorkflow(
    private val scope: CoroutineScope,
    private val create: suspend (String, Boolean) -> Result<PlaylistEntity>,
    private val canCreateRemote: () -> Boolean = { false },
    private val add: suspend (PlaylistEntity, SongItem, Boolean) -> Result<Unit>,
) {
    private var batch by mutableStateOf<List<SongItem>>(emptyList())
    private var nextIndex by mutableIntStateOf(0)
    val songs: List<SongItem> get() = batch.subList(nextIndex, batch.size)
    val song: SongItem? get() = batch.getOrNull(nextIndex)
    var creating by mutableStateOf(false)
        private set
    var name by mutableStateOf("")
    var createLocally by mutableStateOf(true)
    val remoteCreationAvailable: Boolean get() = canCreateRemote()
    var busy by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    var duplicate by mutableStateOf<PlaylistEntity?>(null)
        private set
    var completion by mutableStateOf<PlaylistAddCompletion?>(null)
        private set

    private var added = 0
    private var destinationId: String? = null

    fun consumeCompletion() {
        completion = null
    }

    fun select(song: SongItem) = select(listOf(song))

    fun select(songs: List<SongItem>) {
        if (busy) return
        batch = songs.toList()
        nextIndex = 0
        added = 0
        destinationId = null
        failed = false
        duplicate = null
        completion = null
    }

    fun dismissSong() {
        if (!busy) {
            batch = emptyList()
            nextIndex = 0
            duplicate = null
            failed = false
        }
    }

    fun showCreate() {
        if (busy) return
        creating = true
        createLocally = !canCreateRemote()
        failed = false
    }

    fun dismissCreate() {
        if (busy) return
        creating = false
        name = ""
    }

    fun dismissDuplicate() {
        if (!busy) duplicate = null
    }

    fun addTo(
        playlist: PlaylistEntity,
        allowDuplicate: Boolean = false,
    ) {
        if (songs.isEmpty()) return
        if (busy) return
        busy = true
        failed = false
        duplicate = null
        scope.launch {
            try {
                finishAdd(playlist, allowDuplicate)
            } finally {
                busy = false
            }
        }
    }

    fun createPlaylist() {
        if (busy || name.isBlank()) return
        val requestedName = name.trim()
        val hasSongs = songs.isNotEmpty()
        val local = createLocally
        busy = true
        failed = false
        scope.launch {
            try {
                val playlist = create(requestedName, local).getOrNull()
                if (playlist == null) {
                    failed = true
                    return@launch
                }
                creating = false
                name = ""
                if (hasSongs) finishAdd(playlist, false)
            } finally {
                busy = false
            }
        }
    }

    private suspend fun finishAdd(
        playlist: PlaylistEntity,
        allowDuplicate: Boolean,
    ) {
        if (destinationId != playlist.id) {
            added = 0
            destinationId = playlist.id
        }
        var allowCurrentDuplicate = allowDuplicate
        while (songs.isNotEmpty()) {
            val result = add(playlist, songs.first(), allowCurrentDuplicate)
            when {
                result.isSuccess -> {
                    nextIndex++
                    allowCurrentDuplicate = false
                    added += 1
                }

                result.exceptionOrNull() is PlaylistSongAlreadyPresentException -> {
                    duplicate = playlist
                    return
                }

                else -> {
                    failed = true
                    return
                }
            }
        }
        completion = PlaylistAddCompletion(playlist.name, added)
        batch = emptyList()
        nextIndex = 0
    }
}

@Composable
internal fun rememberMobilePlaylistWorkflow(
    database: MusicDatabase,
    scope: CoroutineScope,
): MobilePlaylistWorkflow =
    remember(database, scope) {
        MobilePlaylistWorkflow(
            scope = scope,
            canCreateRemote = { GlobalYouTubeRepository.instance.canManagePlaylists() },
            create = { name, local ->
                val repository = GlobalYouTubeRepository.instance
                when {
                    local -> {
                        createStoredLocalPlaylist(database, name)
                    }

                    !repository.canManagePlaylists() -> {
                        Result.failure(IllegalStateException("Playlist authentication required"))
                    }

                    else -> {
                        createStoredPlaylist(database, repository, name)
                            .mapCatching { id ->
                                checkNotNull(database.dao().findPlaylistEntity(id))
                            }.onFailure { if (it is CancellationException) throw it }
                    }
                }
            },
            add = { playlist, song, allowDuplicate ->
                addSongToStoredPlaylist(database, GlobalYouTubeRepository.instance, playlist.id, song, allowDuplicate)
            },
        )
    }

@Composable
fun rememberSongsPlaylistAdder(
    database: MusicDatabase,
    onAdded: (suspend (PlaylistAddCompletion) -> Unit)? = null,
): (List<SongItem>) -> Unit {
    val workflow = rememberMobilePlaylistWorkflow(database, rememberCoroutineScope())
    if (workflow.song != null || workflow.creating || workflow.duplicate != null) {
        MobilePlaylistActions(workflow, database)
    }
    val currentOnAdded by rememberUpdatedState(onAdded)
    val completion = workflow.completion
    LaunchedEffect(completion) {
        if (completion != null) {
            currentOnAdded?.invoke(completion)
            workflow.consumeCompletion()
        }
    }
    return remember(workflow) { workflow::select }
}
