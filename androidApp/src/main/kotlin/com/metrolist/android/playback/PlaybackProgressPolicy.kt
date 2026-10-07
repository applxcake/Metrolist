package com.metrolist.android.playback

import com.metrolist.shared.model.SongItem

internal fun playbackDurationMs(
    backendDurationMs: Long,
    selectedSong: SongItem?,
    playbackPrepared: Boolean,
): Long =
    backendDurationMs.takeIf { playbackPrepared && it >= 0L }
        ?: selectedSong?.duration?.times(1_000L)?.coerceAtLeast(0L)
        ?: 0L
