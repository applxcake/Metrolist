package com.metrolist.android.playback

import com.metrolist.shared.youtube.playback.shouldReportPlaybackFailure
import io.sentry.Sentry
import io.sentry.SentryLevel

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

internal object PlaybackErrorReporter {
    fun report(
        error: Throwable,
        context: PlaybackErrorContext,
    ) {
        if (!error.shouldReportPlaybackFailure()) return

        Sentry.captureException(error) { scope ->
            scope.level = if (context.recovered == true) SentryLevel.WARNING else SentryLevel.ERROR
            scope.setTag("error.domain", "playback")
            scope.setTag("playback.stage", context.stage)
            context.clientName?.let { scope.setTag("playback.client", it) }
            context.profileId?.let { scope.setTag("playback.profile", it) }
            context.responseCode?.let { scope.setTag("playback.http_status", it.toString()) }
            context.playerErrorCode?.let { scope.setTag("playback.error_code", it.toString()) }
            context.recovered?.let { scope.setTag("playback.recovered", it.toString()) }
            context.videoId?.let { scope.setExtra("playback.video_id", it) }
            context.queueIndex?.let { scope.setExtra("playback.queue_index", it.toString()) }
            context.queueSize?.let { scope.setExtra("playback.queue_size", it.toString()) }
        }
    }
}
