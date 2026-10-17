package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource

internal data class PlaybackCacheCandidate(
    val playbackInstanceId: Long,
    val song: SongItem,
    val positionMs: Long,
    val durationMs: Long,
    val resource: PlaybackResource?,
    val isPlaying: Boolean,
) {
    fun canCacheAgainst(current: PlaybackCacheCandidate): Boolean =
        playbackInstanceId == current.playbackInstanceId &&
            song.id == current.song.id &&
            positionMs == current.positionMs &&
            durationMs == current.durationMs &&
            resource == current.resource &&
            isPlaying &&
            current.isPlaying &&
            hasReachedPlaybackCacheThreshold(positionMs, durationMs) &&
            resource != null &&
            resource.videoId == song.id &&
            resource.url.startsWith("https://", ignoreCase = true)
}

internal fun selectPlaybackCacheInstance(
    current: Pair<Long, SongItem>?,
    crossfadeOutgoing: Pair<Long, SongItem>?,
    isCrossfading: Boolean,
): Pair<Long, SongItem>? = if (isCrossfading) crossfadeOutgoing else current

private const val CACHE_START_THRESHOLD_PERCENT = 75L

// Split the multiplication into quotient and remainder to avoid overflowing for very long durations.
fun hasReachedPlaybackCacheThreshold(
    positionMs: Long,
    durationMs: Long,
): Boolean =
    durationMs > 0L && positionMs >= durationMs / 100L * CACHE_START_THRESHOLD_PERCENT +
        (durationMs % 100L * CACHE_START_THRESHOLD_PERCENT + 99L) / 100L
