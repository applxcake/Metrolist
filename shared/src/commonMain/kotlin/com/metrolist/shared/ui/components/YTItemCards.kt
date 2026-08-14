package com.metrolist.shared.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongListItem(
    song: SongItem,
    onClick: () -> Unit,
    onShowMenu: () -> Unit,
    modifier: Modifier = Modifier,
    index: Int? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    onArtistClick: ((String) -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(8.dp))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onShowMenu,
                ).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (index != null || isCurrent) {
            Box(
                modifier = Modifier.width(36.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isCurrent) {
                    NowPlayingBars(isPlaying, MaterialTheme.colorScheme.primary)
                } else {
                    Text(
                        text = "${index!! + 1}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
        } else if (song.thumbnail != null) {
            Box(
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    url = song.thumbnail,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            Spacer(Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                ItemStatusBadges(song)

                val artists = song.artists.joinToString(", ") { it.name }
                Text(
                    text = artists,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )

                song.duration?.let {
                    val mins = it / 60
                    val secs = it % 60
                    Text(
                        text = " • $mins:${secs.toString().padStart(2, '0')}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (trailingContent != null) {
            trailingContent()
        } else {
            IconButton(onClick = onShowMenu) {
                Icon(
                    MetrolistIcons.Default.MoreVert,
                    contentDescription = "Options",
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun YTGridItem(
    item: YTItem,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onShowMenu: ((YTItem) -> Unit)? = null,
    imageSize: Dp = 140.dp,
    imageShape: Shape? = null,
    subtitleOverride: String? = null,
    fillWidth: Boolean = false,
) {
    val shape =
        imageShape
            ?: when (item) {
                is ArtistItem, is PodcastItem -> CircleShape
                else -> RoundedCornerShape(12.dp)
            }

    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(12.dp))
                .combinedClickable(
                    onClick = onClick ?: {},
                    onLongClick = onLongClick,
                ).padding(4.dp),
    ) {
        Box {
            val imageModifier = if (fillWidth) Modifier.fillMaxWidth().aspectRatio(1f) else Modifier.size(imageSize)

            Box(
                modifier =
                    imageModifier
                        .clip(shape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                if (item.thumbnail != null) {
                    AsyncImage(
                        url = item.thumbnail,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Icon(
                        imageVector =
                            when (item) {
                                is ArtistItem -> MetrolistIcons.Outlined.AccountCircle
                                is PlaylistItem -> MetrolistIcons.Outlined.LibraryMusic
                                else -> MetrolistIcons.Outlined.MusicNote
                            },
                        contentDescription = null,
                        modifier = Modifier.size(imageSize / 2),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            if (onShowMenu != null) {
                IconButton(
                    onClick = { onShowMenu(item) },
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(28.dp),
                ) {
                    Icon(
                        MetrolistIcons.Default.MoreVert,
                        contentDescription = "Options", // TODO: localize
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (item is ArtistItem) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
        )

        val subtitle =
            subtitleOverride ?: when (item) {
                is SongItem -> item.artists.joinToString { it.name }

                is AlbumItem -> item.artists.joinToString { it.name }

                is ArtistItem -> "Artist"

                // TODO: localize
                is PlaylistItem -> item.author ?: "Playlist"

                is PodcastItem -> "Podcast"

                is EpisodeItem -> "Episode"

                is BrowseItem -> item.subtitle ?: ""

                else -> ""
            }

        if (subtitle.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (item is ArtistItem) Arrangement.Center else Arrangement.Start,
            ) {
                ItemStatusBadges(item)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun YTListItem(
    item: YTItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onShowMenu: ((YTItem) -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(8.dp))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                ).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val shape = if (item is ArtistItem) CircleShape else RoundedCornerShape(4.dp)

        Box(
            modifier = Modifier.size(48.dp).clip(shape).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (item.thumbnail != null) {
                AsyncImage(
                    url = item.thumbnail,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            val subtitle =
                when (item) {
                    is SongItem -> item.artists.joinToString { it.name }
                    is AlbumItem -> item.artists.joinToString { it.name }
                    else -> ""
                }

            if (subtitle.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ItemStatusBadges(item)
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (trailingContent != null) {
            trailingContent()
        } else if (onShowMenu != null) {
            IconButton(onClick = { onShowMenu(item) }) {
                Icon(
                    MetrolistIcons.Default.MoreVert,
                    contentDescription = "Options",
                )
            }
        }
    }
}

// Deprecated components for backward compatibility during migration
@Composable
fun GridCard(
    title: String,
    subtitle: String,
    thumbnail: String?,
    icon: ImageVector?,
    isArtist: Boolean = false,
    artworkModifier: Modifier = Modifier,
    artworkShape: Shape = if (isArtist) CircleShape else RoundedCornerShape(12.dp),
    titleModifier: Modifier = Modifier,
    subtitleModifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (isArtist) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Artwork(
            thumbnail,
            icon,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).then(artworkModifier),
            iconSize = 56.dp,
            cornerRadius = 12.dp,
            shape = artworkShape,
            iconModifier = iconModifier,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (isArtist) TextAlign.Center else TextAlign.Start,
            modifier = titleModifier,
        )
        if (subtitle.isNotEmpty()) {
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (isArtist) TextAlign.Center else TextAlign.Start,
                modifier = subtitleModifier,
            )
        }
    }
}

@Composable
fun ListCard(
    title: String,
    subtitle: String,
    thumbnail: String?,
    icon: ImageVector?,
    isArtist: Boolean = false,
    artworkModifier: Modifier = Modifier,
    artworkShape: Shape = if (isArtist) CircleShape else RoundedCornerShape(4.dp),
    titleModifier: Modifier = Modifier,
    subtitleModifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
) {
    Row(
        Modifier.fillMaxWidth().height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(
            thumbnail,
            icon,
            modifier = Modifier.size(48.dp).then(artworkModifier),
            iconSize = 24.dp,
            cornerRadius = 4.dp,
            shape = artworkShape,
            iconModifier = iconModifier,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(end = 40.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = titleModifier,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = subtitleModifier,
                )
            }
        }
    }
}

@Composable
fun Artwork(
    thumbnail: String?,
    icon: ImageVector?,
    modifier: Modifier,
    iconSize: Dp,
    cornerRadius: Dp,
    shape: Shape = RoundedCornerShape(cornerRadius),
    iconModifier: Modifier = Modifier,
) {
    Box(modifier.clip(shape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
        if (thumbnail != null) {
            AsyncImage(thumbnail, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(iconSize).then(iconModifier),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}
