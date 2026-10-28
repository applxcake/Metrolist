package com.metrolist.shared.scrobble

import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray

@Serializable
enum class ScrobbleProvider { LAST_FM, LISTEN_BRAINZ }

@Serializable
data class PendingScrobble(
    val id: String,
    val provider: ScrobbleProvider,
    val account: String,
    val track: String,
    val artist: String,
    val album: String? = null,
    val albumArtist: String? = null,
    val duration: Long? = null,
    val timestamp: Long,
    val attemptCount: Int = 0,
    val nextAttemptAtMs: Long = 0L,
)

object PendingScrobbleStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val revision = MutableStateFlow(0L)
    internal val changes = revision.asStateFlow()
    private val mutex = Mutex()

    suspend fun all(): List<PendingScrobble> = mutex.withLock { read() }

    suspend fun enqueue(scrobble: PendingScrobble) =
        mutex.withLock {
            val entries = read().filterNot { it.id == scrobble.id } + scrobble
            write(entries)
        }

    suspend fun upsert(scrobble: PendingScrobble) = upsert(listOf(scrobble))

    suspend fun upsert(scrobbles: List<PendingScrobble>) =
        mutex.withLock {
            if (scrobbles.isEmpty()) return@withLock
            val ids = scrobbles.mapTo(mutableSetOf()) { it.id }
            write(read().filterNot { it.id in ids } + scrobbles)
        }

    suspend fun remove(id: String) =
        mutex.withLock {
            write(read().filterNot { it.id == id })
        }

    suspend fun clear(provider: ScrobbleProvider) =
        mutex.withLock {
            write(read().filterNot { it.provider == provider })
        }

    private fun read(): List<PendingScrobble> {
        val raw = Settings.shared.pendingScrobblesJson
        return runCatching {
            val elements = json.parseToJsonElement(raw).jsonArray
            val valid = elements.mapNotNull { runCatching { json.decodeFromJsonElement<PendingScrobble>(it) }.getOrNull() }
            if (valid.size != elements.size) {
                Settings.shared.corruptPendingScrobblesJson = raw.take(MAX_QUARANTINE_LENGTH)
                write(valid)
            }
            valid
        }.getOrElse {
            Settings.shared.corruptPendingScrobblesJson = raw.take(MAX_QUARANTINE_LENGTH)
            write(emptyList())
            emptyList()
        }
    }

    private fun write(entries: List<PendingScrobble>) {
        Settings.shared.pendingScrobblesJson = json.encodeToString(entries)
        revision.update { it + 1L }
    }

    private const val MAX_QUARANTINE_LENGTH = 1_000_000
}
