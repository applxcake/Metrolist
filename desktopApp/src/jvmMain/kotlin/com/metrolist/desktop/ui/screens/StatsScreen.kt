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
import androidx.compose.ui.Modifier
import com.metrolist.desktop.history.AlbumStat
import com.metrolist.desktop.history.ArtistStat
import com.metrolist.desktop.history.HistoryRepository
import com.metrolist.desktop.history.HistoryStat
import com.metrolist.desktop.state.app.AppState
import com.metrolist.desktop.state.content.ArtistState
import com.metrolist.desktop.state.content.PlaylistAlbumState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.desktop.ui.components.SongContextMenu
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.listening_times
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.menu.cursorContextMenu
import com.metrolist.shared.ui.menu.rememberCursorContextMenuState
import com.metrolist.shared.ui.screens.StatisticsItem
import com.metrolist.shared.ui.screens.StatisticsPeriod
import com.metrolist.shared.ui.screens.StatisticsScreen
import com.metrolist.shared.ui.screens.StatisticsUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.pluralStringResource
import java.time.ZonedDateTime

@Composable
fun StatsScreen() {
    val songMenu = rememberCursorContextMenuState()
    var menuSong by remember { mutableStateOf<SongItem?>(null) }
    var period by remember { mutableStateOf(StatisticsPeriod.WEEK) }
    var refreshKey by remember { mutableStateOf(0) }
    var topSongs by remember { mutableStateOf<List<HistoryStat>>(emptyList()) }
    var topArtists by remember { mutableStateOf<List<ArtistStat>>(emptyList()) }
    var topAlbums by remember { mutableStateOf<List<AlbumStat>>(emptyList()) }
    var totalScrobbles by remember { mutableStateOf(0) }
    var artistCount by remember { mutableStateOf(0) }
    var albumCount by remember { mutableStateOf(0) }
    var totalTimeMs by remember { mutableStateOf(0L) }
    var dailyStats by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var hourlyStats by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(true) }
    val artistThumbnails = remember { mutableStateMapOf<String, String?>() }
    val artistIds = remember { mutableStateMapOf<String, String>() }

    LaunchedEffect(period, refreshKey) {
        isLoading = true
        val (sinceMs, untilMs) = period.range()
        val snapshot = withContext(Dispatchers.IO) { HistoryRepository.getStatisticsSnapshot(sinceMs, untilMs) }
        val songs =
            snapshot.songs.take(500).map {
                HistoryStat(it.songId, it.title, it.artists, it.album, it.thumbnailUrl, it.playCount, it.lastPlayedAt)
            }
        val artists = snapshot.artists.map { ArtistStat(it.name, it.playCount) }
        val albums = snapshot.albums.map { AlbumStat(it.name, it.artists, it.thumbnailUrl, it.playCount) }
        val totals = snapshot.totals
        topSongs = songs
        topArtists = artists.take(500)
        topAlbums = albums.take(500)
        artistCount = artists.size
        albumCount = albums.size
        totalScrobbles = totals.playCount
        totalTimeMs = totals.playTimeMs
        dailyStats = snapshot.daily.associate { it.bucket to it.playCount }
        hourlyStats = snapshot.hourly.associate { it.bucket.toInt() to it.playCount }
        isLoading = false
    }

    LaunchedEffect(topArtists, topSongs) {
        withContext(Dispatchers.IO) {
            topArtists
                .filter { artistThumbnails[it.name] == null }
                .take(50)
                .chunked(6)
                .forEach { chunk ->
                    chunk
                        .map { artist ->
                            async {
                                val (thumb, id) =
                                    runCatching {
                                        val filtered =
                                            GlobalYouTubeRepository.instance
                                                .searchFiltered(artist.name, SearchFilter.ARTIST)
                                                .items
                                                .filterIsInstance<ArtistItem>()
                                        val bestMatch =
                                            filtered.firstOrNull { it.title.equals(artist.name, ignoreCase = true) }
                                                ?: filtered.firstOrNull()
                                                ?: GlobalYouTubeRepository.instance
                                                    .search(artist.name)
                                                    .filterIsInstance<ArtistItem>()
                                                    .firstOrNull()
                                        val thumbUrl =
                                            bestMatch?.thumbnail
                                                ?: topSongs.firstOrNull { it.artists.contains(artist.name) }?.thumbnailUrl
                                        thumbUrl to bestMatch?.id
                                    }.getOrElse {
                                        val fallbackThumb = topSongs.firstOrNull { it.artists.contains(artist.name) }?.thumbnailUrl
                                        fallbackThumb to null
                                    }

                                if (thumb != null) {
                                    artistThumbnails[artist.name] = thumb
                                }
                                if (id != null) {
                                    artistIds[artist.name] = id
                                }
                            }
                        }.awaitAll()
                }
        }
    }

    menuSong?.let { song ->
        SongContextMenu(song = song, expanded = songMenu.expanded, offset = songMenu.offset, onDismiss = {
            songMenu.dismiss()
            menuSong =
                null
        })
    }
    StatisticsScreen(
        modifier = Modifier.cursorContextMenu(songMenu, openOnSecondaryClick = false),
        state =
            StatisticsUiState(
                period = period,
                totalTracks = totalScrobbles,
                totalTimeMs = totalTimeMs,
                artistCount = artistCount,
                albumCount = albumCount,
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
        onSongMenu = { item ->
            topSongs.firstOrNull { it.songId == item.id.removePrefix("track:") }?.let { stat ->
                menuSong =
                    SongItem(
                        id = stat.songId,
                        title = stat.title,
                        artists =
                            stat.artists.split(", ").map {
                                ArtistTiny(null, it)
                            },
                        thumbnail = stat.thumbnailUrl,
                        album = null,
                    )
                songMenu.open()
            }
        },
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
                    val cachedId = artistIds[artistName]
                    if (cachedId != null) {
                        ArtistState.fetchArtistData(cachedId)
                    } else {
                        AppState.scope.launch {
                            val foundId =
                                withContext(Dispatchers.IO) {
                                    runCatching {
                                        val filtered =
                                            GlobalYouTubeRepository.instance
                                                .searchFiltered(artistName, SearchFilter.ARTIST)
                                                .items
                                                .filterIsInstance<ArtistItem>()
                                        (
                                            filtered.firstOrNull { it.title.equals(artistName, ignoreCase = true) }
                                                ?: filtered.firstOrNull()
                                        )?.id
                                            ?: GlobalYouTubeRepository.instance
                                                .search(artistName)
                                                .filterIsInstance<ArtistItem>()
                                                .firstOrNull()
                                                ?.id
                                    }.getOrNull()
                                }
                            if (foundId != null) {
                                artistIds[artistName] = foundId
                                ArtistState.fetchArtistData(foundId)
                            }
                        }
                    }
                }
            }
        },
        onPlayItem = { item ->
            if (item.id.startsWith("track:")) {
                item.id.removePrefix("track:").let(PlayerState::playFromId)
            }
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
