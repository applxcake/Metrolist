package com.metrolist.android.playback

internal data class PlaybackErrorContext(
    val stage: String,
    val videoId: String? = null,
    val clientName: String? = null,
    val profileId: String? = null,
    val responseCode: Int? = null,
    val playerErrorCode: Int? = null,
    val queueIndex: Int? = null,
    val queueSize: Int? = null,
    val recovered: Boolean? = null,
)
