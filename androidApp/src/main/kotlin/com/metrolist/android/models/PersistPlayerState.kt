/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.models

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueSnapshot
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.concurrent.atomic.AtomicLong

internal val playbackPersistenceJson =
    Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

@Serializable
data class PersistRadioQueueChip(
    val id: String,
    val title: String,
    val playlistId: String,
    val params: String? = null,
    val isSelected: Boolean = false,
)

@Serializable
data class PersistPlayerState(
    val playWhenReady: Boolean,
    val repeatMode: Int,
    val shuffleModeEnabled: Boolean,
    val volume: Float,
    val currentPosition: Long,
    val currentMediaItemIndex: Int,
    val playbackState: Int,
    val queueTitle: String? = null,
    val queueSongs: List<SongItem> = emptyList(),
    val queueSnapshot: MusicQueueSnapshot? = null,
    val radioQueueSeedSongId: String? = null,
    val radioQueueFinite: Boolean? = null,
    val radioQueue: Boolean = false,
    val queueSessionId: Long? = null,
    val radioQueueChips: List<PersistRadioQueueChip> = emptyList(),
    val radioQueueSelectedChipId: String? = null,
    val radioQueueContinuation: String? = null,
    val radioQueuePlaylistId: String? = null,
    val radioQueueParams: String? = null,
) : java.io.Serializable

internal class PlaybackPersistenceWriter(
    private val writeStoredValue: (String) -> Unit,
) {
    class Request internal constructor(
        internal val revision: Long,
        internal val state: PersistPlayerState?,
    )

    private val lock = Any()
    private val revision = AtomicLong()

    fun request(state: PersistPlayerState?): Request = Request(revision.incrementAndGet(), state)

    fun write(request: Request) {
        val storedValue = encode(request.state)
        synchronized(lock) {
            if (request.revision != revision.get()) return
            writeStoredValue(storedValue)
        }
    }

    fun writeCurrent(state: PersistPlayerState?) {
        val storedValue = encode(state)
        synchronized(lock) {
            revision.incrementAndGet()
            writeStoredValue(storedValue)
        }
    }

    private fun encode(state: PersistPlayerState?): String =
        state?.let { playbackPersistenceJson.encodeToString(PersistPlayerState.serializer(), it) }.orEmpty()
}
