package com.metrolist.desktop.playback

import com.metrolist.shared.playback.DesktopPlaybackFailure
import com.metrolist.shared.youtube.playback.shouldReportPlaybackFailure
import io.sentry.Sentry
import io.sentry.SentryLevel

internal data class PlaybackErrorContext(
    val stage: String,
    val videoId: String? = null,
    val clientName: String? = null,
    val profileId: String? = null,
    val sourceName: String? = null,
    val code: String? = null,
    val recovered: Boolean? = null,
    val retryCount: Int? = null,
)

internal object PlaybackErrorReporter {
    fun report(
        error: Throwable,
        context: PlaybackErrorContext,
    ) {
        if (context.recovered == true) return
        if (!error.shouldReportPlaybackFailure()) return
        capture(error, context)
    }

    fun report(
        failure: DesktopPlaybackFailure,
        context: PlaybackErrorContext,
    ) {
        if (context.recovered == true) return
        if (!failure.isReportable) return
        val error = failure.cause ?: DesktopPlaybackException(failure.message)
        if (!error.shouldReportPlaybackFailure()) return
        capture(
            error = error,
            context =
                context.copy(
                    sourceName = failure.sourceName ?: context.sourceName,
                    code = failure.code ?: context.code,
                ),
        )
    }

    private fun capture(
        error: Throwable,
        context: PlaybackErrorContext,
    ) {
        Sentry.captureException(error) { scope ->
            scope.level = SentryLevel.ERROR
            scope.setTag("error.domain", "playback")
            scope.setTag("playback.stage", context.stage)
            context.clientName?.let { scope.setTag("playback.client", it) }
            context.profileId?.let { scope.setTag("playback.profile", it) }
            context.sourceName?.let { scope.setExtra("playback.source", it) }
            context.code?.let { scope.setTag("playback.error_code", it) }
            context.recovered?.let { scope.setTag("playback.recovered", it.toString()) }
            context.videoId?.let { scope.setExtra("playback.video_id", it) }
            context.retryCount?.let { scope.setExtra("playback.retry_count", it.toString()) }
        }
    }
}

private class DesktopPlaybackException(
    message: String,
) : IllegalStateException(message)
