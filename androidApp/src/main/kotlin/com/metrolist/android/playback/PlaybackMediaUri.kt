package com.metrolist.android.playback

private val PLAYBACK_RESOURCE_URI = Regex("^metrolist://resource/([^/?#]+)(?:\\?.*)?$")

internal fun playbackMediaUri(
    resourceKey: String,
    hasVideo: Boolean,
    videoItag: Int? = null,
): String = "metrolist://resource/$resourceKey${if (hasVideo) "?video=1${videoItag?.let { "&itag=$it" }.orEmpty()}" else ""}"

internal fun playbackResourceKey(uri: String?): String? =
    uri?.let { PLAYBACK_RESOURCE_URI.matchEntire(it)?.groupValues?.get(1) }

internal fun playbackMediaItemNeedsRefresh(
    currentUri: String?,
    resourceKey: String,
    hasVideo: Boolean,
    videoItag: Int? = null,
): Boolean = currentUri != playbackMediaUri(resourceKey, hasVideo, videoItag)

internal fun playbackMediaItemIsReady(
    currentUri: String?,
    resourceKey: String,
    resourceHasVideo: Boolean,
    videoItag: Int? = null,
    songRequiresVideo: Boolean,
    videoFallbackAccepted: Boolean,
): Boolean {
    if (songRequiresVideo && !resourceHasVideo && !videoFallbackAccepted) return false
    return !playbackMediaItemNeedsRefresh(currentUri, resourceKey, resourceHasVideo, videoItag)
}
