package com.metrolist.desktop.state.playback

internal fun completeDesktopPlaybackResume(
    positionMs: Long?,
    prepared: Boolean,
    currentTransition: Boolean,
    startPaused: Boolean,
    seek: (Long) -> Unit,
    setPlaying: (Boolean) -> Unit,
): Boolean {
    if (positionMs == null || !prepared || !currentTransition) return false
    seek(positionMs)
    setPlaying(!startPaused)
    return true
}
