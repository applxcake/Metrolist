package com.metrolist.shared.youtube.playback

import com.metrolist.shared.youtube.extraction.InnerTubeExtractor
import com.metrolist.shared.youtube.extraction.models.ContentHints
import com.metrolist.shared.youtube.logging.YtLogger
import kotlin.time.Clock

class DefaultStreamResolver(
    private val extractor: InnerTubeExtractor,
) : StreamResolver {
    companion object {
        private const val TAG = "StreamResolver"
    }

    override suspend fun resolve(videoId: String, hints: ContentHints): PlaybackResource {
        val startTime = Clock.System.now().toEpochMilliseconds()
        YtLogger.d(TAG, "resolve start videoId=$videoId hints=$hints")
        val stream = extractor.extract(videoId, hints)
            ?: throw IllegalStateException("Unable to resolve stream for $videoId")
        val elapsed = Clock.System.now().toEpochMilliseconds() - startTime
        YtLogger.d(
            TAG,
            "resolve success videoId=$videoId client=${stream.clientName} itag=${stream.itag} hasHeaders=${stream.headers.isNotEmpty()} elapsed=${elapsed}ms",
        )
        return stream.toPlaybackResource(videoId)
    }

    override suspend fun refresh(videoId: String, hints: ContentHints): PlaybackResource {
        YtLogger.d(TAG, "refresh requested videoId=$videoId hints=$hints")
        return resolve(videoId, hints)
    }

    private fun com.metrolist.shared.youtube.extraction.models.ExtractedStream.toPlaybackResource(videoId: String) =
        PlaybackResource(
            videoId = videoId,
            url = audioUrl,
            headers = headers,
            loudnessDb = loudnessDb,
            expiresAt = expiresAt,
        )
}
