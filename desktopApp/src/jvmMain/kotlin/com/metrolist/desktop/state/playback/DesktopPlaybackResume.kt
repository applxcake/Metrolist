package com.metrolist.desktop.state.playback

internal fun completeDesktopPlaybackResume(
    positionMs: Long?,
    prepared: Boolean,
    currentTransition: Boolean,
    desiredPlaying: () -> Boolean,
    seek: (Long) -> Unit,
    setPlaying: (Boolean) -> Unit,
): Boolean {
    if (positionMs == null || !prepared || !currentTransition) return false
    seek(positionMs)
    setPlaying(desiredPlaying())
    return true
}
