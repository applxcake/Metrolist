package com.metrolist.android.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class GlobalPlaybackStatusKind {
    Offline,
    Refreshing,
    Recovering,
    Recovered,
    Connected,
    Failed,
}

data class GlobalPlaybackStatus(
    val kind: GlobalPlaybackStatusKind,
    val id: Long,
    val expiresAtElapsedMillis: Long? = null,
    val progress: Float? = null,
)

/**
 * Process-wide, UI-observable playback status. It owns no coroutine scope; the
 * Compose host expires transient states by calling expire(id).
 *
 * MusicService integration API: call refreshing(), recovering(), recovered(),
 * or failed() around network playback work. Call offline()/online() from the
 * app's validated network monitor, not from a service lifecycle callback.
 */
object GlobalPlaybackStatusCoordinator {
    private val reducer = GlobalPlaybackStatusReducer()

    val state: StateFlow<GlobalPlaybackStatus?> = reducer.state

    fun offline() = reducer.offline()

    fun online() = reducer.online()

    fun refreshing() = reducer.active(GlobalPlaybackStatusKind.Refreshing)

    fun recovering() = reducer.active(GlobalPlaybackStatusKind.Recovering)

    fun recovered() = reducer.transient(GlobalPlaybackStatusKind.Recovered, progress = 1f)

    fun failed() = reducer.transient(GlobalPlaybackStatusKind.Failed, progress = 1f)

    fun expire(id: Long) = reducer.expire(id)
}

internal class GlobalPlaybackStatusReducer(
    private val now: () -> Long = { android.os.SystemClock.elapsedRealtime() },
    private val transientDurationMillis: Long = 3_000L,
) {
    private val _state = MutableStateFlow<GlobalPlaybackStatus?>(null)
    val state: StateFlow<GlobalPlaybackStatus?> = _state.asStateFlow()
    private var nextId = 0L

    @Synchronized
    fun offline() {
        publish(GlobalPlaybackStatusKind.Offline, expiresAt = null, progress = null)
    }

    @Synchronized
    fun online() {
        if (_state.value?.kind == GlobalPlaybackStatusKind.Offline) {
            transient(GlobalPlaybackStatusKind.Connected, progress = 1f)
        }
    }

    @Synchronized
    fun active(kind: GlobalPlaybackStatusKind): Long {
        if (_state.value?.kind == GlobalPlaybackStatusKind.Offline) return _state.value?.id ?: 0L
        val id = ++nextId
        publish(kind, expiresAt = null, progress = null, id = id)
        return id
    }

    @Synchronized
    fun transient(
        kind: GlobalPlaybackStatusKind,
        progress: Float?,
    ): Long {
        if (_state.value?.kind == GlobalPlaybackStatusKind.Offline && kind != GlobalPlaybackStatusKind.Connected) {
            return _state.value?.id ?: 0L
        }
        val id = ++nextId
        publish(kind, now() + transientDurationMillis, progress, id)
        return id
    }

    @Synchronized
    fun expire(id: Long) {
        if (_state.value?.id == id && _state.value?.expiresAtElapsedMillis != null) _state.value = null
    }

    private fun publish(
        kind: GlobalPlaybackStatusKind,
        expiresAt: Long?,
        progress: Float?,
        id: Long = ++nextId,
    ) {
        _state.value = GlobalPlaybackStatus(kind, id, expiresAt, progress)
    }
}
