package com.metrolist.shared.api.lyrics

import kotlinx.serialization.json.JsonObject

data class YouTubeTranscriptCue(
    val text: String,
    val startMs: Long,
    val durationMs: Long,
)

interface YouTubeLyricsApi {
    suspend fun watchNext(videoId: String): JsonObject

    suspend fun browse(browseId: String): JsonObject

    suspend fun player(videoId: String): JsonObject

    suspend fun transcript(videoId: String): List<YouTubeTranscriptCue>

    suspend fun getText(url: String): String
}
