@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.edit_playlist
import com.metrolist.shared.generated.resources.edit_playlist_cover
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.playback.retainPlaybackKeyFocus
import com.metrolist.shared.ui.theme.uiEnhanced
import com.metrolist.shared.utils.highResolutionArtworkUrl
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun PlaylistHeader(
    playlist: PlaylistItem?,
    onEdit: (() -> Unit)? = null,
    cover: DrawableResource? = null,
    previewThumbnail: String? = null,
    isWide: Boolean,
    modifier: Modifier = Modifier,
    songCountLabel: String,
    onAuthorClick: ((String) -> Unit)? = null,
    fallbackIcon: ImageVector? = null,
    isMedium: Boolean = false,
    onEditCover: (() -> Unit)? = null,
    mediumArtworkSize: Dp = 160.dp,
    titleModifier: Modifier = Modifier,
    actions: @Composable (() -> Unit)? = null,
) {
    Box(modifier) {
        when {
            isWide -> {
                PlaylistHeaderWide(
                    playlist = playlist,
                    onEdit = onEdit,
                    cover = cover ?: playlist?.let(::libraryCover),
                    previewThumbnail = previewThumbnail,
                    songCountLabel = songCountLabel,
                    onAuthorClick = onAuthorClick,
                    fallbackIcon = fallbackIcon,
                    onEditCover = onEditCover,
                    actions = actions,
                )
            }

            isMedium -> {
                PlaylistHeaderMedium(
                    playlist = playlist,
                    onEdit = onEdit,
                    cover = cover ?: playlist?.let(::libraryCover),
                    previewThumbnail = previewThumbnail,
                    songCountLabel = songCountLabel,
                    onAuthorClick = onAuthorClick,
                    fallbackIcon = fallbackIcon,
                    onEditCover = onEditCover,
                    artworkSize = mediumArtworkSize,
                    titleModifier = titleModifier,
                    actions = actions,
                )
            }

            else -> {
                PlaylistHeaderCompact(
                    playlist = playlist,
                    onEdit = onEdit,
                    cover = cover ?: playlist?.let(::libraryCover),
                    previewThumbnail = previewThumbnail,
                    songCountLabel = songCountLabel,
                    onAuthorClick = onAuthorClick,
                    fallbackIcon = fallbackIcon,
                    onEditCover = onEditCover,
                    titleModifier = titleModifier,
                    actions = actions,
                )
            }
        }
    }
}

@Composable
fun PlaylistHeaderMedium(
    playlist: PlaylistItem?,
    onEdit: (() -> Unit)? = null,
    cover: DrawableResource? = null,
    previewThumbnail: String? = null,
    songCountLabel: String,
    onAuthorClick: ((String) -> Unit)? = null,
    fallbackIcon: ImageVector?,
    modifier: Modifier = Modifier,
    onEditCover: (() -> Unit)? = null,
    artworkSize: Dp = 160.dp,
    titleModifier: Modifier = Modifier,
    actions: @Composable (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = CollectionHeaderHorizontalPadding, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                if (cover != null) {
                    Image(painterResource(cover), null, Modifier.size(artworkSize).clip(RoundedCornerShape(uiEnhanced(8.dp, 16.dp))))
                } else if (!playlist?.customThumbnail.isNullOrBlank()) {
                    PlaylistCoverImage(
                        url = playlist.customThumbnail,
                        modifier = Modifier.size(artworkSize).clip(RoundedCornerShape(16.dp)),
                    )
                } else if (playlist?.isLocal == true) {
                    LocalPlaylistArtwork(
                        playlist.artworkThumbnails,
                        Modifier.size(artworkSize).clip(RoundedCornerShape(uiEnhanced(8.dp, 16.dp))),
                        fallbackUrl = playlist.thumbnail,
                    )
                } else if (playlist?.thumbnail.isNullOrBlank() && fallbackIcon != null) {
                    Surface(
                        modifier = Modifier.size(artworkSize),
                        shape = RoundedCornerShape(uiEnhanced(8.dp, 16.dp)),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                fallbackIcon,
                                contentDescription = null,
                                modifier = Modifier.size(artworkSize * 0.4f),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    PlaylistCoverImage(
                        url = playlist?.thumbnail?.let(::highResolutionArtworkUrl),
                        previewUrl = previewThumbnail,
                        modifier = Modifier.size(artworkSize).clip(RoundedCornerShape(16.dp)),
                    )
                }
                if (onEditCover != null) {
                    FilledTonalIconButton(
                        onClick = onEditCover,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).size(36.dp),
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(MetrolistIcons.Default.Edit, contentDescription = stringResource(Res.string.edit_playlist_cover))
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PlaylistTitleAndDescription(
                    playlist,
                    MaterialTheme.typography.headlineSmallEmphasized,
                    onEdit,
                    songCountLabel,
                    onAuthorClick,
                    titleModifier,
                )
            }
        }
        actions?.let {
            Spacer(Modifier.height(16.dp))
            it()
        }
    }
}

@Composable
private fun PlaylistHeaderCompact(
    playlist: PlaylistItem?,
    onEdit: (() -> Unit)? = null,
    cover: DrawableResource? = null,
    previewThumbnail: String? = null,
    songCountLabel: String,
    onAuthorClick: ((String) -> Unit)? = null,
    fallbackIcon: ImageVector?,
    onEditCover: (() -> Unit)? = null,
    titleModifier: Modifier = Modifier,
    actions: @Composable (() -> Unit)? = null,
) {
    val coverShape = collectionCoverShape()
    val coverModifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(coverShape)
    val hasCover =
        cover != null ||
            !playlist?.customThumbnail.isNullOrBlank() ||
            playlist?.isLocal == true ||
            (playlist?.thumbnail.isNullOrBlank() && fallbackIcon != null) ||
            !playlist?.thumbnail.isNullOrBlank()

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = CollectionHeaderHorizontalPadding)
                .padding(top = 8.dp, bottom = 8.dp),
    ) {
        Box {
            if (cover != null) {
                Image(painterResource(cover), null, coverModifier)
            } else if (!playlist?.customThumbnail.isNullOrBlank()) {
                PlaylistCoverImage(url = playlist.customThumbnail, modifier = coverModifier)
            } else if (playlist?.isLocal == true) {
                LocalPlaylistArtwork(playlist.artworkThumbnails, coverModifier, fallbackUrl = playlist.thumbnail)
            } else if (playlist?.thumbnail.isNullOrBlank() && fallbackIcon != null) {
                Surface(
                    modifier = coverModifier,
                    shape = coverShape,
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
            } else if (!playlist?.thumbnail.isNullOrBlank()) {
                PlaylistCoverImage(
                    url = highResolutionArtworkUrl(playlist.thumbnail),
                    modifier = coverModifier,
                    previewUrl = previewThumbnail,
                )
            }
            if (onEditCover != null &&
                (
                    cover != null || !playlist?.customThumbnail.isNullOrBlank() || playlist?.isLocal == true ||
                        !playlist?.thumbnail.isNullOrBlank()
                )
            ) {
                FilledTonalIconButton(
                    onClick = onEditCover,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(MetrolistIcons.Default.Edit, contentDescription = stringResource(Res.string.edit_playlist_cover))
                }
            }
        }
        Spacer(Modifier.height(if (hasCover) 16.dp else 8.dp))

        CollectionInfoCard {
            PlaylistTitleAndDescription(
                playlist,
                MaterialTheme.typography.headlineMediumEmphasized.copy(lineHeight = 32.sp),
                onEdit,
                songCountLabel,
                onAuthorClick,
                titleModifier,
            )
        }
        actions?.let {
            Spacer(Modifier.height(16.dp))
            it()
        }
    }
}

@Composable
private fun PlaylistHeaderWide(
    playlist: PlaylistItem?,
    onEdit: (() -> Unit)? = null,
    cover: DrawableResource? = null,
    previewThumbnail: String? = null,
    songCountLabel: String,
    onAuthorClick: ((String) -> Unit)? = null,
    fallbackIcon: ImageVector?,
    onEditCover: (() -> Unit)? = null,
    actions: @Composable (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start,
    ) {
        Box {
            if (cover != null) {
                Image(
                    painterResource(cover),
                    null,
                    Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(uiEnhanced(8.dp, 16.dp))),
                )
            } else if (!playlist?.customThumbnail.isNullOrBlank()) {
                PlaylistCoverImage(
                    url = playlist.customThumbnail,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(uiEnhanced(8.dp, 16.dp))),
                )
            } else if (playlist?.isLocal == true) {
                LocalPlaylistArtwork(
                    playlist.artworkThumbnails,
                    Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(uiEnhanced(8.dp, 16.dp))),
                    fallbackUrl = playlist.thumbnail,
                )
            } else if (playlist?.thumbnail.isNullOrBlank() && fallbackIcon != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    shape = RoundedCornerShape(uiEnhanced(8.dp, 16.dp)),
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
                PlaylistCoverImage(
                    url = playlist?.thumbnail?.let(::highResolutionArtworkUrl),
                    previewUrl = previewThumbnail,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(uiEnhanced(8.dp, 16.dp))),
                )
            }
            if (onEditCover != null) {
                FilledTonalIconButton(
                    onClick = onEditCover,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(MetrolistIcons.Default.Edit, contentDescription = stringResource(Res.string.edit_playlist_cover))
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        PlaylistTitleAndDescription(playlist, MaterialTheme.typography.displaySmallEmphasized, onEdit, songCountLabel, onAuthorClick)

        actions?.let {
            Spacer(Modifier.height(32.dp))
            it()
        }
    }
}

@Composable
private fun PlaylistTitleAndDescription(
    playlist: PlaylistItem?,
    style: TextStyle,
    onEdit: (() -> Unit)?,
    metadataLabel: String,
    onAuthorClick: ((String) -> Unit)?,
    titleModifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ExpandablePlaylistTitle(
                title = playlist?.title.orEmpty(),
                style = style,
                playlistId = playlist?.id,
                modifier = Modifier.weight(1f).then(titleModifier),
            )
            if (onEdit != null) {
                IconButton(onClick = onEdit, shapes = IconButtonDefaults.shapes()) {
                    Icon(MetrolistIcons.Default.Edit, contentDescription = stringResource(Res.string.edit_playlist))
                }
            }
        }
        playlist?.author?.takeIf(String::isNotBlank)?.let { author ->
            val authorId = playlist.authorId
            val clickable =
                if (authorId != null && onAuthorClick != null) {
                    Modifier.clickable(role = Role.Button) { onAuthorClick(authorId) }
                } else {
                    Modifier
                }
            Row(
                modifier = clickable,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                playlist.authorThumbnail?.let { thumbnail ->
                    AsyncImage(url = thumbnail, modifier = Modifier.size(24.dp).clip(CircleShape))
                }
                Text(
                    text = author,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (metadataLabel.isNotBlank()) {
            Text(
                text = metadataLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val description = playlist?.description
        // The description arrives after the header; grow into it instead of snapping the list down.
        AnimatedVisibility(
            visible = !description.isNullOrBlank(),
            enter =
                expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
            exit =
                shrinkVertically(
                    MaterialTheme.motionScheme.defaultSpatialSpec(),
                ) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        ) {
            SelectionContainer(modifier = Modifier.retainPlaybackKeyFocus()) {
                Text(description.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ExpandablePlaylistTitle(
    title: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    playlistId: String? = null,
    collapsedMaxLines: Int = 2,
) {
    var isExpanded by remember(playlistId, title) { mutableStateOf(false) }
    var canExpand by remember(playlistId, title) { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Text(
        text = title,
        style = style,
        maxLines = if (isExpanded) Int.MAX_VALUE else collapsedMaxLines,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layoutResult ->
            canExpand = layoutResult.hasVisualOverflow || layoutResult.lineCount > collapsedMaxLines
        },
        modifier =
            modifier
                .animateContentSize()
                .border(
                    width = if (isFocused) 3.dp else 0.dp,
                    color = if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shape = RoundedCornerShape(8.dp),
                ).then(
                    if (canExpand || isExpanded) {
                        Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Button,
                        ) {
                            isExpanded = !isExpanded
                        }
                    } else {
                        Modifier
                    },
                ),
    )
}
