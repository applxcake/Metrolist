package com.metrolist.shared.playback

data class DesktopPlaybackFailure(
    val stage: String,
    val message: String,
    val cause: Throwable? = null,
    val sourceName: String? = null,
    val code: String? = null,
    val isReportable: Boolean = true,
    val videoId: String? = null,
    val playbackInstanceId: Long? = null,
)
