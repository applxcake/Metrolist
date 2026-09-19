package com.metrolist.shared.api.artwork

import com.metrolist.shared.settings.YouTubeCanvasMode
import kotlin.random.Random

data class YouTubeCanvasClip(
    val startMs: Long,
    val endMs: Long,
)

fun youtubeCanvasPlaybackClips(
    mode: YouTubeCanvasMode,
    durationMs: Long?,
    randomStart: (Long) -> Long = Random::nextLong,
): List<YouTubeCanvasClip> =
    when (mode) {
        YouTubeCanvasMode.SHORT_CLIPS -> youtubeCanvasClips(durationMs, randomStart)
        YouTubeCanvasMode.FULL_VIDEO -> emptyList()
    }

fun youtubeCanvasClips(
    durationMs: Long?,
    randomStart: (Long) -> Long = Random::nextLong,
): List<YouTubeCanvasClip> {
    val duration = durationMs?.takeIf { it > 0L } ?: return emptyList()
    val clipLength = 3_000L.coerceAtMost(duration)
    val latestStart = (duration - clipLength).coerceAtLeast(0L)
    return List(4) {
        val start = if (latestStart > 0L) randomStart(latestStart + 1L).coerceIn(0L, latestStart) else 0L
        YouTubeCanvasClip(start, start + clipLength)
    }
}
