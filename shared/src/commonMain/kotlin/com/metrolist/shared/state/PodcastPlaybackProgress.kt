package com.metrolist.shared.state

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isPodcast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.time.TimeSource

/** Called on the player thread; ordered writes may outlive the playback service. */
class PodcastPlaybackProgress(
    private val writerScope: CoroutineScope,
    private val save: suspend (SongItem, Long, Long) -> Unit,
    private val onError: (Exception) -> Unit,
    private val timeSource: TimeSource = TimeSource.Monotonic,
) {
    private data class Checkpoint(
        val song: SongItem,
        val position: Long,
        val duration: Long,
    )

    private var current: Checkpoint? = null
    private var lastSaved: Checkpoint? = null
    private var lastWrite = timeSource.markNow()
    private var pendingWrite: Job? = null
    private var wasPlaying = false

    fun update(
        song: SongItem?,
        positionMs: Long,
        durationMs: Long,
        playing: Boolean,
    ) {
        if (current?.song?.id != song?.id) {
            flush()
            current = null
            lastSaved = null
        }
        val previous = current
        current = song?.takeIf { it.isPodcast }?.let { Checkpoint(it, positionMs.coerceAtLeast(0L), durationMs) }
        if (current != null &&
            (current!!.position > 0L || (previous?.position ?: 0L) > 0L) &&
            (!playing || !wasPlaying || lastWrite.elapsedNow().inWholeMilliseconds >= 5_000L)
        ) {
            flush()
        }
        wasPlaying = playing
    }

    fun flush(): Job? {
        val checkpoint = current ?: return pendingWrite
        if (checkpoint == lastSaved || (checkpoint.position == 0L && lastSaved == null)) return pendingWrite
        lastSaved = checkpoint
        lastWrite = timeSource.markNow()
        val previousWrite = pendingWrite
        pendingWrite =
            writerScope.launch {
                previousWrite?.join()
                try {
                    save(checkpoint.song, checkpoint.position, checkpoint.duration)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    onError(error)
                }
            }
        return pendingWrite
    }
}
