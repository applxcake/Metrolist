package com.metrolist.shared.api.lyrics

import io.ktor.client.HttpClient

/**
 * Provider for fetching lyrics from YouTube subtitles/captions.
 */
class YouTubeSubtitleLyricsProvider(
    private val httpClient: HttpClient,
) {
    val name: String = "YouTube Subtitle"

    /**
     * Get lyrics from YouTube subtitle/transcript for a given video ID.
     * This requires the YouTube transcript endpoint to be available in innertube.
     */
    suspend fun getLyrics(videoId: String): Result<String> {
        // YouTube transcript fetching requires specialized innertube endpoints
        // For now, return failure as this needs full innertube integration
        return Result.failure(Exception("YouTube subtitle provider requires innertube transcript endpoint"))
    }

    /**
     * Search for lyrics by title and artist using YouTube search.
     */
    suspend fun searchAndFetch(
        videoId: String,
        title: String,
        artist: String,
        duration: Long? = null,
    ): Result<String> = getLyrics(videoId)
}
