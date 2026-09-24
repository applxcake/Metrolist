package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource

internal data class PlaybackCacheCandidate(
    val playbackInstanceId: Long,
    val song: SongItem,
    val positionMs: Long,
    val resource: PlaybackResource?,
    val isPlaying: Boolean,
) {
    fun canCacheAgainst(current: PlaybackCacheCandidate): Boolean =
        playbackInstanceId == current.playbackInstanceId &&
            song.id == current.song.id &&
            positionMs == current.positionMs &&
            resource == current.resource &&
            isPlaying &&
            current.isPlaying &&
            positionMs >= 1_000L &&
            resource != null &&
            resource.videoId == song.id &&
            resource.url.startsWith("https://", ignoreCase = true)
}
