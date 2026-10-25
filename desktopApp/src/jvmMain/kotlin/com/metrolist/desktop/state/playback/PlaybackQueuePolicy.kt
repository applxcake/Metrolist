package com.metrolist.desktop.state.playback

import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem

internal enum class PlaybackQueueAction {
    REPLAY_CURRENT,
    PLAY_NEXT,
    RESTART_QUEUE,
    AUTOPLAY,
    STOP,
}

internal data class PlaybackQueueDecision(
    val action: PlaybackQueueAction,
    val song: SongItem? = null,
)

internal fun PlaybackQueueAction.replacesCastMedia(): Boolean =
    this == PlaybackQueueAction.REPLAY_CURRENT ||
        this == PlaybackQueueAction.PLAY_NEXT ||
        this == PlaybackQueueAction.RESTART_QUEUE

internal fun decidePlaybackQueueTransition(
    repeatMode: RepeatMode,
    fromEof: Boolean,
    currentTrack: SongItem?,
    queueItems: List<SongItem>,
    currentIndex: Int,
    repeatCurrentAttempted: Boolean = false,
    autoLoadMore: Boolean = true,
): PlaybackQueueDecision {
    if (repeatMode == RepeatMode.ONE && fromEof && currentTrack != null && !repeatCurrentAttempted) {
        return PlaybackQueueDecision(PlaybackQueueAction.REPLAY_CURRENT, currentTrack)
    }

    queueItems.getOrNull(currentIndex + 1)?.let { next ->
        return PlaybackQueueDecision(PlaybackQueueAction.PLAY_NEXT, next)
    }

    if (repeatMode == RepeatMode.ALL && queueItems.isNotEmpty()) {
        return PlaybackQueueDecision(PlaybackQueueAction.RESTART_QUEUE, queueItems.first())
    }

    return if (autoLoadMore && repeatMode == RepeatMode.OFF) {
        PlaybackQueueDecision(PlaybackQueueAction.AUTOPLAY)
    } else {
        PlaybackQueueDecision(PlaybackQueueAction.STOP)
    }
}
