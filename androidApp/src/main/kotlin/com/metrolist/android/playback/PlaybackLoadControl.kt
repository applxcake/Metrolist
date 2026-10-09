package com.metrolist.android.playback

import androidx.media3.common.C
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.DefaultAllocator

internal fun playbackTargetBufferBytes(hasVideo: Boolean): Int =
    if (hasVideo) {
        DefaultLoadControl.DEFAULT_VIDEO_BUFFER_SIZE_FOR_LOCAL_PLAYBACK + DefaultLoadControl.DEFAULT_AUDIO_BUFFER_SIZE
    } else {
        2 * 1024 * 1024
    }

internal fun createPlaybackLoadControl(bufferForPlaybackMs: Int = 2_000): DefaultLoadControl = PlaybackLoadControl(bufferForPlaybackMs)

private class PlaybackLoadControl(
    bufferForPlaybackMs: Int,
) : DefaultLoadControl(
        DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE),
        10_000, // Streaming and local minimum forward buffer.
        10_000,
        20_000, // Streaming and local maximum forward buffer.
        20_000,
        bufferForPlaybackMs,
        bufferForPlaybackMs,
        5_000, // Rebuffer recovery, including cached playback.
        5_000,
        C.LENGTH_UNSET,
        false,
        false,
        0,
        false,
        emptyMap(),
    ) {
    override fun calculateTargetBufferBytes(
        parameters: LoadControl.Parameters,
        trackSelectionArray: Array<out ExoTrackSelection?>,
    ): Int = playbackTargetBufferBytes(trackSelectionArray.any { it?.trackGroup?.type == C.TRACK_TYPE_VIDEO })
}
