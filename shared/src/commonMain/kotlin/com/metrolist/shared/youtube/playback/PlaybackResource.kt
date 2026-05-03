package com.metrolist.shared.youtube.playback

import kotlinx.datetime.Instant

data class PlaybackResource(
    val videoId: String,
    val url: String,
    val headers: Map<String, String>,
    val loudnessDb: Double?,
    val expiresAt: Instant?,
    val contentLengthBytes: Long? = null,
    val clientName: String = "unknown",
    val profileId: String = "unknown",
    val requireBoundedRange: Boolean = true,
    val rangeChunkSizeBytes: Long = 1_048_576L,
    val playbackTrackingUrl: String? = null,
)
