@file:OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.metrolist.android.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.playback.PlayerConnection
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.android.ui.utils.playSong
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.AutoPlaylistThumbnail
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.isAutoPlaylistIcon
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.SongStatusIcons
import com.metrolist.shared.ui.utils.artistArtworkShape
import kotlinx.coroutines.CoroutineScope

@Composable
private fun Modifier.focusedItemBorder(shape: Shape): Modifier {
    var isFocused by remember { mutableStateOf(false) }
    return onFocusChanged { isFocused = it.isFocused }
        .border(
            width = if (isFocused) 2.dp else 0.dp,
            color = if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
            shape = shape,
        )
}

val ListItemHeight = 52.dp
val ThumbnailCornerRadius = 4.dp
val LargeItemCornerRadius = 12.dp

fun handleItemClick(
    item: YTItem,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToPlaylist: (String) -> Unit,
    onNavigateToPodcast: (String) -> Unit,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope,
    onNavigateToBrowse: (String, String?, String) -> Unit = { _, _, _ -> },
) {
    when (item) {
        is SongItem -> {
            playSong(item, playerConnection, scope)
        }

        is AlbumItem -> {
            onNavigateToAlbum(item.id)
        }

        is ArtistItem -> {
            onNavigateToArtist(item.id)
        }

        is PlaylistItem -> {
            onNavigateToPlaylist(item.id)
        }

        is PodcastItem -> {
            onNavigateToPodcast(item.id)
        }

        is EpisodeItem -> {
            playSong(item.toSongItem(), playerConnection, scope)
        }

        is BrowseItem -> {
            onNavigateToBrowse(item.id, item.params, item.title)
        }
    }
}

@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    thumbnailUrl: String? = null,
    isArtistEndpoint: Boolean = false,
    onClick: (() -> Unit)? = null,
    onPlayAllClick: (() -> Unit)? = null,
    // TODO: make the codebase not need 16.dp on section title so we dont need this horror
    onShuffleClick: (() -> Unit)? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(48.dp)
                .then(
                    if (onClick != null) {
                        Modifier.tvFocusHighlight(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
                    } else {
                        Modifier
                    },
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (thumbnailUrl != null) {
            AsyncImage(
                url = thumbnailUrl,
                contentDescription = null,
                modifier =
                    Modifier
                        .size(28.dp)
                        .clip(
                            if (isArtistEndpoint) {
                                artistArtworkShape(0, thumbnailUrl)
                            } else {
                                RoundedCornerShape(
                                    ThumbnailCornerRadius,
                                )
                            },
                        ),
                contentScale = ContentScale.Crop,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        if (onClick != null) {
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.size(34.dp, 26.dp),
                    shape = RoundedCornerShape(100.dp),
                    color = MaterialTheme.colorScheme.primary,
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = MetrolistIcons.Outlined.ChevronRight,
                            contentDescription = stringResource(R.string.see_all),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        } else if (onShuffleClick != null) {
            IconButton(onClick = onShuffleClick, modifier = Modifier.size(48.dp)) {
                Surface(
                    modifier = Modifier.size(34.dp, 26.dp),
                    shape = RoundedCornerShape(100.dp),
                    color = MaterialTheme.colorScheme.primary,
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = MetrolistIcons.Default.Shuffle,
                            contentDescription = stringResource(R.string.shuffle),
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        } else if (onPlayAllClick != null) {
            IconButton(onClick = onPlayAllClick) {
                Icon(
                    MetrolistIcons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.play_all),
                )
            }
        }
    }
}

@Composable
fun ExplicitBadge(modifier: Modifier = Modifier) {
    Icon(
        imageVector = SongStatusIcons.Explicit,
        contentDescription = stringResource(R.string.explicit),
        tint = Color.Unspecified,
        modifier = modifier.offset(y = 1.dp).size(10.dp),
    )
}

@Composable
fun SongMetadataRow(
    song: SongItem,
    modifier: Modifier = Modifier,
    textStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodySmall,
    isDownloaded: Boolean = false,
) {
    MetadataRow(
        text =
            buildString {
                append(song.artists.joinToString { it.name })
                song.duration?.let { duration ->
                    if (isNotEmpty()) append(" · ")
                    append("${duration / 60}:${(duration % 60).toString().padStart(2, '0')}")
                }
            },
        modifier = modifier,
        textStyle = textStyle,
        statusBadges = { SongStatusBadges(song, isDownloaded) },
    )
}

@Composable
private fun ItemMetadataRow(
    item: YTItem,
    text: String,
    modifier: Modifier = Modifier,
    textStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodySmall,
) {
    if (item is SongItem) {
        SongMetadataRow(item, modifier = modifier, textStyle = textStyle)
    } else {
        MetadataRow(
            text = text,
            modifier = modifier,
            textStyle = textStyle,
            statusBadges = { ItemStatusBadges(item) },
        )
    }
}

@Composable
private fun MetadataRow(
    text: String,
    modifier: Modifier = Modifier,
    textStyle: androidx.compose.ui.text.TextStyle,
    statusBadges: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        statusBadges()
        Text(
            text = text,
            style = textStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ItemStatusBadges(item: YTItem) {
    when (item) {
        is SongItem -> SongStatusBadges(item)
        is AlbumItem -> if (item.isExplicit) ExplicitBadge()
        else -> Unit
    }
}

@Composable
private fun SongStatusBadges(
    song: SongItem,
    isDownloaded: Boolean = false,
) {
    val isLiked = SongLikeState.isLiked(song.id)
    if (!isLiked && song.libraryRemoveToken == null && !isDownloaded && !song.isExplicit) return

    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLiked) {
            Icon(
                imageVector = SongStatusIcons.Liked,
                contentDescription = stringResource(R.string.song_liked),
                tint = Color.Unspecified,
                modifier = Modifier.offset(y = 1.dp).size(11.dp, 10.dp),
            )
        }
        if (song.libraryRemoveToken != null) {
            Icon(
                imageVector = SongStatusIcons.Saved,
                contentDescription = stringResource(R.string.saved_to_library),
                tint = Color.Unspecified,
                modifier = Modifier.offset(y = 1.dp).size(10.dp),
            )
        }
        if (isDownloaded) {
            Icon(
                imageVector = SongStatusIcons.Downloaded,
                contentDescription = stringResource(R.string.filter_downloaded),
                tint = Color.Unspecified,
                modifier = Modifier.offset(y = 1.dp).size(11.dp),
            )
        }
        if (song.isExplicit) {
            ExplicitBadge()
        }
    }
}

@Composable
fun YtGridItem(
    item: YTItem,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    imageSize: Dp = 140.dp,
    imageShape: Shape? = null,
    subtitleOverride: String? = null,
    fillWidth: Boolean = false,
    useInternalClip: Boolean = true,
    onShowMenu: ((SongItem) -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val shape =
        imageShape
            ?: when (item) {
                is ArtistItem -> artistArtworkShape(item.id.hashCode(), item.id)
                is PodcastItem -> CircleShape
                else -> RoundedCornerShape(ThumbnailCornerRadius)
            }

    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(12.dp))
                .focusedItemBorder(RoundedCornerShape(12.dp))
                .then(
                    if (onClick != null || onLongClick != null) {
                        Modifier.combinedClickable(onClick = onClick ?: {}, onLongClick = onLongClick)
                    } else {
                        Modifier
                    },
                ).padding(4.dp),
    ) {
        Box {
            if (item.thumbnail.isAutoPlaylistIcon()) {
                val base = if (fillWidth) Modifier.fillMaxWidth().aspectRatio(1f) else Modifier.size(imageSize)
                AutoPlaylistThumbnail(
                    iconIdentifier = item.thumbnail,
                    modifier = base.shadow(8.dp, shape),
                    shape = shape,
                )
            } else if (item.thumbnail != null) {
                val base = if (fillWidth) Modifier.fillMaxWidth().aspectRatio(1f) else Modifier.size(imageSize)
                val imageModifier = if (useInternalClip) base.clipToBounds().clip(shape) else base.clipToBounds()

                AsyncImage(
                    url = item.thumbnail,
                    contentDescription = null,
                    modifier = imageModifier.shadow(8.dp, shape, clip = false),
                    contentScale = ContentScale.Crop,
                )
            }

            // Three-dot menu button overlay for SongItems
            if (item is SongItem && onShowMenu != null) {
                IconButton(
                    onClick = { onShowMenu(item) },
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(28.dp),
                ) {
                    Icon(
                        MetrolistIcons.Default.MoreVert,
                        contentDescription = stringResource(R.string.more_options),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }

        val subtitle =
            subtitleOverride
                ?: when (item) {
                    is SongItem -> item.artists.joinToString { it.name }
                    is AlbumItem -> item.artists.joinToString { it.name }
                    is ArtistItem -> stringResource(R.string.artist)
                    is PlaylistItem -> item.author ?: stringResource(R.string.playlist)
                    is PodcastItem -> stringResource(R.string.podcast)
                    is EpisodeItem -> stringResource(R.string.episode)
                    is BrowseItem -> item.subtitle ?: stringResource(R.string.browse)
                }

        if (subtitle.isNotEmpty()) {
            ItemMetadataRow(
                item = item,
                text = subtitle,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
