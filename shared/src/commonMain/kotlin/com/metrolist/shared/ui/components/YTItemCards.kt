/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.album_type
import com.metrolist.shared.generated.resources.artist
import com.metrolist.shared.generated.resources.artist_type
import com.metrolist.shared.generated.resources.browse
import com.metrolist.shared.generated.resources.episode
import com.metrolist.shared.generated.resources.monthly_audience_short
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.music_video_type
import com.metrolist.shared.generated.resources.playlist
import com.metrolist.shared.generated.resources.podcast
import com.metrolist.shared.generated.resources.song_type
import com.metrolist.shared.generated.resources.video_type
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.isOfficialMusicVideo
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.model.previewAspectRatio
import com.metrolist.shared.state.SongMetadataState
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.utils.artistArtworkShape
import com.metrolist.shared.utils.monthlyAudienceText
import org.jetbrains.compose.resources.stringResource

@Composable
fun MetadataLink(
    text: String,
    id: String?,
    onClick: ((String) -> Unit)?,
    style: TextStyle = MaterialTheme.typography.labelSmall,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isEmphasized = enabled && id != null && (isFocused || isHovered)

    Text(
        text = text,
        style =
            style.copy(
                textDecoration = if (isEmphasized) TextDecoration.Underline else TextDecoration.None,
            ),
        color = if (isEmphasized) MaterialTheme.colorScheme.primary else color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
            modifier.then(
                if (enabled && id != null && onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onClick(id) },
                    )
                } else {
                    Modifier
                },
            ),
    )
}

@Composable
fun ArtistSubtitle(
    artists: List<ArtistTiny>,
    onArtistClick: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.labelSmall,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    clickable: Boolean = true,
) {
    val linkStyles =
        TextLinkStyles(
            style = SpanStyle(color = color),
            focusedStyle = SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline),
            hoveredStyle = SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline),
        )
    val text =
        buildAnnotatedString {
            artists.forEachIndexed { index, artist ->
                val artistId = artist.id
                if (clickable && artistId != null && onArtistClick != null) {
                    withLink(
                        LinkAnnotation.Clickable(
                            tag = artistId,
                            styles = linkStyles,
                            linkInteractionListener = { onArtistClick(artistId) },
                        ),
                    ) {
                        append(artist.name)
                    }
                } else {
                    append(artist.name)
                }
                if (index < artists.lastIndex) append(", ")
            }
        }
    Text(
        text = text,
        modifier = modifier,
        style = style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongListItem(
    song: SongItem,
    onClick: () -> Unit,
    onShowMenu: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    index: Int? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    isDownloaded: Boolean = false,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null,
    leadingContent: @Composable (() -> Unit)? = null,
    clickableMetadata: Boolean = true,
    showThumbnail: Boolean = false,
    showAlbum: Boolean = true,
) {
    val effectiveSong = SongMetadataState.apply(song)
    val hasArtwork = song.thumbnail != null && (showThumbnail || leadingContent != null || index == null)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(8.dp))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick ?: onShowMenu,
                ).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leadingContent?.let {
            Box(
                modifier = Modifier.width(36.dp),
                contentAlignment = Alignment.Center,
            ) {
                it()
            }
            Spacer(Modifier.width(8.dp))
        }

        if (leadingContent == null && (index != null || (isCurrent && !hasArtwork))) {
            Box(
                modifier = Modifier.width(36.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isCurrent && !hasArtwork) {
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
        }

        if (hasArtwork) {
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
                if (isCurrent) {
                    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
                        NowPlayingBars(isPlaying, Color.White)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = effectiveSong.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                ItemStatusBadges(effectiveSong, isDownloaded)

                ArtistSubtitle(
                    artists = effectiveSong.artists,
                    onArtistClick = onArtistClick,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                    clickable = clickableMetadata,
                )

                if (showAlbum && effectiveSong.album != null) {
                    Text(text = " • ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    MetadataLink(
                        text = effectiveSong.album.name,
                        id = effectiveSong.album.id,
                        onClick = onAlbumClick,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                        enabled = clickableMetadata,
                    )
                }

                effectiveSong.duration?.let {
                    val mins = it / 60
                    val secs = it % 60
                    Text(
                        text = " • $mins:${secs.toString().padStart(2, '0')}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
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
                    contentDescription = stringResource(Res.string.more_options),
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
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    imageSize: Dp = 140.dp,
    imageShape: Shape? = null,
    contentPadding: Dp = 4.dp,
    subtitleOverride: String? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    fillWidth: Boolean = false,
    clickableMetadata: Boolean = true,
    enabled: Boolean = true,
) {
    val shape =
        imageShape
            ?: when (item) {
                is ArtistItem -> artistArtworkShape(0, item.id)
                is PodcastItem -> CircleShape
                else -> RoundedCornerShape(12.dp)
            }

    Column(
        modifier =
            modifier
                .alpha(if (enabled) 1f else 0.38f)
                .combinedClickable(
                    enabled = enabled,
                    onClick = onClick ?: {},
                    onLongClick = onLongClick,
                ).padding(contentPadding),
    ) {
        Box {
            val aspectRatio = (item as? SongItem)?.previewAspectRatio ?: 1f
            val imageModifier =
                if (fillWidth) {
                    Modifier.fillMaxWidth().aspectRatio(aspectRatio)
                } else {
                    if (aspectRatio != 1f) {
                        Modifier.size(width = imageSize * aspectRatio, height = imageSize)
                    } else {
                        Modifier.size(imageSize)
                    }
                }

            Box(
                modifier =
                    imageModifier
                        .clipToBounds()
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
                                is ArtistItem -> {
                                    MetrolistIcons.Outlined.AccountCircle
                                }

                                is PlaylistItem -> {
                                    MetrolistIcons.Outlined.LibraryMusic
                                }

                                is BrowseItem -> {
                                    when {
                                        item.id.startsWith("FEmusic_new_releases") -> MetrolistIcons.Outlined.NewReleases
                                        item.id.startsWith("FEmusic_charts") -> MetrolistIcons.Outlined.BarChart4Bars
                                        item.id.startsWith("FEmusic_moods_and_genres") -> MetrolistIcons.Outlined.Palette
                                        else -> MetrolistIcons.Outlined.MusicNote
                                    }
                                }

                                else -> {
                                    MetrolistIcons.Outlined.MusicNote
                                }
                            },
                        contentDescription = null,
                        modifier = Modifier.size(imageSize / 2),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                if (isCurrent) {
                    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
                        NowPlayingBars(isPlaying, Color.White)
                    }
                }
            }

            if (onShowMenu != null) {
                IconButton(
                    onClick = { onShowMenu(item) },
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(28.dp),
                ) {
                    Icon(
                        MetrolistIcons.Default.MoreVert,
                        contentDescription = stringResource(Res.string.more_options),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = (item as? SongItem)?.let(SongMetadataState::apply)?.title ?: item.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (item is ArtistItem) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
        )

        val subtitle =
            subtitleOverride ?: when (item) {
                is SongItem -> SongMetadataState.apply(item).artists.joinToString { it.name }
                is AlbumItem -> item.artists.joinToString { it.name }
                is ArtistItem -> stringResource(Res.string.artist)
                is PlaylistItem -> item.author ?: stringResource(Res.string.playlist)
                is PodcastItem -> stringResource(Res.string.podcast)
                is EpisodeItem -> stringResource(Res.string.episode)
                is BrowseItem -> item.subtitle ?: stringResource(Res.string.browse)
            }

        if (subtitle.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (item is ArtistItem) Arrangement.Center else Arrangement.Start,
            ) {
                ItemStatusBadges((item as? SongItem)?.let(SongMetadataState::apply) ?: item)
                if (subtitleOverride != null) {
                    Text(
                        text = subtitleOverride,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else if (item is SongItem || item is AlbumItem) {
                    val subtitleStyle = MaterialTheme.typography.labelSmall
                    val subtitleColor = MaterialTheme.colorScheme.onSurfaceVariant

                    if (item is SongItem) {
                        val effectiveSong = SongMetadataState.apply(item)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            val artists = effectiveSong.artists
                            if (artists.isNotEmpty()) {
                                ArtistSubtitle(
                                    artists = artists,
                                    onArtistClick = onArtistClick,
                                    style = subtitleStyle,
                                    color = subtitleColor,
                                    modifier = Modifier.weight(1f, fill = false),
                                    clickable = clickableMetadata,
                                )
                            } else {
                                val type =
                                    when {
                                        item.isOfficialMusicVideo -> stringResource(Res.string.music_video_type)
                                        item.isVideoSong -> stringResource(Res.string.video_type)
                                        else -> stringResource(Res.string.song_type)
                                    }
                                Text(
                                    text = type,
                                    style = subtitleStyle,
                                    color = subtitleColor,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }

                            val album = item.album
                            if (album != null) {
                                Text(text = " • ", style = subtitleStyle, color = subtitleColor)
                                MetadataLink(
                                    text = album.name,
                                    id = album.id,
                                    onClick = onAlbumClick,
                                    style = subtitleStyle,
                                    color = subtitleColor,
                                    modifier = Modifier.weight(1f, fill = false),
                                    enabled = clickableMetadata,
                                )
                            }

                            val suffix =
                                listOfNotNull(
                                    item.duration?.let(::formatDuration),
                                    item.playCountText,
                                ).joinToString(" • ")
                            if (suffix.isNotEmpty()) {
                                Text(
                                    text = " • $suffix",
                                    style = subtitleStyle,
                                    color = subtitleColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    } else if (item is AlbumItem) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            val type = item.type ?: stringResource(Res.string.album_type)
                            Text(
                                text = "$type • ",
                                style = subtitleStyle,
                                color = subtitleColor,
                                maxLines = 1,
                                softWrap = false,
                            )
                            ArtistSubtitle(
                                artists = item.artists,
                                onArtistClick = onArtistClick,
                                style = subtitleStyle,
                                color = subtitleColor,
                                modifier = Modifier.weight(1f, fill = false),
                                clickable = clickableMetadata,
                            )
                            if (item.year != null) {
                                Text(
                                    text = " • ${item.year}",
                                    style = subtitleStyle,
                                    color = subtitleColor,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                } else {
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun YTListItem(
    item: YTItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onShowMenu: (() -> Unit)? = null,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    trailingContent: @Composable (() -> Unit)? = null,
    clickableMetadata: Boolean = true,
    enabled: Boolean = true,
    compactSongSubtitle: Boolean = false,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .alpha(if (enabled) 1f else 0.38f)
                .clip(RoundedCornerShape(8.dp))
                .combinedClickable(
                    enabled = enabled,
                    onClick = onClick,
                    onLongClick = onLongClick ?: onShowMenu,
                ).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val shape = if (item is ArtistItem) artistArtworkShape(0, item.id) else RoundedCornerShape(8.dp)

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
            if (isCurrent) {
                Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
                    NowPlayingBars(isPlaying, Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = (item as? SongItem)?.let(SongMetadataState::apply)?.title ?: item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ItemStatusBadges((item as? SongItem)?.let(SongMetadataState::apply) ?: item)

                if (item is SongItem || item is AlbumItem) {
                    val subtitleStyle = MaterialTheme.typography.labelSmall
                    val subtitleColor = MaterialTheme.colorScheme.onSurfaceVariant

                    if (item is SongItem) {
                        val effectiveSong = SongMetadataState.apply(item)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            ArtistSubtitle(
                                artists = effectiveSong.artists,
                                onArtistClick = onArtistClick,
                                style = subtitleStyle,
                                color = subtitleColor,
                                modifier = Modifier.weight(1f, fill = false),
                                clickable = clickableMetadata,
                            )

                            val album = item.album.takeUnless { compactSongSubtitle }
                            if (album != null) {
                                Text(text = " • ", style = subtitleStyle, color = subtitleColor)
                                MetadataLink(
                                    text = album.name,
                                    id = album.id,
                                    onClick = onAlbumClick,
                                    style = subtitleStyle,
                                    color = subtitleColor,
                                    modifier = Modifier.weight(1f, fill = false),
                                    enabled = clickableMetadata,
                                )
                            }

                            val suffix =
                                listOfNotNull(
                                    item.duration?.let(::formatDuration),
                                    item.playCountText.takeUnless { compactSongSubtitle },
                                ).joinToString(" • ")
                            if (suffix.isNotEmpty()) {
                                Text(
                                    text = " • $suffix",
                                    style = subtitleStyle,
                                    color = subtitleColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    } else if (item is AlbumItem) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            val type = item.type ?: stringResource(Res.string.album_type)
                            Text(
                                text = "$type • ",
                                style = subtitleStyle,
                                color = subtitleColor,
                                maxLines = 1,
                                softWrap = false,
                            )
                            ArtistSubtitle(
                                artists = item.artists,
                                onArtistClick = onArtistClick,
                                style = subtitleStyle,
                                color = subtitleColor,
                                modifier = Modifier.weight(1f, fill = false),
                                clickable = clickableMetadata,
                            )
                            if (item.year != null) {
                                Text(
                                    text = " • ${item.year}",
                                    style = subtitleStyle,
                                    color = subtitleColor,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                } else {
                    val subtitle =
                        when (item) {
                            is ArtistItem -> {
                                monthlyAudienceText(item.monthlyListeners, stringResource(Res.string.monthly_audience_short))
                                    ?: item.subscribers
                                    ?: stringResource(Res.string.artist_type)
                            }

                            is PlaylistItem -> {
                                listOfNotNull(item.author, item.songCount).joinToString(" • ")
                            }

                            is PodcastItem -> {
                                listOfNotNull(item.author, item.episodeCount).joinToString(" • ")
                            }

                            is EpisodeItem -> {
                                listOfNotNull(
                                    item.author?.name,
                                    item.publishDateText,
                                    item.duration?.let(::formatDuration),
                                ).joinToString(" • ")
                            }

                            is BrowseItem -> {
                                item.subtitle ?: ""
                            }
                        }
                    if (subtitle.isNotEmpty()) {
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

        if (trailingContent != null) {
            trailingContent()
        } else if (onShowMenu != null) {
            IconButton(onClick = onShowMenu) {
                Icon(
                    MetrolistIcons.Default.MoreVert,
                    contentDescription = stringResource(Res.string.more_options),
                )
            }
        }
    }
}

private fun formatDuration(durationSec: Long): String {
    val minutes = durationSec / 60
    val seconds = durationSec % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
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
            maxLines = 1,
            softWrap = false,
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
