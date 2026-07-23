package com.metrolist.android.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.metrolist.shared.youtube.playback.StreamDiagnostics
import com.metrolist.shared.youtube.playback.StreamResolveException
import com.metrolist.shared.youtube.playback.shouldReportPlaybackFailure
import io.sentry.Breadcrumb
import io.sentry.Sentry
import io.sentry.SentryLevel

internal object PlaybackErrorReporter {
    private var lastPlaybackBreadcrumbKey: String? = null

    private val resourceExtraKeys =
        listOf(
            "playback.selected_client",
            "playback.selected_profile",
            "playback.selected_user_agent",
            "playback.itag",
            "playback.mime_type",
            "playback.codecs",
            "playback.bitrate",
            "playback.sample_rate",
            "playback.stream_attempts",
            "playback.user_agents_tried",
            "playback.authenticated_watch_page",
        )
    private val playbackExtraKeys =
        listOf(
            "playback.song_title",
            "playback.song_artists",
            "playback.song_album",
            "playback.song_duration_seconds",
            "playback.song_explicit",
            "playback.song_source",
        ) + resourceExtraKeys

    fun setActivePlayback(
        song: SongItem,
        resource: PlaybackResource,
    ) {
        Sentry.setTag("playback.video_id", song.id)
        Sentry.setTag("playback.client", resource.clientName)
        Sentry.setTag("playback.profile", resource.profileId)
        setSongExtras(song, Sentry::setExtra)
        setResourceExtras(resource, Sentry::setExtra)

        val breadcrumbKey = "${song.id}:${resource.clientName}:${resource.profileId}:${resource.itag}"
        if (lastPlaybackBreadcrumbKey != breadcrumbKey) {
            lastPlaybackBreadcrumbKey = breadcrumbKey
            Sentry.addBreadcrumb(
                Breadcrumb().apply {
                    category = "playback"
                    message = "Playback started"
                    level = SentryLevel.INFO
                    setData("video_id", song.id)
                    setData("title", song.title)
                    setData("artists", song.artists.joinToString { it.name })
                    setData("client", resource.clientName)
                    setData("profile", resource.profileId)
                },
            )
        }
    }

    fun clearActivePlayback() {
        lastPlaybackBreadcrumbKey = null
        listOf("playback.video_id", "playback.client", "playback.profile").forEach(Sentry::removeTag)
        playbackExtraKeys.forEach(Sentry::removeExtra)
    }

    fun report(
        error: Throwable,
        context: PlaybackErrorContext,
    ) {
        if (context.recovered == true) return
        if (!error.shouldReportPlaybackFailure()) return

        Sentry.captureException(error) { scope ->
            scope.level = SentryLevel.ERROR
            scope.setTag("error.domain", "playback")
            scope.setTag("playback.stage", context.stage)
            context.videoId?.let {
                scope.setTag("playback.video_id", it)
                scope.setExtra("playback.video_id", it)
            }
            context.clientName?.let { scope.setTag("playback.client", it) }
            context.profileId?.let { scope.setTag("playback.profile", it) }
            context.responseCode?.let { scope.setTag("playback.http_status", it.toString()) }
            context.playerErrorCode?.let { scope.setTag("playback.error_code", it.toString()) }
            context.recovered?.let { scope.setTag("playback.recovered", it.toString()) }
            context.queueIndex?.let { scope.setExtra("playback.queue_index", it.toString()) }
            context.queueSize?.let { scope.setExtra("playback.queue_size", it.toString()) }
            context.song?.let { song -> setSongExtras(song, scope::setExtra) }
            if (context.song != null && context.resource == null) {
                resourceExtraKeys.forEach(scope::removeExtra)
                if (context.clientName == null) scope.removeTag("playback.client")
                if (context.profileId == null) scope.removeTag("playback.profile")
            }
            context.resource?.let { resource -> setResourceExtras(resource, scope::setExtra) }
            val diagnostics = error.streamDiagnostics() ?: context.resource?.streamDiagnostics
            diagnostics?.let { setDiagnosticsExtras(it, scope::setExtra) }
        }
    }

    private fun Throwable.streamDiagnostics(): StreamDiagnostics? {
        val pending = java.util.ArrayDeque<Throwable>().apply { add(this@streamDiagnostics) }
        val seen = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Throwable, Boolean>())
        while (pending.isNotEmpty()) {
            val current = pending.removeFirst()
            if (!seen.add(current)) continue
            if (current is StreamResolveException && current.diagnostics != null) return current.diagnostics
            current.cause?.let(pending::addLast)
            current.suppressed.forEach(pending::addLast)
        }
        return null
    }

    private fun setSongExtras(
        song: SongItem,
        setExtra: (String, String) -> Unit,
    ) {
        setExtra("playback.song_title", song.title)
        setExtra("playback.song_artists", song.artists.joinToString { it.name })
        setExtra("playback.song_album", song.album?.name ?: "unknown")
        setExtra("playback.song_duration_seconds", song.duration?.toString() ?: "unknown")
        setExtra("playback.song_explicit", song.isExplicit.toString())
        setExtra(
            "playback.song_source",
            if (song.isLocal) {
                "local"
            } else if (song.isUploaded) {
                "upload"
            } else {
                "youtube"
            },
        )
    }

    private fun setResourceExtras(
        resource: PlaybackResource,
        setExtra: (String, String) -> Unit,
    ) {
        setExtra("playback.selected_client", resource.clientName)
        setExtra("playback.selected_profile", resource.profileId)
        setExtra("playback.selected_user_agent", resource.headers["User-Agent"] ?: "none")
        setExtra("playback.itag", resource.itag?.toString() ?: "unknown")
        setExtra("playback.mime_type", resource.mimeType ?: "unknown")
        setExtra("playback.codecs", resource.codecs ?: "unknown")
        setExtra("playback.bitrate", resource.bitrate?.toString() ?: "unknown")
        setExtra("playback.sample_rate", resource.sampleRate?.toString() ?: "unknown")
        resource.streamDiagnostics?.let { setDiagnosticsExtras(it, setExtra) }
            ?: run {
                setExtra("playback.stream_attempts", "none")
                setExtra("playback.user_agents_tried", "none")
                setExtra("playback.authenticated_watch_page", "false")
            }
    }

    private fun setDiagnosticsExtras(
        diagnostics: StreamDiagnostics,
        setExtra: (String, String) -> Unit,
    ) {
        setExtra(
            "playback.stream_attempts",
            diagnostics.attempts.joinToString(" -> ") { attempt ->
                "${attempt.clientName}[${attempt.profileId ?: "unknown"}]=${attempt.outcome}"
            },
        )
        setExtra(
            "playback.user_agents_tried",
            diagnostics.attempts
                .distinctBy { it.clientName to it.userAgent }
                .joinToString("\n") { "${it.clientName}: ${it.userAgent}" },
        )
        setExtra("playback.authenticated_watch_page", diagnostics.usedAuthenticatedWatchPage.toString())
    }
}
