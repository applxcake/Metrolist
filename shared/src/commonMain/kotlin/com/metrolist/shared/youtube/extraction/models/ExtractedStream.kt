package com.metrolist.shared.youtube.extraction.models

import kotlinx.datetime.Instant

data class ExtractedStream(
    val videoId: String,
    val audioUrl: String,
    val headers: Map<String, String>,
    val loudnessDb: Double?,
    val expiresAt: Instant?,
    val itag: Int,
    val clientName: String,
)
