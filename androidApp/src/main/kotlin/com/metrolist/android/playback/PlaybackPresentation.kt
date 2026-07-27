package com.metrolist.android.playback

import androidx.media3.common.Player

internal fun shouldPresentPlaying(
    playWhenReady: Boolean,
    playbackState: Int,
): Boolean = playWhenReady && playbackState != Player.STATE_IDLE && playbackState != Player.STATE_ENDED

internal fun restoredPlaybackPosition(
    currentPosition: Long,
    playbackState: Int,
): Long = if (playbackState == Player.STATE_ENDED) 0L else currentPosition.coerceAtLeast(0L)

internal fun shouldResumePersistedPlayback(
    playWhenReady: Boolean,
    playbackState: Int,
): Boolean = playWhenReady && playbackState != Player.STATE_ENDED
