package com.metrolist.shared.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons

@Composable
fun PlaylistHeader(
    playlist: PlaylistItem?,
    isWide: Boolean,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    playLabel: String,
    shuffleLabel: String,
    songCountLabel: String,
    fallbackIcon: ImageVector? = null,
    isMedium: Boolean = false,
    isFavorite: Boolean = false,
    onFavorite: (() -> Unit)? = null,
) {
    when {
        isWide -> {
            PlaylistHeaderWide(
                playlist = playlist,
                onPlayAll = onPlayAll,
                onShuffle = onShuffle,
                playLabel = playLabel,
                shuffleLabel = shuffleLabel,
                songCountLabel = songCountLabel,
                fallbackIcon = fallbackIcon,
                isFavorite = isFavorite,
                onFavorite = onFavorite,
            )
        }

        isMedium -> {
            PlaylistHeaderMedium(
                playlist = playlist,
                onPlayAll = onPlayAll,
                onShuffle = onShuffle,
                playLabel = playLabel,
                shuffleLabel = shuffleLabel,
                songCountLabel = songCountLabel,
                fallbackIcon = fallbackIcon,
                isFavorite = isFavorite,
                onFavorite = onFavorite,
            )
        }

        else -> {
            PlaylistHeaderCompact(
                playlist = playlist,
                onPlayAll = onPlayAll,
                onShuffle = onShuffle,
                playLabel = playLabel,
                shuffleLabel = shuffleLabel,
                fallbackIcon = fallbackIcon,
                isFavorite = isFavorite,
                onFavorite = onFavorite,
            )
        }
    }
}

@Composable
fun PlaylistHeaderMedium(
    playlist: PlaylistItem?,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    playLabel: String,
    shuffleLabel: String,
    songCountLabel: String,
    fallbackIcon: ImageVector?,
    isFavorite: Boolean,
    onFavorite: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (playlist?.thumbnail.isNullOrBlank() && fallbackIcon != null) {
            Surface(
                modifier = Modifier.size(160.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        fallbackIcon,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            AsyncImage(
                url = playlist?.thumbnail,
                modifier = Modifier.size(160.dp).clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop,
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = playlist?.title ?: "",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            playlist?.author?.let { author ->
                Text(
                    text = author,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (songCountLabel.isNotBlank()) {
                Text(
                    text = songCountLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(8.dp))

            PlaylistActions(
                onPlayAll = onPlayAll,
                onShuffle = onShuffle,
                playLabel = playLabel,
                shuffleLabel = shuffleLabel,
                buttonHeight = 40.dp,
                wrapContent = true,
                isFavorite = isFavorite,
                onFavorite = onFavorite,
            )
        }
    }
}

@Composable
private fun PlaylistHeaderCompact(
    playlist: PlaylistItem?,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    playLabel: String,
    shuffleLabel: String,
    fallbackIcon: ImageVector?,
    isFavorite: Boolean,
    onFavorite: (() -> Unit)?,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 16.dp, bottom = 8.dp),
    ) {
        if (playlist?.thumbnail.isNullOrBlank() && fallbackIcon != null) {
            Surface(
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        fallbackIcon,
                        contentDescription = null,
                        modifier = Modifier.size(96.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        } else if (!playlist?.thumbnail.isNullOrBlank()) {
            AsyncImage(
                url = playlist.thumbnail,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(20.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.height(16.dp))
        }

        Text(
            text = playlist?.title ?: "",
            style = MaterialTheme.typography.headlineMedium.copy(lineHeight = 32.sp),
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(16.dp))

        PlaylistActions(
            onPlayAll = onPlayAll,
            onShuffle = onShuffle,
            playLabel = playLabel,
            shuffleLabel = shuffleLabel,
            isFavorite = isFavorite,
            onFavorite = onFavorite,
        )
    }
}

@Composable
private fun PlaylistHeaderWide(
    playlist: PlaylistItem?,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    playLabel: String,
    shuffleLabel: String,
    songCountLabel: String,
    fallbackIcon: ImageVector?,
    isFavorite: Boolean,
    onFavorite: (() -> Unit)?,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start,
    ) {
        if (playlist?.thumbnail.isNullOrBlank() && fallbackIcon != null) {
            Surface(
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        fallbackIcon,
                        contentDescription = null,
                        modifier = Modifier.size(100.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            AsyncImage(
                url = playlist?.thumbnail,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop,
            )
        }

        Spacer(Modifier.height(20.dp))

        Text(
            text = playlist?.title ?: "",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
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

        Text(
            text = songCountLabel,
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
            isFavorite = isFavorite,
            onFavorite = onFavorite,
        )
    }
}

@Composable
private fun PlaylistActions(
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    playLabel: String,
    shuffleLabel: String,
    buttonHeight: Dp = 48.dp,
    wrapContent: Boolean = false,
    isFavorite: Boolean,
    onFavorite: (() -> Unit)?,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val playModifier =
            when {
                wrapContent -> Modifier.height(buttonHeight)
                else -> Modifier.weight(1f).heightIn(min = buttonHeight)
            }
        val shuffleModifier =
            when {
                wrapContent -> Modifier.height(buttonHeight)
                else -> Modifier.weight(1f).heightIn(min = buttonHeight)
            }

        Button(
            onClick = onPlayAll,
            modifier = playModifier,
            shape = RoundedCornerShape(100.dp),
            contentPadding = PaddingValues(horizontal = if (buttonHeight < 44.dp) 16.dp else 24.dp),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
        ) {
            Icon(MetrolistIcons.Rounded.PlayArrow, null, modifier = Modifier.size(if (buttonHeight < 44.dp) 20.dp else 24.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                playLabel,
                style = if (buttonHeight < 44.dp) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        FilledTonalButton(
            onClick = onShuffle,
            modifier = shuffleModifier,
            shape = RoundedCornerShape(100.dp),
            contentPadding = PaddingValues(horizontal = if (buttonHeight < 44.dp) 16.dp else 24.dp),
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                ),
        ) {
            Icon(MetrolistIcons.Default.Shuffle, null, modifier = Modifier.size(if (buttonHeight < 44.dp) 18.dp else 20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                shuffleLabel,
                style = if (buttonHeight < 44.dp) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (onFavorite != null) {
            FilledTonalIconButton(
                onClick = onFavorite,
                modifier = Modifier.size(buttonHeight),
            ) {
                Icon(
                    if (isFavorite) MetrolistIcons.Filled.Favorite else MetrolistIcons.Default.FavoriteBorder,
                    contentDescription = null,
                )
            }
        }
    }
}
