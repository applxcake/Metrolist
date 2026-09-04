package com.metrolist.shared.playlistimport

import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicLong

data class ActivePlaylistImport(
    val id: String,
    val playlistTitle: String,
    val source: String,
    val state: ImportProgressState,
    val job: Job? = null,
)

object PlaylistImportStatusManager {
    private val _activeImport = MutableStateFlow<ActivePlaylistImport?>(null)
    val activeImport: StateFlow<ActivePlaylistImport?> = _activeImport.asStateFlow()
    private val mutex = Mutex()
    private val idCounter = AtomicLong(0)

    fun startImport(
        playlistTitle: String,
        source: String,
        job: Job? = null,
    ) {
        _activeImport.value =
            ActivePlaylistImport(
                id = idCounter.incrementAndGet().toString(),
                playlistTitle = playlistTitle,
                source = source,
                state = ImportProgressState.FetchingMetadata(source),
                job = job,
            )
    }

    fun updateProgress(state: ImportProgressState) {
        val current = _activeImport.value ?: return
        _activeImport.value = current.copy(state = state)
    }

    fun complete(completed: ImportProgressState.Completed) {
        val current = _activeImport.value ?: return
        _activeImport.value = current.copy(state = completed)
    }

    fun fail(failed: ImportProgressState.Failed) {
        val current = _activeImport.value ?: return
        _activeImport.value = current.copy(state = failed)
    }

    fun cancel() {
        val import = _activeImport.value ?: return
        import.job?.cancel()
        _activeImport.value = null
    }

    fun dismiss() {
        _activeImport.value = null
    }
}
