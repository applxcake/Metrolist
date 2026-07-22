/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.data.PlayHistoryRepository
import com.metrolist.android.data.SongListeningStats
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.utils.formatFileSize
import com.metrolist.android.ui.utils.numberFormatter
import com.metrolist.android.utils.makeTimeString
import com.metrolist.shared.api.SongPlayerInformation
import com.metrolist.shared.api.SongVoteInformation
import com.metrolist.shared.api.SongWatchInformation
import com.metrolist.shared.db.daos.DatabaseDao
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.youtube.playback.PlaybackResource
import org.koin.compose.koinInject
import java.text.DecimalFormat
import java.util.Locale
import kotlin.math.roundToInt

@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongDetailsSheet(
    song: SongItem?,
    playbackResource: PlaybackResource? = null,
    volume: Float? = null,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    AdaptiveModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        if (song == null) {
            Text(
                text = stringResource(R.string.no_song_selected),
                modifier = Modifier.padding(24.dp),
                style = MaterialTheme.typography.bodyLarge,
            )
            return@AdaptiveModalBottomSheet
        }

        val runtimeResource = playbackResource?.takeIf { it.videoId == song.id }
        val historyRepository: PlayHistoryRepository = koinInject()
        val databaseDao: DatabaseDao = koinInject()
        val localSong by databaseDao.song(song.id).collectAsState(initial = null)
        var listeningStats by remember(song.id) { mutableStateOf(SongListeningStats(0, 0L)) }
        var playerInformation by remember(song.id) { mutableStateOf<SongPlayerInformation?>(null) }
        var watchInformation by remember(song.id) { mutableStateOf<SongWatchInformation?>(null) }
        var voteInformation by remember(song.id) { mutableStateOf<SongVoteInformation?>(null) }
        var playerInformationLoading by remember(song.id) { mutableStateOf(true) }
        var watchInformationLoading by remember(song.id) { mutableStateOf(true) }
        var voteInformationLoading by remember(song.id) { mutableStateOf(true) }

        LaunchedEffect(song.id) {
            listeningStats = historyRepository.getSongListeningStats(song.id)
        }

        LaunchedEffect(song.id) {
            playerInformationLoading = true
            playerInformation = GlobalYouTubeRepository.instance.getSongPlayerInformation(song.id)
            playerInformationLoading = false
        }

        LaunchedEffect(song.id) {
            watchInformationLoading = true
            watchInformation = GlobalYouTubeRepository.instance.getSongWatchInformation(song.id)
            watchInformationLoading = false
        }

        LaunchedEffect(song.id) {
            voteInformationLoading = true
            voteInformation = GlobalYouTubeRepository.instance.getSongVoteInformation(song.id)
            voteInformationLoading = false
        }

        val storedSong = localSong?.song
        val storedFormat = localSong?.format
        val title = storedSong?.title ?: song.title
        val artistText =
            localSong
                ?.orderedArtists
                ?.joinToString(", ") { it.name }
                ?.takeIf { it.isNotBlank() }
                ?: song.artists.joinToString(", ") { it.name }.ifBlank { stringResource(R.string.unknown) }
        val albumText = storedSong?.albumName ?: localSong?.album?.title ?: song.album?.name
        val duration = storedSong?.duration?.takeIf { it >= 0 }?.toLong() ?: song.duration
        val durationText = makeTimeString(duration).takeIf { it.isNotBlank() }
        val thumbnail = storedSong?.thumbnailUrl ?: song.thumbnail
        val isExplicit = storedSong?.explicit ?: song.isExplicit
        val fileSize = runtimeResource?.contentLengthBytes ?: storedFormat?.contentLength?.takeIf { it > 0L }
        val loudnessDb = runtimeResource?.loudnessDb ?: storedFormat?.loudnessDb
        val details =
            buildList {
                add(stringResource(R.string.song_title_short) to title)
                add(stringResource(R.string.song_artist_short) to artistText)
                albumText?.takeIf { it.isNotBlank() }?.let { add(stringResource(R.string.media_type_album) to it) }
                durationText?.let { add(stringResource(R.string.duration) to it) }
                add(stringResource(R.string.media_id) to song.id)
                add(stringResource(R.string.explicit) to stringResource(if (isExplicit) R.string.yes else R.string.no))
                runtimeResource?.let { add(stringResource(R.string.source) to streamSource(it)) }
                runtimeResource?.clientName?.takeIf { it.isNotBlank() && it != "unknown" }?.let {
                    add(
                        stringResource(R.string.client) to it,
                    )
                }
                runtimeResource?.profileId?.takeIf { it.isNotBlank() && it != "unknown" }?.let {
                    add(
                        stringResource(R.string.profile) to it,
                    )
                }
                (runtimeResource?.itag ?: storedFormat?.itag)?.let { add(stringResource(R.string.itag) to it.toString()) }
                (runtimeResource?.mimeType ?: storedFormat?.mimeType)?.takeIf { it.isNotBlank() }?.let {
                    add(stringResource(R.string.mime_type) to it)
                }
                (runtimeResource?.codecs ?: storedFormat?.codecs)?.takeIf { it.isNotBlank() }?.let {
                    add(stringResource(R.string.codecs) to it)
                }
                (runtimeResource?.bitrate ?: storedFormat?.bitrate)?.takeIf { it > 0 }?.let {
                    add(stringResource(R.string.bitrate) to "${it / 1000} Kbps")
                }
                (runtimeResource?.sampleRate ?: storedFormat?.sampleRate)?.takeIf { it > 0 }?.let {
                    add(stringResource(R.string.sample_rate) to "$it Hz")
                }
                loudnessDb?.let { add(stringResource(R.string.loudness) to String.format(Locale.US, "%.6f dB", it)) }
                if (runtimeResource != null && volume != null) {
                    add(stringResource(R.string.volume) to "${(volume * 100).roundToInt().coerceIn(0, 100)}%")
                }
                fileSize?.let { add(stringResource(R.string.file_size) to formatFileSize(it)) }
            }
        val information =
            run {
                val displayArtist =
                    artistText.takeUnless { it == stringResource(R.string.unknown) }
                        ?: watchInformation?.artist
                        ?: playerInformation?.artist
                val views = watchInformation?.viewCount ?: playerInformation?.viewCount ?: voteInformation?.viewCount
                val likes = watchInformation?.likeCount ?: voteInformation?.likeCount
                buildList {
                    add(stringResource(R.string.subscribers) to detailValue(watchInformation?.subscriberCount, watchInformationLoading))
                    add(
                        stringResource(R.string.views) to
                            detailCount(views, playerInformationLoading || watchInformationLoading || voteInformationLoading),
                    )
                    add(stringResource(R.string.likes) to detailCount(likes, watchInformationLoading || voteInformationLoading))
                    add(stringResource(R.string.dislikes) to detailCount(voteInformation?.dislikeCount, voteInformationLoading))
                    add(
                        stringResource(R.string.song_artist_short) to
                            detailValue(displayArtist, playerInformationLoading || watchInformationLoading),
                    )
                    add(stringResource(R.string.description) to detailValue(watchInformation?.description, watchInformationLoading))
                }
            }

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = 16.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
                ),
        ) {
            item {
                SongDetailsHeader(
                    title = title,
                    subtitle = artistText,
                    thumbnail = thumbnail,
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
            }

            item {
                SongDetailsSection(
                    title = stringResource(R.string.statistics),
                    rows =
                        listOf(
                            stringResource(R.string.total_listening) to
                                pluralStringResource(
                                    R.plurals.listening_times,
                                    listeningStats.totalListening,
                                    numberFormatter(listeningStats.totalListening),
                                ),
                            stringResource(R.string.total_time_listening) to formatLongDuration(listeningStats.totalTimeMs),
                        ),
                )
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                SongDetailsSection(
                    title = stringResource(R.string.details),
                    rows = details,
                )
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                SongDetailsSection(
                    title = stringResource(R.string.information),
                    rows = information,
                )
            }
        }
    }
}

@Composable
private fun SongDetailsHeader(
    title: String,
    subtitle: String,
    thumbnail: String?,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            if (thumbnail != null) {
                AsyncImage(
                    url = thumbnail,
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.Crop,
                )
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee(),
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee(),
            )
        }
    }
}

@Composable
private fun SongDetailsSection(
    title: String,
    rows: List<Pair<String, String>>,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(14.dp))
            rows.forEachIndexed { index, (label, value) ->
                if (index > 0) Spacer(modifier = Modifier.height(12.dp))
                SongDetailsRow(label = label, value = value)
            }
        }
    }
}

@Composable
private fun SongDetailsRow(
    label: String,
    value: String,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun detailValue(
    value: String?,
    loading: Boolean,
): String =
    when {
        !value.isNullOrBlank() -> value
        loading -> stringResource(R.string.loading)
        else -> stringResource(R.string.unavailable)
    }

@Composable
private fun detailCount(
    value: Long?,
    loading: Boolean,
): String = detailValue(value?.let(::formatDetailCount), loading)

private fun formatDetailCount(value: Long): String =
    DecimalFormat("#,###")
        .format(value)
        .replace(",", " ")

@Composable
private fun streamSource(resource: PlaybackResource): String =
    when {
        resource.profileId == "cached-audio" -> stringResource(R.string.cached_audio)
        resource.url.startsWith("file:") -> stringResource(R.string.local_file)
        else -> stringResource(R.string.youtube_music)
    }

@Composable
private fun formatLongDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return buildList {
        if (hours > 0L) add(pluralStringResource(R.plurals.hours, hours.toInt(), hours))
        if (minutes > 0L) add(pluralStringResource(R.plurals.minutes_short, minutes.toInt(), minutes))
        if (seconds > 0L || isEmpty()) add(pluralStringResource(R.plurals.seconds_short, seconds.toInt(), seconds))
    }.joinToString(" ")
}
