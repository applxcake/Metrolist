package com.metrolist.shared.playback

import com.metrolist.shared.youtube.playback.PlaybackResource

internal fun canUseIosAudioProcessingTap(
    resource: PlaybackResource?,
    url: String,
    opusEnabled: Boolean = IOS_OPUS_PLAYBACK_ENABLED,
): Boolean {
    if (resource != null) return resource.isDirectFile && !resource.isSabr && (!resource.requireBoundedRange || opusEnabled)
    val path = url.substringBefore('?').lowercase()
    return !path.endsWith(".m3u8") && !path.endsWith(".mpd")
}
