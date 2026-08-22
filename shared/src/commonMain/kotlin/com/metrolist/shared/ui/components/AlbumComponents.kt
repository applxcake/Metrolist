package com.metrolist.shared.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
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
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons

@Composable
fun AlbumHeader(
    album: AlbumItem,
    songs: List<SongItem>,
    isWide: Boolean,
    onArtistClick: (String) -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onFavorite: () -> Unit,
    isFavorite: Boolean,
    playLabel: String = "Play",
    shuffleLabel: String = "Shuffle",
) {
    if (isWide) {
        AlbumHeaderWide(
            album = album,
            songs = songs,
            onArtistClick = onArtistClick,
            onPlayAll = onPlayAll,
            onShuffle = onShuffle,
            onFavorite = onFavorite,
            isFavorite = isFavorite,
            playLabel = playLabel,
            shuffleLabel = shuffleLabel,
        )
    } else {
        AlbumHeaderCompact(
            album = album,
            songs = songs,
            onArtistClick = onArtistClick,
            onPlayAll = onPlayAll,
            onShuffle = onShuffle,
            onFavorite = onFavorite,
            isFavorite = isFavorite,
            playLabel = playLabel,
            shuffleLabel = shuffleLabel,
        )
    }
}

@Composable
private fun AlbumHeaderCompact(
    album: AlbumItem,
    songs: List<SongItem>,
    onArtistClick: (String) -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onFavorite: () -> Unit,
    isFavorite: Boolean,
    playLabel: String,
    shuffleLabel: String,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AsyncImage(
            url = album.thumbnail ?: "",
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(22.dp)),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        )

        Spacer(Modifier.height(24.dp))

        Text(
            text = album.title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )

        Text(
            text = album.artists.joinToString(", ") { it.name },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier =
                Modifier.clickable {
                    album.artists
                        .firstOrNull()
                        ?.id
                        ?.let(onArtistClick)
                },
        )

        val metadata =
            buildString {
                album.year?.let { append("$it • ") }
                append("${songs.size} songs")
                val totalDuration = songs.sumOf { it.duration ?: 0L }
                if (totalDuration > 0) {
                    append(" • ${totalDuration / 60}m")
                }
            }

        Text(
            text = metadata,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(24.dp))

        AlbumActions(
            onPlayAll = onPlayAll,
            onShuffle = onShuffle,
            onFavorite = onFavorite,
            isFavorite = isFavorite,
            playLabel = playLabel,
            shuffleLabel = shuffleLabel,
        )
    }
}

@Composable
private fun AlbumHeaderWide(
    album: AlbumItem,
    songs: List<SongItem>,
    onArtistClick: (String) -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onFavorite: () -> Unit,
    isFavorite: Boolean,
    playLabel: String,
    shuffleLabel: String,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start,
    ) {
        AsyncImage(
            url = album.thumbnail ?: "",
            modifier = Modifier.size(350.dp).clip(RoundedCornerShape(12.dp)),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        )

        Spacer(Modifier.height(24.dp))

        Text(
            text = album.title,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )

        Text(
            text = album.artists.joinToString(", ") { it.name },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier.clickable {
                    album.artists
                        .firstOrNull()
                        ?.id
                        ?.let(onArtistClick)
                },
        )

        val metadata =
            buildString {
                album.year?.let { append("$it • ") }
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

        Spacer(Modifier.height(24.dp))

        AlbumActions(
            onPlayAll = onPlayAll,
            onShuffle = onShuffle,
            onFavorite = onFavorite,
            isFavorite = isFavorite,
            playLabel = playLabel,
            shuffleLabel = shuffleLabel,
        )
    }
}

@Composable
private fun AlbumActions(
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onFavorite: () -> Unit,
    isFavorite: Boolean,
    playLabel: String,
    shuffleLabel: String,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = onPlayAll,
            modifier = Modifier.height(48.dp),
            contentPadding = PaddingValues(horizontal = 24.dp),
        ) {
            Icon(MetrolistIcons.Rounded.PlayArrow, null)
            Spacer(Modifier.width(8.dp))
            Text(playLabel)
        }

        FilledTonalButton(
            onClick = onShuffle,
            modifier = Modifier.height(48.dp),
            contentPadding = PaddingValues(horizontal = 24.dp),
        ) {
            Icon(MetrolistIcons.Default.Shuffle, null)
            Spacer(Modifier.width(8.dp))
            Text(shuffleLabel)
        }

        FilledTonalIconButton(
            onClick = onFavorite,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                if (isFavorite) MetrolistIcons.Filled.Favorite else MetrolistIcons.Default.FavoriteBorder,
                null,
            )
        }
    }
}

@Composable
fun OtherVersionItem(
    album: AlbumItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .width(140.dp)
                .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AsyncImage(
            url = album.thumbnail ?: "",
            modifier = Modifier.size(140.dp).clip(RoundedCornerShape(8.dp)),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = album.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )

        Text(
            text = album.year ?: "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
