package com.metrolist.shared.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons

@Composable
fun PlaylistHeader(
    playlist: PlaylistItem?,
    songs: List<SongItem>,
    isWide: Boolean,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    playLabel: String = "Play",
    shuffleLabel: String = "Shuffle",
) {
    if (isWide) {
        PlaylistHeaderWide(
            playlist = playlist,
            songs = songs,
            onPlayAll = onPlayAll,
            onShuffle = onShuffle,
            playLabel = playLabel,
            shuffleLabel = shuffleLabel,
        )
    } else {
        PlaylistHeaderCompact(
            playlist = playlist,
            songs = songs,
            onPlayAll = onPlayAll,
            onShuffle = onShuffle,
            playLabel = playLabel,
            shuffleLabel = shuffleLabel,
        )
    }
}

@Composable
private fun PlaylistHeaderCompact(
    playlist: PlaylistItem?,
    songs: List<SongItem>,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    playLabel: String,
    shuffleLabel: String,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 16.dp, bottom = 8.dp),
    ) {
        Text(
            text = playlist?.title ?: "",
            style = MaterialTheme.typography.headlineMedium.copy(lineHeight = 32.sp),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(24.dp))

        PlaylistActions(
            onPlayAll = onPlayAll,
            onShuffle = onShuffle,
            playLabel = playLabel,
            shuffleLabel = shuffleLabel,
        )
    }
}

@Composable
private fun PlaylistHeaderWide(
    playlist: PlaylistItem?,
    songs: List<SongItem>,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    playLabel: String,
    shuffleLabel: String,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start,
    ) {
        AsyncImage(
            url = playlist?.thumbnail ?: "",
            modifier = Modifier.size(350.dp).clip(RoundedCornerShape(12.dp)),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        )

        Spacer(Modifier.height(24.dp))

        Text(
            text = playlist?.title ?: "",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )

        playlist?.author?.let { author ->
            Text(
                text = author,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }

        val metadata =
            buildString {
                append("${songs.size} songs")
                val totalDuration = songs.sumOf { it.duration ?: 0L }
                if (totalDuration > 0) {
                    append(" • ${totalDuration / 60}m")
                }
            }

        Text(
            text = metadata,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(32.dp))

        PlaylistActions(
            onPlayAll = onPlayAll,
            onShuffle = onShuffle,
            playLabel = playLabel,
            shuffleLabel = shuffleLabel,
        )
    }
}

@Composable
private fun PlaylistActions(
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    playLabel: String,
    shuffleLabel: String,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = onPlayAll,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            shape = RoundedCornerShape(100.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
        ) {
            Icon(MetrolistIcons.Rounded.PlayArrow, null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                playLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        FilledTonalButton(
            onClick = onShuffle,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            shape = RoundedCornerShape(100.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                ),
        ) {
            Icon(MetrolistIcons.Default.Shuffle, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                shuffleLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
