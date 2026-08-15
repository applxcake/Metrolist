package com.metrolist.shared.youtube.playback

import com.metrolist.shared.youtube.extraction.models.ContentHints

interface StreamResolver {
    suspend fun resolve(
        videoId: String,
        hints: ContentHints = ContentHints(),
        audioQuality: AudioQuality = AudioQuality.AUTO,
    ): PlaybackResource

    suspend fun refresh(
        videoId: String,
        hints: ContentHints = ContentHints(),
        audioQuality: AudioQuality = AudioQuality.AUTO,
    ): PlaybackResource

    suspend fun prewarm() {}

    suspend fun clearPlaybackFailures(videoId: String) {}

    suspend fun invalidateAttestation() {}

    /** Notify the cipher/config workflow that a deciphered stream was rejected by the CDN. */
    suspend fun refreshPlayerConfigAfterStreamRejection(): Boolean = false

    suspend fun close() {}

    suspend fun reportPlaybackFailure(
        videoId: String,
        clientName: String?,
        responseCode: Int?,
        profileId: String? = null,
        hints: ContentHints = ContentHints(),
    ) {}
}
