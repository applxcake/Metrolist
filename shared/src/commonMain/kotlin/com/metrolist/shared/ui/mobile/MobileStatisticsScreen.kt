@file:Suppress("FunctionName")

package com.metrolist.shared.ui.mobile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import com.metrolist.shared.db.HistoryStatisticsSnapshot
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.historyChanges
import com.metrolist.shared.db.mobileHistoryStatisticsSnapshot
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.listening_times
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.statistics_load_failed
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.screens.StatisticsItem
import com.metrolist.shared.ui.screens.StatisticsPeriod
import com.metrolist.shared.ui.screens.StatisticsScreen
import com.metrolist.shared.ui.screens.StatisticsUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

@Composable
internal fun MobileStatisticsScreen(
    database: MusicDatabase,
    playbackController: PlaybackController,
    onBack: () -> Unit,
    onExport: suspend (ImageBitmap) -> Boolean,
    onSongMenu: (SongItem) -> Unit,
    onBrowse: (MobileBrowseDestination) -> Unit,
    onAlbumClick: (String, String) -> Unit = { id, title -> onBrowse(MobileBrowseDestination(id, null, title)) },
    onArtistClick: (String, String) -> Unit = { id, name -> onBrowse(MobileBrowseDestination(id, null, name)) },
    modifier: Modifier = Modifier,
) {
    var period by remember { mutableStateOf(StatisticsPeriod.WEEK) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var snapshot by remember(database) { mutableStateOf<HistoryStatisticsSnapshot?>(null) }
    var isLoading by remember(database) { mutableStateOf(true) }
    var loadFailed by remember(database) { mutableStateOf(false) }
    LaunchedEffect(database, period, refreshKey) {
        database.historyChanges().collectLatest {
            isLoading = true
            loadFailed = false
            try {
                snapshot = database.loadMobileStatistics(period)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                loadFailed = true
            } finally {
                isLoading = false
            }
        }
    }
    val topSongs = snapshot?.songs.orEmpty().take(100)
    val topArtists = snapshot?.artists.orEmpty().take(100)
    val topAlbums = snapshot?.albums.orEmpty()

    StatisticsScreen(
        exportLabel = stringResource(Res.string.share),
        onExport = onExport,
        state =
            StatisticsUiState(
                period = period,
                isLoading = isLoading,
                hasLoaded = snapshot != null,
                errorMessage = if (loadFailed) stringResource(Res.string.statistics_load_failed) else null,
                totalTracks = snapshot?.totals?.playCount ?: 0,
                totalTimeMs = snapshot?.totals?.playTimeMs ?: 0L,
                artistCount = snapshot?.artists?.size ?: 0,
                albumCount = topAlbums.size,
                dailyStats = snapshot?.daily.orEmpty().associate { it.bucket to it.playCount },
                hourlyStats = snapshot?.hourly.orEmpty().associate { it.bucket.toInt() to it.playCount },
                tracks =
                    topSongs.mapIndexed { index, song ->
                        val count = song.playCount
                        StatisticsItem(
                            id = "track:${song.songId}",
                            title = "${index + 1}. ${song.title}",
                            subtitle = pluralStringResource(Res.plurals.listening_times, count, count),
                            thumbnailUrl = song.thumbnailUrl,
                        )
                    },
                albums =
                    topAlbums.mapIndexed { index, album ->
                        val count = album.playCount
                        StatisticsItem(
                            id = "album:$index",
                            isClickable = album.id != null,
                            title = "${index + 1}. ${album.name}",
                            subtitle = "${album.artists} ·\u00a0${pluralStringResource(
                                Res.plurals.listening_times,
                                count,
                                count,
                            )}",
                            thumbnailUrl = album.thumbnailUrl,
                        )
                    },
                artists =
                    topArtists.mapIndexed { index, artist ->
                        val count = artist.playCount
                        StatisticsItem(
                            id = "artist:$index",
                            isClickable = artist.id != null,
                            title = "${index + 1}. ${artist.name}",
                            subtitle = pluralStringResource(Res.plurals.listening_times, count, count),
                            thumbnailUrl = artist.thumbnailUrl,
                            circularArtwork = true,
                        )
                    },
            ),
        onPeriodSelected = {
            if (period != it) {
                isLoading = true
                period = it
            }
        },
        onRefresh = { refreshKey++ },
        onItemClick = { item ->
            when {
                item.id.startsWith("track:") -> {
                    snapshot?.songItems?.firstOrNull { it.id == item.id.removePrefix("track:") }?.let(playbackController::play)
                }

                item.id.startsWith("album:") -> {
                    topAlbums.getOrNull(item.id.removePrefix("album:").toInt())?.let { album ->
                        album.id?.let { onAlbumClick(it, album.name) }
                    }
                }

                item.id.startsWith("artist:") -> {
                    topArtists.getOrNull(item.id.removePrefix("artist:").toInt())?.let { artist ->
                        artist.id?.let { onArtistClick(it, artist.name) }
                    }
                }
            }
        },
        onSongMenu = { item ->
            snapshot
                ?.songItems
                ?.firstOrNull { it.id == item.id.removePrefix("track:") }
                ?.let(onSongMenu)
        },
        onPlayItem = { item ->
            val id = item.id.removePrefix("track:")
            snapshot
                ?.songItems
                ?.firstOrNull { it.id == id }
                ?.let(playbackController::play)
        },
        onNavigateBack = onBack,
        modifier = modifier,
    )
}

internal suspend fun MusicDatabase.loadMobileStatistics(
    period: StatisticsPeriod,
    clock: Clock = Clock.System,
): HistoryStatisticsSnapshot {
    val range = period.epochRange(clock)
    return mobileHistoryStatisticsSnapshot(range.first + 1, range.second)
}

private fun StatisticsPeriod.epochRange(clock: Clock): Pair<Long, Long> {
    val now = clock.now()
    val zone = TimeZone.currentSystemDefault()
    val start =
        when (this) {
            StatisticsPeriod.WEEK -> now.minus(1, DateTimeUnit.WEEK, zone)
            StatisticsPeriod.MONTH -> now.minus(1, DateTimeUnit.MONTH, zone)
            StatisticsPeriod.THREE_MONTHS -> now.minus(3, DateTimeUnit.MONTH, zone)
            StatisticsPeriod.SIX_MONTHS -> now.minus(6, DateTimeUnit.MONTH, zone)
            StatisticsPeriod.YEAR -> now.minus(1, DateTimeUnit.YEAR, zone)
            StatisticsPeriod.ALL -> null
        }
    return (start?.toEpochMilliseconds() ?: 0L) to now.toEpochMilliseconds()
}
