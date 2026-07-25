package com.metrolist.android.playback

import androidx.media3.common.Player

internal fun shouldPresentPlaying(
    playWhenReady: Boolean,
    playbackState: Int,
): Boolean = playWhenReady && playbackState != Player.STATE_IDLE && playbackState != Player.STATE_ENDED
