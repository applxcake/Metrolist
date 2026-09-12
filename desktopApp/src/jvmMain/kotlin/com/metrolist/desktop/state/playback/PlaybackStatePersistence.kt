package com.metrolist.desktop.state

import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.playback.MusicQueueSnapshot
import com.metrolist.shared.settings.Settings
import kotlinx.serialization.json.Json

internal interface PlaybackStateStore {
    var persistentQueue: Boolean
    var persistentPlaybackState: String
    var rememberShuffleAndRepeat: Boolean
}

private object SettingsPlaybackStateStore : PlaybackStateStore {
    override var persistentQueue: Boolean
        get() = Settings.shared.persistentQueue
        set(value) {
            Settings.shared.persistentQueue = value
        }
    override var persistentPlaybackState: String
        get() = Settings.shared.persistentPlaybackState
        set(value) {
            Settings.shared.persistentPlaybackState = value
        }
    override var rememberShuffleAndRepeat: Boolean
        get() = Settings.shared.rememberShuffleAndRepeat
        set(value) {
            Settings.shared.rememberShuffleAndRepeat = value
        }
}

internal class PlaybackStatePersistence(
    private val store: PlaybackStateStore = SettingsPlaybackStateStore,
) {
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    private var lastEncodedState: String? = null

    fun persist(
        snapshot: MusicQueueSnapshot,
        positionMs: Long,
        repeatMode: RepeatMode,
        force: Boolean = false,
    ) {
        if (!store.persistentQueue) {
            clear()
            return
        }
        if (snapshot.displayedItems.isEmpty() || snapshot.currentIndex !in snapshot.displayedItems.indices) {
            clear()
            return
        }
        val encoded =
            runCatching {
                json.encodeToString(
                    PersistedPlaybackState.serializer(),
                    PersistedPlaybackState(snapshot, positionMs, repeatMode),
                )
            }.getOrNull() ?: return
        if (force || encoded != lastEncodedState) {
            store.persistentPlaybackState = encoded
            lastEncodedState = encoded
        }
    }

    fun restore(): PersistedPlaybackState? {
        if (!store.persistentQueue) {
            clear()
            return null
        }
        val raw =
            store.persistentPlaybackState.takeIf(String::isNotBlank) ?: run {
                clear()
                return null
            }
        val state =
            runCatching {
                json.decodeFromString(PersistedPlaybackState.serializer(), raw)
            }.getOrElse {
                clear()
                return null
            }
        if (state.queue.displayedItems.isEmpty() || state.queue.currentIndex !in state.queue.displayedItems.indices) {
            clear()
            return null
        }
        return state.copy(
            queue = state.queue.forRestore(store.rememberShuffleAndRepeat),
            repeatMode = if (store.rememberShuffleAndRepeat) state.repeatMode else RepeatMode.OFF,
        )
    }

    private fun clear() {
        if (store.persistentPlaybackState.isNotEmpty()) store.persistentPlaybackState = ""
        lastEncodedState = null
    }
}
