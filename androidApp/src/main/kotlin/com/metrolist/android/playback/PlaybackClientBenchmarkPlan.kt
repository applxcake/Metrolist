package com.metrolist.android.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.strategy.PlaybackClientCatalog

internal const val PLAYBACK_CLIENT_BENCHMARK_PLAY_MS = 70_000L
internal const val PLAYBACK_CLIENT_BENCHMARK_BACK_SEEK_MS = 30_000L
internal const val PLAYBACK_CLIENT_BENCHMARK_FORWARD_SEEK_MS = 40_000L
internal const val PLAYBACK_CLIENT_BENCHMARK_READY_TIMEOUT_MS = 45_000L
internal const val PLAYBACK_CLIENT_BENCHMARK_SEEK_TIMEOUT_MS = 30_000L

internal val playbackClientBenchmarkProbes =
    listOf(
        PlaybackClientBenchmarkProbe(
            song = benchmarkSong("p44RM_ZQGgE", "Rain Capsule", 220),
        ),
        PlaybackClientBenchmarkProbe(
            song = benchmarkSong("1-iKwZKc7Ok", "Baby Shark", 96),
            isKidsContent = true,
        ),
        PlaybackClientBenchmarkProbe(
            song = benchmarkSong("5QBLlknVo7E", "fuckmarrykill", 213, isExplicit = true),
            isAgeRestricted = true,
        ),
    )

private fun benchmarkSong(
    id: String,
    title: String,
    durationSeconds: Long,
    isExplicit: Boolean = false,
) = SongItem(
    id = id,
    title = title,
    thumbnail = null,
    artists = emptyList(),
    album = null,
    duration = durationSeconds,
    isExplicit = isExplicit,
)

internal fun parsePlaybackClientBenchmarkSelection(raw: String): Set<String> =
    raw
        .split(',')
        .map(String::trim)
        .filterTo(linkedSetOf()) { PlaybackClientCatalog.find(it) != null }

internal fun serializePlaybackClientBenchmarkSelection(selection: Set<String>): String =
    PlaybackClientCatalog.options
        .asSequence()
        .map { it.id }
        .filter(selection::contains)
        .joinToString(",")

internal fun playbackClientBenchmarkCaseCount(selectedClientIds: Set<String>): Int =
    selectedClientIds.count { PlaybackClientCatalog.find(it) != null } * playbackClientBenchmarkProbes.size

internal fun playbackClientBenchmarkNotTestedCaseCount(
    totalCases: Int,
    completedCases: Int,
): Int = (totalCases - completedCases).coerceAtLeast(0)

internal fun playbackClientBenchmarkBackSeekTarget(positionMs: Long): Long =
    (positionMs - PLAYBACK_CLIENT_BENCHMARK_BACK_SEEK_MS).coerceAtLeast(0L)

internal fun playbackClientBenchmarkForwardSeekTarget(
    positionMs: Long,
    durationMs: Long,
): Long =
    (positionMs + PLAYBACK_CLIENT_BENCHMARK_FORWARD_SEEK_MS)
        .coerceAtMost((durationMs - PLAYBACK_CLIENT_BENCHMARK_END_SAFETY_MS).coerceAtLeast(0L))

internal const val PLAYBACK_CLIENT_BENCHMARK_END_SAFETY_MS = 2_000L
