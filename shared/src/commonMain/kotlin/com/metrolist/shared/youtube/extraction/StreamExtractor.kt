package com.metrolist.shared.youtube.extraction

import com.metrolist.shared.youtube.extraction.models.ContentHints
import com.metrolist.shared.youtube.extraction.models.ExtractedStream
import com.metrolist.shared.youtube.playback.AudioQuality

interface StreamExtractor {
    suspend fun prewarm()

    suspend fun extract(
        videoId: String,
        hints: ContentHints,
        excludedClients: Set<String> = emptySet(),
        audioQuality: AudioQuality = AudioQuality.AUTO,
    ): ExtractedStream?
}
