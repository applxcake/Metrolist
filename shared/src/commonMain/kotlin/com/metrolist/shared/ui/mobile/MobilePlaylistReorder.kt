package com.metrolist.shared.ui.mobile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.db.entities.PlaylistSongMap
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class MobilePlaylistReorder(
    private val scope: CoroutineScope,
    private val persist: suspend (Int, Int?) -> Result<Unit>,
    private val reload: suspend () -> List<Pair<SongItem, PlaylistSongMap>>,
) {
    var entries by mutableStateOf<List<Pair<SongItem, PlaylistSongMap>>>(emptyList())
        private set
    private var sourceEntries = entries
    private var pendingMove: Pair<Int, Int?>? = null
    private var saving = 0
    private val saveMutex = Mutex()

    fun update(entries: List<Pair<SongItem, PlaylistSongMap>>) {
        sourceEntries = entries
        if (pendingMove == null && saving == 0) this.entries = entries
    }

    fun move(
        fromMappingId: Int,
        toMappingId: Int,
    ) {
        val from = entries.indexOfFirst { it.second.id == fromMappingId }
        val to = entries.indexOfFirst { it.second.id == toMappingId }
        if (from < 0 || to < 0 || from == to) return
        val reordered = entries.toMutableList().apply { add(to, removeAt(from)) }
        pendingMove = fromMappingId to reordered.getOrNull(to + 1)?.second?.id
        entries = reordered
    }

    fun commit(onFailure: () -> Unit) {
        val move = pendingMove ?: return
        pendingMove = null
        saving++
        scope.launch {
            try {
                saveMutex.withLock {
                    persist(move.first, move.second).getOrThrow()
                    // Read the committed order even if the database flow has not emitted it yet.
                    sourceEntries = reload()
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                onFailure()
            } finally {
                saving--
                if (pendingMove == null && saving == 0) entries = sourceEntries
            }
        }
    }
}
