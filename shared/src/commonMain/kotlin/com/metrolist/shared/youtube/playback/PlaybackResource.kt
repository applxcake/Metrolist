package com.metrolist.shared.youtube.playback

import kotlinx.datetime.Instant

data class PlaybackResource(
    val videoId: String,
    val url: String,
    val headers: Map<String, String>,
    val loudnessDb: Double?,
    val expiresAt: Instant?,
)
