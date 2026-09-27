package com.metrolist.shared.ui.mobile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.metrolist.shared.api.PlaylistSongAlreadyPresentException
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playlist.addSongToStoredPlaylist
import com.metrolist.shared.playlist.createStoredLocalPlaylist
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal class MobilePlaylistWorkflow(
    private val scope: CoroutineScope,
    private val create: suspend (String) -> Result<PlaylistEntity>,
    private val add: suspend (PlaylistEntity, SongItem, Boolean) -> Result<Unit>,
) {
    var song by mutableStateOf<SongItem?>(null)
        private set
    var creating by mutableStateOf(false)
        private set
    var name by mutableStateOf("")
    var busy by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    var duplicate by mutableStateOf<PlaylistEntity?>(null)
        private set

    fun select(song: SongItem) {
        if (busy) return
        this.song = song
        failed = false
        duplicate = null
    }

    fun dismissSong() {
        if (!busy) {
            song = null
            duplicate = null
            failed = false
        }
    }

    fun showCreate() {
        if (busy) return
        creating = true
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
        val target = song ?: return
        if (busy) return
        busy = true
        failed = false
        duplicate = null
        scope.launch {
            try {
                finishAdd(playlist, target, allowDuplicate)
            } finally {
                busy = false
            }
        }
    }

    fun createPlaylist() {
        if (busy || name.isBlank()) return
        val requestedName = name.trim()
        val target = song
        busy = true
        failed = false
        scope.launch {
            try {
                val playlist = create(requestedName).getOrNull()
                if (playlist == null) {
                    failed = true
                    return@launch
                }
                creating = false
                name = ""
                if (target != null) finishAdd(playlist, target, false)
            } finally {
                busy = false
            }
        }
    }

    private suspend fun finishAdd(
        playlist: PlaylistEntity,
        target: SongItem,
        allowDuplicate: Boolean,
    ) {
        val result = add(playlist, target, allowDuplicate)
        when {
            result.isSuccess -> song = null
            result.exceptionOrNull() is PlaylistSongAlreadyPresentException -> duplicate = playlist
            else -> failed = true
        }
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
            create = { createStoredLocalPlaylist(database, it) },
            add = { playlist, song, allowDuplicate ->
                addSongToStoredPlaylist(database, GlobalYouTubeRepository.instance, playlist.id, song, allowDuplicate)
            },
        )
    }
