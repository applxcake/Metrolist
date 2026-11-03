package com.metrolist.shared.youtube.playback

import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.PlaybackFailureCategory

interface StreamResolver {
    suspend fun resolve(
        videoId: String,
        hints: ContentHints = ContentHints(),
        audioQuality: AudioQuality = AudioQuality.AUTO,
        sourceSong: SongItem? = null,
    ): PlaybackResource

    suspend fun refresh(
        videoId: String,
        hints: ContentHints = ContentHints(),
        audioQuality: AudioQuality = AudioQuality.AUTO,
        sourceSong: SongItem? = null,
    ): PlaybackResource

    suspend fun resolveRemote(
        videoId: String,
        hints: ContentHints,
        audioQuality: AudioQuality,
        sourceSong: SongItem? = null,
        refresh: Boolean = false,
        excludedProfiles: Set<String> = emptySet(),
    ): PlaybackResource =
        if (refresh) refresh(videoId, hints, audioQuality, sourceSong) else resolve(videoId, hints, audioQuality, sourceSong)

    suspend fun prewarm() {}

    suspend fun clearPlaybackFailures(videoId: String) {}

    suspend fun invalidateNetworkScope(state: PlaybackNetworkState) {}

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
        category: PlaybackFailureCategory = PlaybackFailureCategory.UNKNOWN,
    ) {}

    suspend fun reportPlaybackSuccess(
        profileId: String?,
        hints: ContentHints = ContentHints(),
    ) {}
}
