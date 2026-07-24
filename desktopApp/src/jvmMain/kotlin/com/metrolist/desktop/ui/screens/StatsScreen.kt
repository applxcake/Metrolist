/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.utils.AlbumStat
import com.metrolist.desktop.utils.ArtistStat
import com.metrolist.desktop.utils.HistoryRepository
import com.metrolist.desktop.utils.HistoryStat
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.screens.StatisticsItem
import com.metrolist.shared.ui.screens.StatisticsPeriod
import com.metrolist.shared.ui.screens.StatisticsScreen
import com.metrolist.shared.ui.screens.StatisticsScreenText
import com.metrolist.shared.ui.screens.StatisticsUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime

@Suppress("UNUSED_PARAMETER")
@Composable
fun StatsScreen(colorScheme: ColorScheme) {
    var period by remember { mutableStateOf(StatisticsPeriod.WEEK) }
    var refreshKey by remember { mutableStateOf(0) }
    var topSongs by remember { mutableStateOf<List<HistoryStat>>(emptyList()) }
    var topArtists by remember { mutableStateOf<List<ArtistStat>>(emptyList()) }
    var topAlbums by remember { mutableStateOf<List<AlbumStat>>(emptyList()) }
    var totalScrobbles by remember { mutableStateOf(0) }
    var totalTimeMs by remember { mutableStateOf(0L) }
    var dailyStats by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var hourlyStats by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(true) }
    val artistThumbnails = remember { mutableStateMapOf<String, String?>() }

    LaunchedEffect(period, refreshKey) {
        isLoading = true
        val (sinceMs, untilMs) = period.range()
        val songs = withContext(Dispatchers.IO) { HistoryRepository.getMostPlayed(500, sinceMs, untilMs) }
        val artists = withContext(Dispatchers.IO) { HistoryRepository.getArtistStats(500, sinceMs, untilMs) }
        val albums = withContext(Dispatchers.IO) { HistoryRepository.getAlbumStats(500, sinceMs, untilMs) }
        val events = withContext(Dispatchers.IO) { HistoryRepository.getRecentHistorySince(sinceMs, untilMs, 10_000) }
        topSongs = songs
        topArtists = artists
        topAlbums = albums
        totalScrobbles = events.size
        totalTimeMs = events.sumOf { (it.duration ?: 0L) * 1000L }
        dailyStats = withContext(Dispatchers.IO) { HistoryRepository.getScrobblesPerDay(sinceMs, untilMs) }
        hourlyStats = withContext(Dispatchers.IO) { HistoryRepository.getScrobblesPerHour(sinceMs, untilMs) }
        isLoading = false
    }

    LaunchedEffect(topArtists) {
        coroutineScope {
            topArtists
                .take(12)
                .filterNot { artistThumbnails.containsKey(it.name) }
                .map { artist ->
                    async {
                        val thumbnail =
                            runCatching {
                                val results =
                                    GlobalYouTubeRepository.instance
                                        .search(artist.name)
                                        .filterIsInstance<ArtistItem>()
                                (
                                    results.firstOrNull { it.title.equals(artist.name, ignoreCase = true) }
                                        ?: results.firstOrNull()
                                )?.thumbnail
                            }.getOrNull()
                        artist.name to thumbnail
                    }
                }.awaitAll()
                .forEach { (name, thumbnail) -> artistThumbnails[name] = thumbnail }
        }
    }

    StatisticsScreen(
        text = desktopStatisticsText,
        state =
            StatisticsUiState(
                period = period,
                totalTracks = totalScrobbles,
                totalTimeMs = totalTimeMs,
                artistCount = topArtists.size,
                albumCount = topAlbums.size,
                dailyStats = dailyStats,
                hourlyStats = hourlyStats,
                tracks =
                    topSongs.mapIndexed { index, item ->
                        StatisticsItem(
                            id = "track:${item.songId}",
                            title = "${index + 1}. ${item.title}",
                            subtitle = "${item.playCount} times",
                            thumbnailUrl = item.thumbnailUrl,
                        )
                    },
                albums =
                    topAlbums.mapIndexed { index, item ->
                        StatisticsItem(
                            id = "album:$index:${item.name}",
                            title = "${index + 1}. ${item.name}",
                            subtitle = "${item.artists} · ${item.playCount} times",
                            thumbnailUrl = item.thumbnailUrl,
                        )
                    },
                artists =
                    topArtists.mapIndexed { index, item ->
                        StatisticsItem(
                            id = "artist:$index:${item.name}",
                            title = "${index + 1}. ${item.name}",
                            subtitle = "${item.playCount} times",
                            thumbnailUrl = artistThumbnails[item.name],
                            circularArtwork = true,
                        )
                    },
                isLoading = isLoading,
            ),
        onPeriodSelected = { period = it },
        onRefresh = { refreshKey++ },
        onItemClick = { item ->
            when {
                item.id.startsWith("track:") -> {
                    item.id.removePrefix("track:").let(PlayerState::playFromId)
                }

                item.id.startsWith("album:") -> {
                    val rawInfo = item.id.removePrefix("album:")
                    val albumName = rawInfo.substringAfter(':')
                    val artistName =
                        item.subtitle
                            .substringBefore(" ·")
                            .substringBefore(" •")
                            .trim()
                    val query = if (artistName.isNotBlank()) "$albumName $artistName" else albumName
                    AppState.scope.launch {
                        val foundId =
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    GlobalYouTubeRepository.instance
                                        .search(query)
                                        .filterIsInstance<AlbumItem>()
                                        .firstOrNull()
                                        ?.id
                                }.getOrNull()
                            }
                        if (foundId != null) {
                            PlaylistAlbumState.fetchAlbumData(foundId)
                        }
                    }
                }

                item.id.startsWith("artist:") -> {
                    val artistName = item.id.substringAfterLast(':')
                    AppState.scope.launch {
                        val foundId =
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    GlobalYouTubeRepository.instance
                                        .search(artistName)
                                        .filterIsInstance<ArtistItem>()
                                        .firstOrNull { it.title.equals(artistName, ignoreCase = true) }
                                        ?.id
                                        ?: GlobalYouTubeRepository.instance
                                            .search(
                                                artistName,
                                            ).filterIsInstance<ArtistItem>()
                                            .firstOrNull()
                                            ?.id
                                }.getOrNull()
                            }
                        if (foundId != null) {
                            ArtistState.fetchArtistData(foundId)
                        }
                    }
                }
            }
        },
    )
}

private val desktopStatisticsText =
    StatisticsScreenText(
        title = "Statistics",
        back = "Back",
        refresh = "Refresh statistics",
        overview = "Overview",
        detailed = "Detailed",
        activity = "Activity",
        listeningHabits = "Listening habits",
        tracks = "Tracks",
        time = "Time",
        artists = "Artists",
        albums = "Albums",
        noData = "No data",
        periodLabels =
            mapOf(
                StatisticsPeriod.WEEK to "1 week",
                StatisticsPeriod.MONTH to "1 month",
                StatisticsPeriod.THREE_MONTHS to "3 months",
                StatisticsPeriod.SIX_MONTHS to "6 months",
                StatisticsPeriod.YEAR to "1 year",
                StatisticsPeriod.ALL to "Lifetime",
            ),
        mondayShort = "Mon",
        wednesdayShort = "Wed",
        fridayShort = "Fri",
        midnight = "12 AM",
        noon = "12 PM",
        elevenPm = "11 PM",
        formatDuration = { milliseconds ->
            val hours = milliseconds / 3_600_000
            val minutes = (milliseconds % 3_600_000) / 60_000
            if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
        },
        formatTrackCount = { count -> "$count ${if (count == 1) "track" else "tracks"}" },
        formatAlbumCount = { count -> "$count ${if (count == 1) "album" else "albums"}" },
        formatArtistCount = { count -> "$count ${if (count == 1) "artist" else "artists"}" },
        formatPeriodSummary = { period, tracks, duration ->
            "In $period you listened through $tracks, $duration."
        },
    )

private fun StatisticsPeriod.range(): Pair<Long, Long> {
    val now = ZonedDateTime.now()
    val start =
        when (this) {
            StatisticsPeriod.WEEK -> now.minusWeeks(1)
            StatisticsPeriod.MONTH -> now.minusMonths(1)
            StatisticsPeriod.THREE_MONTHS -> now.minusMonths(3)
            StatisticsPeriod.SIX_MONTHS -> now.minusMonths(6)
            StatisticsPeriod.YEAR -> now.minusYears(1)
            StatisticsPeriod.ALL -> null
        }
    return (start?.toInstant()?.toEpochMilli() ?: 0L) to now.toInstant().toEpochMilli()
}
