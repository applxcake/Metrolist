/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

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
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.albums
import com.metrolist.shared.generated.resources.artists
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.listening_times
import com.metrolist.shared.generated.resources.n_album
import com.metrolist.shared.generated.resources.n_artist
import com.metrolist.shared.generated.resources.n_month
import com.metrolist.shared.generated.resources.n_week
import com.metrolist.shared.generated.resources.n_year
import com.metrolist.shared.generated.resources.statistics
import com.metrolist.shared.generated.resources.statistics_activity
import com.metrolist.shared.generated.resources.statistics_detailed
import com.metrolist.shared.generated.resources.statistics_duration_hours_minutes
import com.metrolist.shared.generated.resources.statistics_duration_minutes
import com.metrolist.shared.generated.resources.statistics_hour_eleven_pm
import com.metrolist.shared.generated.resources.statistics_hour_midnight
import com.metrolist.shared.generated.resources.statistics_hour_noon
import com.metrolist.shared.generated.resources.statistics_lifetime
import com.metrolist.shared.generated.resources.statistics_listening_habits
import com.metrolist.shared.generated.resources.statistics_no_data
import com.metrolist.shared.generated.resources.statistics_overview
import com.metrolist.shared.generated.resources.statistics_period_summary
import com.metrolist.shared.generated.resources.statistics_refresh
import com.metrolist.shared.generated.resources.statistics_time
import com.metrolist.shared.generated.resources.statistics_tracks
import com.metrolist.shared.generated.resources.statistics_weekday_friday_short
import com.metrolist.shared.generated.resources.statistics_weekday_monday_short
import com.metrolist.shared.generated.resources.statistics_weekday_wednesday_short
import com.metrolist.shared.generated.resources.tracks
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
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import java.time.ZonedDateTime

@Composable
fun StatsScreen() {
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
    val statisticsText = desktopStatisticsText()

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
        text = statisticsText,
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
                            subtitle = pluralStringResource(Res.plurals.listening_times, item.playCount, item.playCount),
                            thumbnailUrl = item.thumbnailUrl,
                        )
                    },
                albums =
                    topAlbums.mapIndexed { index, item ->
                        StatisticsItem(
                            id = "album:$index:${item.name}",
                            title = "${index + 1}. ${item.name}",
                            subtitle = "${item.artists} · ${pluralStringResource(
                                Res.plurals.listening_times,
                                item.playCount,
                                item.playCount,
                            )}",
                            thumbnailUrl = item.thumbnailUrl,
                        )
                    },
                artists =
                    topArtists.mapIndexed { index, item ->
                        StatisticsItem(
                            id = "artist:$index:${item.name}",
                            title = "${index + 1}. ${item.name}",
                            subtitle = pluralStringResource(Res.plurals.listening_times, item.playCount, item.playCount),
                            thumbnailUrl = artistThumbnails[item.name],
                            circularArtwork = true,
                        )
                    },
                isLoading = isLoading,
            ),
        onPeriodSelected = { period = it },
        onRefresh = { refreshKey++ },
        showHeader = false,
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

@Composable
private fun desktopStatisticsText(): StatisticsScreenText {
    val durationHoursMinutesTemplate = stringResource(Res.string.statistics_duration_hours_minutes)
    val durationMinutesTemplate = stringResource(Res.string.statistics_duration_minutes)
    val periodSummaryTemplate = stringResource(Res.string.statistics_period_summary)
    val oneTrack = pluralStringResource(Res.plurals.statistics_tracks, 1, 1)
    val otherTrackTemplate = pluralStringResource(Res.plurals.statistics_tracks, 2, "%1\$d")
    val oneAlbum = pluralStringResource(Res.plurals.n_album, 1, 1)
    val otherAlbumTemplate = pluralStringResource(Res.plurals.n_album, 2, "%1\$d")
    val oneArtist = pluralStringResource(Res.plurals.n_artist, 1, 1)
    val otherArtistTemplate = pluralStringResource(Res.plurals.n_artist, 2, "%1\$d")

    return StatisticsScreenText(
        title = stringResource(Res.string.statistics),
        back = stringResource(Res.string.back),
        refresh = stringResource(Res.string.statistics_refresh),
        overview = stringResource(Res.string.statistics_overview),
        detailed = stringResource(Res.string.statistics_detailed),
        activity = stringResource(Res.string.statistics_activity),
        listeningHabits = stringResource(Res.string.statistics_listening_habits),
        tracks = stringResource(Res.string.tracks),
        time = stringResource(Res.string.statistics_time),
        artists = stringResource(Res.string.artists),
        albums = stringResource(Res.string.albums),
        noData = stringResource(Res.string.statistics_no_data),
        periodLabels =
            mapOf(
                StatisticsPeriod.WEEK to pluralStringResource(Res.plurals.n_week, 1, 1),
                StatisticsPeriod.MONTH to pluralStringResource(Res.plurals.n_month, 1, 1),
                StatisticsPeriod.THREE_MONTHS to pluralStringResource(Res.plurals.n_month, 3, 3),
                StatisticsPeriod.SIX_MONTHS to pluralStringResource(Res.plurals.n_month, 6, 6),
                StatisticsPeriod.YEAR to pluralStringResource(Res.plurals.n_year, 1, 1),
                StatisticsPeriod.ALL to stringResource(Res.string.statistics_lifetime),
            ),
        mondayShort = stringResource(Res.string.statistics_weekday_monday_short),
        wednesdayShort = stringResource(Res.string.statistics_weekday_wednesday_short),
        fridayShort = stringResource(Res.string.statistics_weekday_friday_short),
        midnight = stringResource(Res.string.statistics_hour_midnight),
        noon = stringResource(Res.string.statistics_hour_noon),
        elevenPm = stringResource(Res.string.statistics_hour_eleven_pm),
        formatDuration = { milliseconds ->
            val hours = milliseconds / 3_600_000
            val minutes = (milliseconds % 3_600_000) / 60_000
            if (hours > 0) {
                String.format(durationHoursMinutesTemplate, hours, minutes)
            } else {
                String.format(durationMinutesTemplate, minutes)
            }
        },
        formatTrackCount = { count ->
            if (count == 1) oneTrack else String.format(otherTrackTemplate, count)
        },
        formatAlbumCount = { count ->
            if (count == 1) oneAlbum else String.format(otherAlbumTemplate, count)
        },
        formatArtistCount = { count ->
            if (count == 1) oneArtist else String.format(otherArtistTemplate, count)
        },
        formatPeriodSummary = { period, tracks, duration ->
            String.format(periodSummaryTemplate, period, tracks, duration)
        },
    )
}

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
