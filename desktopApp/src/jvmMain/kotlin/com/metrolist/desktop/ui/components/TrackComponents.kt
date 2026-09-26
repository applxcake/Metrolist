/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.DiscordRpcState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PodcastState
import com.metrolist.desktop.utils.DownloadState
import com.metrolist.shared.constants.ListItemHeight
import com.metrolist.shared.constants.ListThumbnailSize
import com.metrolist.shared.constants.ThumbnailCornerRadius
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.artist
import com.metrolist.shared.generated.resources.browse
import com.metrolist.shared.generated.resources.episode
import com.metrolist.shared.generated.resources.explicit
import com.metrolist.shared.generated.resources.filter_downloaded
import com.metrolist.shared.generated.resources.more
import com.metrolist.shared.generated.resources.more_options_for
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.playlist
import com.metrolist.shared.generated.resources.podcast
import com.metrolist.shared.generated.resources.queued
import com.metrolist.shared.generated.resources.song_liked
import com.metrolist.shared.generated.resources.song_saved_to_library_description
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistSource
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.previewAspectRatio
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.state.SongMetadataState
import com.metrolist.shared.ui.components.FittingText
import com.metrolist.shared.ui.components.NowPlayingBars
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.SongStatusIcons
import com.metrolist.shared.ui.menu.cursorContextMenu
import com.metrolist.shared.ui.menu.rememberCursorContextMenuState
import com.metrolist.shared.ui.utils.artistArtworkShape
import com.metrolist.shared.utils.withoutPlaybackCountLabel
import org.jetbrains.compose.resources.stringResource

/** Square list/card thumbnail size, or 16:9 for video songs. */
fun Modifier.songThumbSize(
    song: SongItem?,
    squareSize: Dp,
): Modifier {
    val ratio = song?.previewAspectRatio ?: 1f
    return if (ratio > 1f) size(squareSize * ratio, squareSize) else size(squareSize)
}

@Composable
fun ExplicitBadge(modifier: Modifier = Modifier) {
    Icon(
        imageVector = SongStatusIcons.Explicit,
        contentDescription = stringResource(Res.string.explicit),
        tint = Color.Unspecified,
        modifier = modifier.size(10.dp),
    )
}

@Composable
fun SongMetadataRow(
    song: SongItem,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
) {
    val effectiveSong = SongMetadataState.apply(song)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (PlayerState.isLiked(song.id)) {
            Icon(
                imageVector = SongStatusIcons.Liked,
                contentDescription = stringResource(Res.string.song_liked),
                tint = Color.Unspecified,
                modifier = Modifier.size(11.dp, 10.dp),
            )
        }
        if (song.libraryRemoveToken != null) {
            Icon(
                imageVector = SongStatusIcons.Saved,
                contentDescription = stringResource(Res.string.song_saved_to_library_description),
                tint = Color.Unspecified,
                modifier = Modifier.size(10.dp),
            )
        }
        if (song.isExplicit) {
            ExplicitBadge()
        }
        Text(
            text =
                buildString {
                    append(effectiveSong.artists.joinToString { it.name })
                    effectiveSong.duration?.let {
                        if (isNotEmpty()) append(" · ")
                        append(formatListDuration(it))
                    }
                },
            style = MaterialTheme.typography.bodySmall,
            color = colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.basicMarquee(),
        )

        val downloadState = LibraryState.downloadStates[song.id]
        val rawProgress = LibraryState.downloadProgress[song.id] ?: 0f
        val animatedProgress by animateFloatAsState(
            targetValue = rawProgress,
            animationSpec = spring(stiffness = Spring.StiffnessLow),
        )

        when (downloadState) {
            DownloadState.DOWNLOADING -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colorScheme.primaryContainer.copy(alpha = 0.7f))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    CircularProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.size(10.dp),
                        color = colorScheme.primary,
                        strokeWidth = 1.5.dp,
                        trackColor = colorScheme.primary.copy(alpha = 0.2f),
                    )
                    Text(
                        text = "${(animatedProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = colorScheme.onPrimaryContainer,
                    )
                }
            }

            DownloadState.QUEUED -> {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colorScheme.secondaryContainer.copy(alpha = 0.5f),
                ) {
                    Text(
                        text = stringResource(Res.string.queued),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }

            DownloadState.DOWNLOADED -> {
                Icon(
                    imageVector = SongStatusIcons.Downloaded,
                    contentDescription = stringResource(Res.string.filter_downloaded),
                    tint = Color.Unspecified,
                    modifier = Modifier.size(11.dp),
                )
            }

            else -> {}
        }
    }
}

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
@Composable
fun YTGridItem(
    item: YTItem,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    imageShape: Shape = RoundedCornerShape(ThumbnailCornerRadius),
    onRenamePlaylist: ((PlaylistItem) -> Unit)? = null,
    onDeletePlaylist: ((PlaylistItem) -> Unit)? = null,
    onClick: () -> Unit,
) {
    val shape = if (item is ArtistItem) artistArtworkShape(item.id) else imageShape
    val contextMenu = rememberCursorContextMenuState()
    val hoverIS = remember { MutableInteractionSource() }
    val isHovered by hoverIS.collectIsHoveredAsState()
    val isFocused by hoverIS.collectIsFocusedAsState()
    val showActions = isHovered || isFocused
    val hoverAlpha by animateFloatAsState(if (showActions) 1f else 0f, label = "hoverAlpha")
    val playButtonScale by animateFloatAsState(if (showActions) 1.08f else 1f, label = "playButtonScale")

    val finalOnClick = {
        when (item) {
            is ArtistItem -> ArtistState.fetchArtistData(item.id)
            is PlaylistItem -> PlaylistAlbumState.fetchPlaylistData(item.id, item.thumbnail)
            is AlbumItem -> PlaylistAlbumState.fetchAlbumData(item.id)
            else -> onClick()
        }
    }

    val isCurrentTrack = item is SongItem && PlayerState.currentTrack?.id == item.id

    val thumbnail =
        if (item is ArtistItem) {
            val cacheKey = item.id
            val cached = DiscordRpcState.artistIconCache[cacheKey]
            cached ?: item.thumbnail
        } else {
            item.thumbnail
        }

    val song = item as? SongItem
    val previewThumbnail = song?.previewThumbnailUrl ?: thumbnail
    val previewAspect = song?.previewAspectRatio ?: 1f

    if (item is ArtistItem && ArtistState.artistIconSource != ArtistSource.YOUTUBE) {
        LaunchedEffect(item.id, ArtistState.artistIconSource) {
            if (DiscordRpcState.artistIconCache[item.id] == null) {
                ArtistState.fetchArtistIconOnDemand(item.id, item.title, ArtistState.artistIconSource)
            }
        }
    }

    val containerShape = if (item is ArtistItem) RoundedCornerShape(16.dp) else imageShape

    Box(Modifier.cursorContextMenu(contextMenu)) {
        Column(
            modifier =
                modifier
                    .clip(containerShape)
                    .hoverable(hoverIS)
                    .clickable(
                        onClick = finalOnClick,
                        indication = LocalIndication.current,
                        interactionSource = hoverIS,
                    ).padding(6.dp),
            horizontalAlignment = if (item is ArtistItem) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(previewAspect).clipToBounds()) {
                AsyncImage(
                    url = previewThumbnail ?: "",
                    modifier = Modifier.fillMaxSize().shadow(8.dp, shape, clip = false),
                    shape = shape,
                )
                if (isCurrentTrack) {
                    Box(
                        modifier = Modifier.matchParentSize().clip(shape).background(Color.Black.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NowPlayingBars(PlayerState.isPlaying, Color.White)
                    }
                }

                if (!isCurrentTrack && item !is ArtistItem) {
                    Box(
                        modifier =
                            Modifier
                                .matchParentSize()
                                .alpha(hoverAlpha)
                                .clip(shape)
                                .background(
                                    Brush.verticalGradient(
                                        colors =
                                            listOf(
                                                Color.Black.copy(alpha = 0.1f),
                                                Color.Black.copy(alpha = 0.6f),
                                            ),
                                    ),
                                ),
                    ) {
                        Box(
                            modifier = Modifier.align(Alignment.Center).graphicsLayer(scaleX = playButtonScale, scaleY = playButtonScale),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                onClick = {
                                    when (item) {
                                        is SongItem -> {
                                            PlayerState.playTrack(item)
                                        }

                                        is AlbumItem -> {
                                            PlaylistAlbumState.playAlbum(item.id)
                                        }

                                        is PlaylistItem -> {
                                            PlaylistAlbumState.fetchPlaylistData(item.id, item.thumbnail)
                                        }

                                        is PodcastItem -> {
                                            PodcastState.fetch(item.id)
                                        }

                                        is EpisodeItem -> {
                                            PlayerState.playTrack(item.toSongItem())
                                        }

                                        is BrowseItem -> {
                                            onClick()
                                        }
                                    }
                                },
                                shape = CircleShape,
                                color = colorScheme.primaryContainer,
                                modifier = Modifier.size(36.dp),
                                shadowElevation = 0.dp,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        MetrolistIcons.Rounded.PlayArrow,
                                        contentDescription = stringResource(Res.string.play),
                                        tint = colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        if (item is SongItem) {
                            IconButton(
                                onClick = contextMenu::open,
                                modifier =
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(32.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Default.MoreVert,
                                    stringResource(Res.string.more_options_for, item.title),
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            IconButton(
                                onClick = contextMenu::open,
                                modifier =
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(32.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Default.MoreVert,
                                    stringResource(Res.string.more_options_for, item.title),
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                (item as? SongItem)?.let(SongMetadataState::apply)?.title ?: item.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (item is ArtistItem) TextAlign.Center else TextAlign.Start,
                color = if (isCurrentTrack) colorScheme.primary else colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
            )

            val subtitle =
                buildAnnotatedString {
                    when (item) {
                        is SongItem -> {
                            item.artists.forEachIndexed { index, artist ->
                                val link =
                                    artist.id?.let { id ->
                                        LinkAnnotation.Clickable("ARTIST") {
                                            ArtistState.fetchArtistData(id)
                                        }
                                    }
                                if (link != null) {
                                    withLink(link) {
                                        withStyle(
                                            SpanStyle(
                                                textDecoration = if (showActions) TextDecoration.Underline else TextDecoration.None,
                                            ),
                                        ) {
                                            append(artist.name)
                                        }
                                    }
                                } else {
                                    append(artist.name)
                                }

                                if (index < item.artists.lastIndex || item.album != null) {
                                    append(if (index < item.artists.lastIndex) ", " else " • ")
                                }
                            }
                            item.album?.let { album ->
                                val link =
                                    album.id?.let { id ->
                                        LinkAnnotation.Clickable("ALBUM") {
                                            PlaylistAlbumState.fetchAlbumData(id)
                                        }
                                    }
                                if (link != null) {
                                    withLink(link) {
                                        withStyle(
                                            SpanStyle(
                                                textDecoration = if (showActions) TextDecoration.Underline else TextDecoration.None,
                                            ),
                                        ) {
                                            append(
                                                album.name,
                                            )
                                        }
                                    }
                                } else {
                                    append(album.name)
                                }
                            }
                        }

                        is AlbumItem -> {
                            item.artists.forEachIndexed { index, artist ->
                                val link =
                                    artist.id?.let { id ->
                                        LinkAnnotation.Clickable("ARTIST") {
                                            ArtistState.fetchArtistData(id)
                                        }
                                    }
                                if (link != null) {
                                    withLink(link) {
                                        withStyle(
                                            SpanStyle(
                                                textDecoration = if (showActions) TextDecoration.Underline else TextDecoration.None,
                                            ),
                                        ) {
                                            append(
                                                artist.name,
                                            )
                                        }
                                    }
                                } else {
                                    append(artist.name)
                                }
                                if (index < item.artists.lastIndex) append(", ")
                            }
                        }

                        is ArtistItem -> {
                            append(stringResource(Res.string.artist))
                        }

                        is PlaylistItem -> {
                            append(item.author ?: stringResource(Res.string.playlist))
                        }

                        is PodcastItem -> {
                            append(item.author ?: stringResource(Res.string.podcast))
                        }

                        is EpisodeItem -> {
                            append(item.author?.name ?: stringResource(Res.string.episode))
                        }

                        is BrowseItem -> {
                            append(item.subtitle ?: stringResource(Res.string.browse))
                        }
                    }
                }

            if (item is SongItem) {
                SongMetadataRow(item, colorScheme, Modifier.fillMaxWidth())
            } else {
                Text(
                    text = subtitle,
                    style =
                        MaterialTheme.typography.bodyMedium.copy(
                            color = colorScheme.onSurfaceVariant,
                            textAlign = if (item is ArtistItem) TextAlign.Center else TextAlign.Start,
                        ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().basicMarquee(),
                )
            }
        }

        when (item) {
            is SongItem -> {
                SongContextMenu(item, contextMenu.expanded, contextMenu.offset, onDismiss = contextMenu::dismiss)
            }

            is AlbumItem -> {
                AlbumContextMenu(item, expanded = contextMenu.expanded, offset = contextMenu.offset, onDismiss = contextMenu::dismiss)
            }

            is ArtistItem -> {
                ArtistContextMenu(item, contextMenu.expanded, contextMenu.offset, contextMenu::dismiss)
            }

            is PlaylistItem -> {
                PlaylistContextMenu(
                    item,
                    expanded = contextMenu.expanded,
                    offset = contextMenu.offset,
                    onDismiss = contextMenu::dismiss,
                    onRename = onRenamePlaylist?.let { action -> { action(item) } },
                    onDelete = onDeletePlaylist?.let { action -> { action(item) } },
                )
            }

            is PodcastItem -> {
                PodcastContextMenu(item, expanded = contextMenu.expanded, offset = contextMenu.offset, onDismiss = contextMenu::dismiss)
            }

            is EpisodeItem -> {
                EpisodeContextMenu(item, contextMenu.expanded, contextMenu.offset, contextMenu::dismiss)
            }

            else -> {}
        }
    }
}

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
@Composable
fun YTListItem(
    item: YTItem,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    trailingContent: @Composable (() -> Unit)? = null,
    onRenamePlaylist: ((PlaylistItem) -> Unit)? = null,
    onDeletePlaylist: ((PlaylistItem) -> Unit)? = null,
    onClick: () -> Unit,
) {
    val shape = if (item is ArtistItem) artistArtworkShape(item.id) else RoundedCornerShape(ThumbnailCornerRadius)
    val contextMenu = rememberCursorContextMenuState()
    val hoverIS = remember { MutableInteractionSource() }
    val isHovered by hoverIS.collectIsHoveredAsState()
    val isFocused by hoverIS.collectIsFocusedAsState()
    val showActions = isHovered || isFocused
    val iconAlpha by animateFloatAsState(if (showActions) 1f else 0f, label = "iconAlpha")

    val finalOnClick = {
        when (item) {
            is ArtistItem -> ArtistState.fetchArtistData(item.id)
            is PlaylistItem -> PlaylistAlbumState.fetchPlaylistData(item.id, item.thumbnail)
            is AlbumItem -> PlaylistAlbumState.fetchAlbumData(item.id)
            else -> onClick()
        }
    }

    val isCurrentTrack = item is SongItem && PlayerState.currentTrack?.id == item.id

    val thumbnail =
        if (item is ArtistItem) {
            val cacheKey = item.id
            val cached = DiscordRpcState.artistIconCache[cacheKey]
            cached ?: item.thumbnail
        } else {
            item.thumbnail
        }

    val song = item as? SongItem
    val previewThumbnail = song?.previewThumbnailUrl ?: thumbnail
    val listThumbnailModifier = Modifier.songThumbSize(song, ListThumbnailSize)

    if (item is ArtistItem && ArtistState.artistIconSource != ArtistSource.YOUTUBE) {
        LaunchedEffect(item.id, ArtistState.artistIconSource) {
            if (DiscordRpcState.artistIconCache[item.id] == null) {
                ArtistState.fetchArtistIconOnDemand(item.id, item.title, ArtistState.artistIconSource)
            }
        }
    }

    Box(Modifier.cursorContextMenu(contextMenu)) {
        Row(
            modifier =
                modifier
                    .fillMaxWidth()
                    .height(ListItemHeight)
                    .clip(RoundedCornerShape(8.dp))
                    .hoverable(hoverIS)
                    .clickable(
                        interactionSource = hoverIS,
                        indication = LocalIndication.current,
                        onClick = finalOnClick,
                    ).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                AsyncImage(url = previewThumbnail ?: "", modifier = listThumbnailModifier, shape = shape)
                if (isCurrentTrack) {
                    Box(
                        modifier = Modifier.matchParentSize().clip(shape).background(Color.Black.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NowPlayingBars(PlayerState.isPlaying, Color.White, Modifier.size(ListThumbnailSize.times(0.5f)))
                    }
                }

                if (!isCurrentTrack && item is SongItem) {
                    Box(
                        modifier =
                            Modifier
                                .matchParentSize()
                                .alpha(iconAlpha)
                                .clip(shape)
                                .background(Color.Black.copy(alpha = 0.6f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            onClick = {
                                PlayerState.playTrack(item)
                            },
                            shape = CircleShape,
                            color = colorScheme.primaryContainer,
                            modifier = Modifier.size(36.dp),
                            shadowElevation = 0.dp,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    MetrolistIcons.Rounded.PlayArrow,
                                    contentDescription = stringResource(Res.string.play),
                                    tint = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    (item as? SongItem)?.let(SongMetadataState::apply)?.title ?: item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isCurrentTrack) colorScheme.primary else colorScheme.onSurface,
                    modifier = Modifier,
                )

                val subtitle =
                    buildAnnotatedString {
                        when (item) {
                            is SongItem -> {
                                item.artists.forEachIndexed { index, artist ->
                                    val link =
                                        artist.id?.let { id ->
                                            LinkAnnotation.Clickable("ARTIST") {
                                                ArtistState.fetchArtistData(id)
                                            }
                                        }
                                    if (link != null) {
                                        withLink(link) {
                                            withStyle(
                                                SpanStyle(
                                                    textDecoration = if (showActions) TextDecoration.Underline else TextDecoration.None,
                                                ),
                                            ) {
                                                append(artist.name)
                                            }
                                        }
                                    } else {
                                        append(artist.name)
                                    }

                                    if (index < item.artists.lastIndex || item.album != null) {
                                        append(if (index < item.artists.lastIndex) ", " else " • ")
                                    }
                                }
                                item.album?.let { album ->
                                    val link =
                                        album.id?.let { id ->
                                            LinkAnnotation.Clickable("ALBUM") {
                                                PlaylistAlbumState.fetchAlbumData(id)
                                            }
                                        }
                                    if (link != null) {
                                        withLink(link) {
                                            withStyle(
                                                SpanStyle(
                                                    textDecoration = if (showActions) TextDecoration.Underline else TextDecoration.None,
                                                ),
                                            ) {
                                                append(
                                                    album.name,
                                                )
                                            }
                                        }
                                    } else {
                                        append(album.name)
                                    }
                                }
                            }

                            is AlbumItem -> {
                                item.artists.forEachIndexed { index, artist ->
                                    val link =
                                        artist.id?.let { id ->
                                            LinkAnnotation.Clickable("ARTIST") {
                                                ArtistState.fetchArtistData(id)
                                            }
                                        }
                                    if (link != null) {
                                        withLink(link) {
                                            withStyle(
                                                SpanStyle(
                                                    textDecoration = if (showActions) TextDecoration.Underline else TextDecoration.None,
                                                ),
                                            ) {
                                                append(
                                                    artist.name,
                                                )
                                            }
                                        }
                                    } else {
                                        append(artist.name)
                                    }
                                    if (index < item.artists.lastIndex) append(", ")
                                }
                            }

                            is ArtistItem -> {
                                append(stringResource(Res.string.artist))
                            }

                            is PlaylistItem -> {
                                append(item.author ?: stringResource(Res.string.playlist))
                            }

                            is PodcastItem -> {
                                append(item.author ?: stringResource(Res.string.podcast))
                            }

                            is EpisodeItem -> {
                                append(item.author?.name ?: stringResource(Res.string.episode))
                            }

                            is BrowseItem -> {
                                append(item.subtitle ?: stringResource(Res.string.browse))
                            }
                        }
                    }

                if (item is SongItem) {
                    SongMetadataRow(item, colorScheme)
                } else {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(color = colorScheme.onSurfaceVariant),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.basicMarquee(),
                    )
                }
            }

            IconButton(
                onClick = contextMenu::open,
                modifier = Modifier.alpha(iconAlpha).size(48.dp),
            ) {
                Icon(
                    MetrolistIcons.Default.MoreVert,
                    stringResource(Res.string.more_options_for, item.title),
                    tint = colorScheme.onSurfaceVariant,
                )
            }
        }

        if (trailingContent != null) {
            Box(Modifier.align(Alignment.CenterEnd).padding(end = 48.dp)) {
                trailingContent()
            }
        }

        when (item) {
            is SongItem -> {
                SongContextMenu(item, contextMenu.expanded, contextMenu.offset, onDismiss = contextMenu::dismiss)
            }

            is AlbumItem -> {
                AlbumContextMenu(item, expanded = contextMenu.expanded, offset = contextMenu.offset, onDismiss = contextMenu::dismiss)
            }

            is ArtistItem -> {
                ArtistContextMenu(item, contextMenu.expanded, contextMenu.offset, contextMenu::dismiss)
            }

            is PlaylistItem -> {
                PlaylistContextMenu(
                    item,
                    expanded = contextMenu.expanded,
                    offset = contextMenu.offset,
                    onDismiss = contextMenu::dismiss,
                    onRename = onRenamePlaylist?.let { action -> { action(item) } },
                    onDelete = onDeletePlaylist?.let { action -> { action(item) } },
                )
            }

            is PodcastItem -> {
                PodcastContextMenu(item, expanded = contextMenu.expanded, offset = contextMenu.offset, onDismiss = contextMenu::dismiss)
            }

            is EpisodeItem -> {
                EpisodeContextMenu(item, contextMenu.expanded, contextMenu.offset, contextMenu::dismiss)
            }

            else -> {}
        }
    }
}

@Composable
fun ArtistSongListItem(
    song: SongItem,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = false,
    onClick: () -> Unit,
) {
    val effectiveSong = SongMetadataState.apply(song)
    val contextMenu = rememberCursorContextMenuState()
    val hoverIS = remember { MutableInteractionSource() }
    val isHovered by hoverIS.collectIsHoveredAsState()
    val isFocused by hoverIS.collectIsFocusedAsState()
    val showActions = isHovered || isFocused

    Box(Modifier.cursorContextMenu(contextMenu)) {
        Row(
            modifier =
                modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .hoverable(hoverIS)
                    .clickable(interactionSource = hoverIS, indication = LocalIndication.current, onClick = onClick)
                    .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 1. Thumbnail + Title
            Box(modifier = Modifier.size(40.dp)) {
                AsyncImage(
                    url = song.thumbnail ?: "",
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp)),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                )
                if (isCurrent) {
                    Box(
                        modifier = Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NowPlayingBars(PlayerState.isPlaying, Color.White, Modifier.size(20.dp))
                    }
                }
            }

            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = effectiveSong.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isCurrent) colorScheme.primary else colorScheme.onSurface,
                )
                if (song.isExplicit) {
                    ExplicitBadge(Modifier.padding(top = 2.dp))
                }
            }

            // 2. Artist Link
            Box(modifier = Modifier.weight(0.7f).padding(horizontal = 8.dp)) {
                val artistsText =
                    buildAnnotatedString {
                        effectiveSong.artists.forEachIndexed { index, artist ->
                            val link =
                                artist.id?.let { id ->
                                    LinkAnnotation.Clickable("ARTIST") { ArtistState.fetchArtistData(id) }
                                }
                            if (link != null) {
                                withLink(link) {
                                    withStyle(
                                        SpanStyle(
                                            textDecoration =
                                                if (showActions) TextDecoration.Underline else TextDecoration.None,
                                        ),
                                    ) {
                                        append(artist.name)
                                    }
                                }
                            } else {
                                append(artist.name)
                            }
                            if (index < effectiveSong.artists.lastIndex) append(", ")
                        }
                    }
                Text(
                    text = artistsText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // 3. Plays
            Box(modifier = Modifier.weight(0.4f).padding(horizontal = 8.dp)) {
                song.playCountText?.let {
                    FittingText(
                        text = it,
                        compactText = it.withoutPlaybackCountLabel(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 4. Album Link
            Box(modifier = Modifier.weight(0.8f).padding(horizontal = 8.dp)) {
                song.album?.let { album ->
                    val albumText =
                        buildAnnotatedString {
                            val link =
                                album.id?.let { id ->
                                    LinkAnnotation.Clickable("ALBUM") { PlaylistAlbumState.fetchAlbumData(id) }
                                }
                            if (link != null) {
                                withLink(link) {
                                    withStyle(
                                        SpanStyle(
                                            textDecoration =
                                                if (showActions) TextDecoration.Underline else TextDecoration.None,
                                        ),
                                    ) {
                                        append(album.name)
                                    }
                                }
                            } else {
                                append(album.name)
                            }
                        }
                    Text(
                        text = albumText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 5. Like button
            val isLiked = PlayerState.isLiked(song.id)
            IconButton(
                onClick = { PlayerState.toggleLike(song) },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(Res.string.action_like),
                    tint = if (isLiked) colorScheme.primary else colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }

            // More options
            IconButton(
                onClick = contextMenu::open,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(MetrolistIcons.Default.MoreVert, stringResource(Res.string.more), tint = colorScheme.onSurfaceVariant)
            }
        }

        SongContextMenu(song, contextMenu.expanded, contextMenu.offset, onDismiss = contextMenu::dismiss)
    }
}

private fun formatListDuration(seconds: Long): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return "%d:%02d".format(mins, secs)
}
