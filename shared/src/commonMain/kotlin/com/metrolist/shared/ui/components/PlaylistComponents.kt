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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.edit_playlist
import com.metrolist.shared.generated.resources.edit_playlist_cover
import com.metrolist.shared.generated.resources.logo
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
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
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onDownload: (() -> Unit)? = null,
    playLabel: String,
    shuffleLabel: String,
    songCountLabel: String,
    fallbackIcon: ImageVector? = null,
    isMedium: Boolean = false,
    isFavorite: Boolean = false,
    onFavorite: (() -> Unit)? = null,
    isSearchOpen: Boolean = false,
    onToggleSearch: () -> Unit = {},
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    isSearchAvailable: Boolean = true,
    onMoreOptions: (() -> Unit)? = null,
    onEditCover: (() -> Unit)? = null,
) {
    when {
        isWide -> {
            PlaylistHeaderWide(
                playlist = playlist,
                onEdit = onEdit,
                cover = cover,
                previewThumbnail = previewThumbnail,
                onPlayAll = onPlayAll,
                onShuffle = onShuffle,
                onDownload = onDownload,
                playLabel = playLabel,
                shuffleLabel = shuffleLabel,
                songCountLabel = songCountLabel,
                fallbackIcon = fallbackIcon,
                isFavorite = isFavorite,
                onFavorite = onFavorite,
                isSearchOpen = isSearchOpen,
                onToggleSearch = onToggleSearch,
                searchQuery = searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                isSearchAvailable = isSearchAvailable,
                onMoreOptions = onMoreOptions,
                onEditCover = onEditCover,
            )
        }

        isMedium -> {
            PlaylistHeaderMedium(
                playlist = playlist,
                onEdit = onEdit,
                cover = cover,
                previewThumbnail = previewThumbnail,
                onPlayAll = onPlayAll,
                onShuffle = onShuffle,
                onDownload = onDownload,
                playLabel = playLabel,
                shuffleLabel = shuffleLabel,
                songCountLabel = songCountLabel,
                fallbackIcon = fallbackIcon,
                isFavorite = isFavorite,
                onFavorite = onFavorite,
                isSearchOpen = isSearchOpen,
                onToggleSearch = onToggleSearch,
                searchQuery = searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                isSearchAvailable = isSearchAvailable,
                onMoreOptions = onMoreOptions,
                onEditCover = onEditCover,
            )
        }

        else -> {
            PlaylistHeaderCompact(
                playlist = playlist,
                onEdit = onEdit,
                cover = cover,
                previewThumbnail = previewThumbnail,
                onPlayAll = onPlayAll,
                onShuffle = onShuffle,
                onDownload = onDownload,
                playLabel = playLabel,
                shuffleLabel = shuffleLabel,
                songCountLabel = songCountLabel,
                fallbackIcon = fallbackIcon,
                isFavorite = isFavorite,
                onFavorite = onFavorite,
                isSearchOpen = isSearchOpen,
                onToggleSearch = onToggleSearch,
                searchQuery = searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                isSearchAvailable = isSearchAvailable,
                onMoreOptions = onMoreOptions,
                onEditCover = onEditCover,
            )
        }
    }
}

@Composable
fun PlaylistHeaderMedium(
    playlist: PlaylistItem?,
    onEdit: (() -> Unit)? = null,
    cover: DrawableResource? = null,
    previewThumbnail: String? = null,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onDownload: (() -> Unit)? = null,
    playLabel: String,
    shuffleLabel: String,
    songCountLabel: String,
    fallbackIcon: ImageVector?,
    isFavorite: Boolean,
    onFavorite: (() -> Unit)?,
    modifier: Modifier = Modifier,
    isSearchOpen: Boolean = false,
    onToggleSearch: () -> Unit = {},
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    isSearchAvailable: Boolean = true,
    onMoreOptions: (() -> Unit)? = null,
    onEditCover: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                if (cover != null) {
                    Image(painterResource(cover), null, Modifier.size(160.dp).clip(RoundedCornerShape(uiEnhanced(8.dp, 16.dp))))
                } else if (!playlist?.customThumbnail.isNullOrBlank()) {
                    AsyncImage(
                        url = playlist.customThumbnail,
                        modifier = Modifier.size(160.dp).clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop,
                    )
                } else if (playlist?.isLocal == true) {
                    Image(
                        painterResource(Res.drawable.logo),
                        null,
                        Modifier.size(160.dp).clip(RoundedCornerShape(uiEnhanced(8.dp, 16.dp))),
                        contentScale = ContentScale.Crop,
                    )
                } else if (playlist?.thumbnail.isNullOrBlank() && fallbackIcon != null) {
                    Surface(
                        modifier = Modifier.size(160.dp),
                        shape = RoundedCornerShape(uiEnhanced(8.dp, 16.dp)),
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
                        url = playlist?.thumbnail?.let(::highResolutionArtworkUrl),
                        previewUrl = previewThumbnail,
                        modifier = Modifier.size(160.dp).clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop,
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
                PlaylistTitleAndDescription(playlist, MaterialTheme.typography.headlineSmall, onEdit)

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
            }
        }

        Spacer(Modifier.height(16.dp))

        MediaHeaderActions(
            onPlayAll = onPlayAll,
            onShuffle = onShuffle,
            onDownload = onDownload,
            playLabel = playLabel,
            shuffleLabel = shuffleLabel,
            buttonHeight = 40.dp,
            wrapContent = true,
            isFavorite = isFavorite,
            onFavorite = onFavorite,
            isSearchOpen = isSearchOpen,
            onToggleSearch = onToggleSearch,
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            isSearchAvailable = isSearchAvailable,
            onMoreOptions = onMoreOptions,
        )
    }
}

@Composable
private fun PlaylistHeaderCompact(
    playlist: PlaylistItem?,
    onEdit: (() -> Unit)? = null,
    cover: DrawableResource? = null,
    previewThumbnail: String? = null,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onDownload: (() -> Unit)? = null,
    playLabel: String,
    shuffleLabel: String,
    songCountLabel: String,
    fallbackIcon: ImageVector?,
    isFavorite: Boolean,
    onFavorite: (() -> Unit)?,
    isSearchOpen: Boolean = false,
    onToggleSearch: () -> Unit = {},
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    isSearchAvailable: Boolean = true,
    onMoreOptions: (() -> Unit)? = null,
    onEditCover: (() -> Unit)? = null,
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
                AsyncImage(
                    url = playlist.customThumbnail,
                    modifier = coverModifier,
                    contentScale = ContentScale.Crop,
                )
            } else if (playlist?.isLocal == true) {
                LocalPlaylistArtwork(playlist.artworkThumbnails, coverModifier)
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
                AsyncImage(
                    url = highResolutionArtworkUrl(playlist.thumbnail),
                    previewUrl = previewThumbnail,
                    modifier = coverModifier,
                    contentScale = ContentScale.Crop,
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
            // The edit action lives in the action row, so the title block never shows its own edit button.
            PlaylistTitleAndDescription(playlist, MaterialTheme.typography.headlineMedium.copy(lineHeight = 32.sp), null)

            if (songCountLabel.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = songCountLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(16.dp))

            MediaHeaderActions(
                buttonHeight = 40.dp,
                onPlayAll = onPlayAll,
                onShuffle = onShuffle,
                onDownload = onDownload,
                playLabel = playLabel,
                shuffleLabel = shuffleLabel,
                isFavorite = isFavorite,
                onFavorite = onFavorite,
                isSearchOpen = isSearchOpen,
                onToggleSearch = onToggleSearch,
                searchQuery = searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                isSearchAvailable = isSearchAvailable,
                onMoreOptions = onMoreOptions,
                onEdit = onEdit,
            )
        }
    }
}

@Composable
private fun PlaylistHeaderWide(
    playlist: PlaylistItem?,
    onEdit: (() -> Unit)? = null,
    cover: DrawableResource? = null,
    previewThumbnail: String? = null,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onDownload: (() -> Unit)? = null,
    playLabel: String,
    shuffleLabel: String,
    songCountLabel: String,
    fallbackIcon: ImageVector?,
    isFavorite: Boolean,
    onFavorite: (() -> Unit)?,
    isSearchOpen: Boolean = false,
    onToggleSearch: () -> Unit = {},
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    isSearchAvailable: Boolean = true,
    onMoreOptions: (() -> Unit)? = null,
    onEditCover: (() -> Unit)? = null,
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
                AsyncImage(
                    url = playlist.customThumbnail,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(uiEnhanced(8.dp, 16.dp))),
                    contentScale = ContentScale.Crop,
                )
            } else if (playlist?.isLocal == true) {
                Image(
                    painterResource(Res.drawable.logo),
                    null,
                    Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(uiEnhanced(8.dp, 16.dp))),
                    contentScale = ContentScale.Crop,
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
                AsyncImage(
                    url = playlist?.thumbnail?.let(::highResolutionArtworkUrl),
                    previewUrl = previewThumbnail,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(uiEnhanced(8.dp, 16.dp))),
                    contentScale = ContentScale.Crop,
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

        PlaylistTitleAndDescription(playlist, MaterialTheme.typography.displaySmall, onEdit)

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

        MediaHeaderActions(
            onPlayAll = onPlayAll,
            onShuffle = onShuffle,
            onDownload = onDownload,
            playLabel = playLabel,
            shuffleLabel = shuffleLabel,
            isFavorite = isFavorite,
            onFavorite = onFavorite,
            isSearchOpen = isSearchOpen,
            onToggleSearch = onToggleSearch,
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            isSearchAvailable = isSearchAvailable,
            onMoreOptions = onMoreOptions,
        )
    }
}

@Composable
private fun PlaylistTitleAndDescription(
    playlist: PlaylistItem?,
    style: TextStyle,
    onEdit: (() -> Unit)?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ExpandablePlaylistTitle(
                title = playlist?.title.orEmpty(),
                style = style,
                playlistId = playlist?.id,
                modifier = Modifier.weight(1f),
            )
            if (onEdit != null) {
                IconButton(onClick = onEdit, shapes = IconButtonDefaults.shapes()) {
                    Icon(MetrolistIcons.Default.Edit, contentDescription = stringResource(Res.string.edit_playlist))
                }
            }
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
            SelectionContainer {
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
        fontWeight = FontWeight.Bold,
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
