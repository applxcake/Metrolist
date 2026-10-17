package com.metrolist.shared.discord

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

internal data class DiscordPlaybackUpdate(
    val keepConnected: Boolean,
    val songId: String?,
    val activity: DiscordActivity?,
)

/** Serialize suspension and reconnect so an old shutdown cannot close a resumed session. */
internal suspend fun maintainDiscordPlaybackSession(
    updates: Flow<DiscordPlaybackUpdate>,
    connect: () -> Unit,
    disconnect: suspend () -> Unit,
    publish: (DiscordPlaybackUpdate) -> Unit,
) {
    var connected = false
    try {
        updates.collect { update ->
            if (update.keepConnected) {
                if (!connected) {
                    connect()
                    connected = true
                }
                publish(update)
            } else if (connected) {
                disconnect()
                connected = false
            }
        }
    } finally {
        if (connected) withContext(NonCancellable) { disconnect() }
    }
}
