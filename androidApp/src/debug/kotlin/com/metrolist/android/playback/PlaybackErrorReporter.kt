package com.metrolist.android.playback

internal object PlaybackErrorReporter {
    fun report(
        error: Throwable,
        context: PlaybackErrorContext,
    ) = Unit
}
