package com.metrolist.android.playback.sabr

import com.metrolist.shared.api.innertube.sabr.SabrChunk
import java.util.concurrent.ConcurrentHashMap

class SabrSeekCoordinator {
    private val states = ConcurrentHashMap<String, State>()

    fun requestSeek(
        videoId: String,
        positionMs: Long,
    ) {
        state(videoId).setPendingSeek(positionMs.coerceAtLeast(0L))
    }

    fun initialPlayerTimeMs(
        videoId: String,
        bytePosition: Long,
        durationMs: Long,
    ): Long {
        val state = state(videoId)
        if (bytePosition <= 0L) {
            state.consumePendingSeek()
            return 0L
        }
        val targetMs = state.consumePendingSeek() ?: state.timeForBytePosition(bytePosition) ?: return 0L
        return (targetMs - SEEK_PREROLL_MS).coerceIn(0L, (durationMs - 1L).coerceAtLeast(0L))
    }

    fun recordChunk(
        videoId: String,
        chunk: SabrChunk,
    ) {
        if (!chunk.isInitialization && chunk.startMs != null && chunk.durationMs != null) {
            state(videoId).record(chunk)
        }
    }

    fun clear(videoId: String) {
        states.remove(videoId)
    }

    fun clear() {
        states.clear()
    }

    private fun state(videoId: String): State = states.getOrPut(videoId, ::State)

    private class State {
        private var pendingSeekMs: Long? = null
        private val segments = ArrayDeque<SegmentPosition>()

        @Synchronized
        fun setPendingSeek(positionMs: Long) {
            pendingSeekMs = positionMs
        }

        @Synchronized
        fun consumePendingSeek(): Long? = pendingSeekMs.also { pendingSeekMs = null }

        @Synchronized
        fun record(chunk: SabrChunk) {
            segments.removeAll { it.startRange == chunk.startRange }
            segments +=
                SegmentPosition(
                    startRange = chunk.startRange,
                    endRangeExclusive = chunk.endRangeExclusive,
                    startMs = checkNotNull(chunk.startMs),
                )
            while (segments.size > MAX_INDEXED_SEGMENTS) segments.removeFirst()
        }

        @Synchronized
        fun timeForBytePosition(position: Long): Long? =
            segments
                .lastOrNull { position in it.startRange until it.endRangeExclusive }
                ?.startMs
    }

    private data class SegmentPosition(
        val startRange: Long,
        val endRangeExclusive: Long,
        val startMs: Long,
    )

    private companion object {
        const val SEEK_PREROLL_MS = 10_000L
        const val MAX_INDEXED_SEGMENTS = 512
    }
}
