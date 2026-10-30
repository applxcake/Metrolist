/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.android.ui.menu

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.ui.component.Material3CardItem
import com.metrolist.android.ui.component.Material3CardsGroup
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_download
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.add_to_playlist
import com.metrolist.shared.generated.resources.add_to_queue
import com.metrolist.shared.generated.resources.add_to_queue_desc
import com.metrolist.shared.generated.resources.details
import com.metrolist.shared.generated.resources.details_desc
import com.metrolist.shared.generated.resources.dislike_song
import com.metrolist.shared.generated.resources.download_desc
import com.metrolist.shared.generated.resources.listen_together
import com.metrolist.shared.generated.resources.play_next
import com.metrolist.shared.generated.resources.play_next_desc
import com.metrolist.shared.generated.resources.refetch
import com.metrolist.shared.generated.resources.refetch_desc
import com.metrolist.shared.generated.resources.remove_dislike
import com.metrolist.shared.generated.resources.remove_from_queue
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.start_radio
import com.metrolist.shared.generated.resources.unlike
import com.metrolist.shared.generated.resources.view_album
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.artistNavigationMenuAction
import com.metrolist.shared.ui.theme.uiEnhanced
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueMenu(
    songTitle: String,
    artistName: String,
    artists: List<ArtistTiny>,
    albumName: String?,
    duration: String?,
    thumbnailUrl: String?,
    isLiked: Boolean,
    onDismiss: () -> Unit,
    onStartRadio: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onGoToAlbum: (() -> Unit)? = null,
    onGoToArtist: ((String) -> Unit)? = null,
    onLike: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onAltShare: (() -> Unit)? = null,
    onRefetch: (() -> Unit)? = null,
    onShowInfo: (() -> Unit)? = null,
    onRemoveFromQueue: (() -> Unit)? = null,
    onNavigateToListenTogether: (() -> Unit)? = null,
    isDisliked: Boolean = false,
    onDislike: (() -> Unit)? = null,
) {
    val artistAction = artistNavigationMenuAction(artists, onGoToArtist, onDismiss)
    MediaMenuBottomSheet(
        onDismissRequest = onDismiss,
        scrollContent = false,
    ) {
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            // Header with song info
            item {
                QueueMenuHeader(
                    songTitle = songTitle,
                    artistName = artistName,
                    duration = duration,
                    thumbnailUrl = thumbnailUrl,
                    isLiked = isLiked,
                    onLike = onLike,
                )
            }

            // Primary Action Grid
            if (onStartRadio != null || onAddToPlaylist != null || onShare != null) {
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        onStartRadio?.let { action ->
                            QueueMenuActionButton(
                                modifier = Modifier.weight(1f),
                                icon = MetrolistIcons.Outlined.Sensors,
                                title = stringResource(Res.string.start_radio),
                                onClick = {
                                    action()
                                    onDismiss()
                                },
                            )
                        }
                        onAddToPlaylist?.let { action ->
                            QueueMenuActionButton(
                                modifier = Modifier.weight(1f),
                                icon = MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                                title = stringResource(Res.string.add_to_playlist),
                                onClick = {
                                    action()
                                    onDismiss()
                                },
                            )
                        }
                        onShare?.let { action ->
                            QueueMenuActionButton(
                                modifier = Modifier.weight(1f),
                                icon = MetrolistIcons.Outlined.Share,
                                title = stringResource(Res.string.share),
                                onClick = {
                                    action()
                                    onDismiss()
                                },
                                onLongClick =
                                    onAltShare?.let { alt ->
                                        {
                                            alt()
                                            onDismiss()
                                        }
                                    },
                            )
                        }
                    }
                }
            }

            // Queue actions
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Material3CardsGroup(
                    items =
                        listOfNotNull(
                            onDislike?.let { action ->
                                Material3CardItem(
                                    icon = if (isDisliked) MetrolistIcons.Filled.ThumbDown else MetrolistIcons.Outlined.ThumbDown,
                                    title = {
                                        Text(
                                            stringResource(if (isDisliked) Res.string.remove_dislike else Res.string.dislike_song),
                                        )
                                    },
                                    onClick = {
                                        action()
                                        onDismiss()
                                    },
                                )
                            },
                            onRemoveFromQueue?.let { action ->
                                Material3CardItem(
                                    icon = MetrolistIcons.Outlined.Delete,
                                    title = { Text(stringResource(Res.string.remove_from_queue)) },
                                    onClick = {
                                        action()
                                        onDismiss()
                                    },
                                )
                            },
                            onPlayNext?.let { action ->
                                Material3CardItem(
                                    icon = MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                                    title = { Text(stringResource(Res.string.play_next)) },
                                    description = { Text(stringResource(Res.string.play_next_desc)) },
                                    onClick = {
                                        action()
                                        onDismiss()
                                    },
                                )
                            },
                            onAddToQueue?.let { action ->
                                Material3CardItem(
                                    icon = MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                                    title = { Text(stringResource(Res.string.add_to_queue)) },
                                    description = { Text(stringResource(Res.string.add_to_queue_desc)) },
                                    onClick = {
                                        action()
                                        onDismiss()
                                    },
                                )
                            },
                        ),
                )
            }

            // Download
            if (onDownload != null) {
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Material3CardsGroup(
                        items =
                            listOf(
                                Material3CardItem(
                                    icon = MetrolistIcons.Outlined.Download,
                                    title = { Text(stringResource(Res.string.action_download)) },
                                    description = { Text(stringResource(Res.string.download_desc)) },
                                    onClick = {
                                        onDownload()
                                        onDismiss()
                                    },
                                ),
                            ),
                    )
                }
            }

            if (onNavigateToListenTogether != null) {
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Material3CardsGroup(
                        items =
                            listOf(
                                Material3CardItem(
                                    icon = MetrolistIcons.Outlined.Group,
                                    title = { Text(stringResource(Res.string.listen_together)) },
                                    onClick = {
                                        onNavigateToListenTogether()
                                        onDismiss()
                                    },
                                ),
                            ),
                    )
                }
            }

            // Navigation
            if (artistAction != null || (onGoToAlbum != null && !albumName.isNullOrBlank())) {
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Material3CardsGroup(
                        items =
                            buildList {
                                artistAction?.let { action ->
                                    add(
                                        Material3CardItem(
                                            icon = action.icon,
                                            title = { Text(action.title) },
                                            description = action.description?.let { description -> { Text(description) } },
                                            onClick = action.onClick,
                                        ),
                                    )
                                }
                                onGoToAlbum?.let { action ->
                                    albumName?.takeIf { it.isNotBlank() }?.let {
                                        add(
                                            Material3CardItem(
                                                icon = MetrolistIcons.Outlined.Album,
                                                title = { Text(stringResource(Res.string.view_album)) },
                                                description = { Text(it) },
                                                onClick = {
                                                    action()
                                                    onDismiss()
                                                },
                                            ),
                                        )
                                    }
                                }
                            },
                    )
                }
            }

            // Refetch and Details
            if (onRefetch != null || onShowInfo != null) {
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Material3CardsGroup(
                        items =
                            listOfNotNull(
                                onRefetch?.let { action ->
                                    Material3CardItem(
                                        icon = MetrolistIcons.Outlined.Refresh,
                                        title = { Text(stringResource(Res.string.refetch)) },
                                        description = { Text(stringResource(Res.string.refetch_desc)) },
                                        onClick = {
                                            action()
                                            onDismiss()
                                        },
                                    )
                                },
                                onShowInfo?.let { action ->
                                    Material3CardItem(
                                        icon = MetrolistIcons.Outlined.Info,
                                        title = { Text(stringResource(Res.string.details)) },
                                        description = { Text(stringResource(Res.string.details_desc)) },
                                        onClick = {
                                            action()
                                            onDismiss()
                                        },
                                    )
                                },
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueMenuHeader(
    songTitle: String,
    artistName: String,
    duration: String?,
    thumbnailUrl: String?,
    isLiked: Boolean,
    onLike: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        thumbnailUrl?.let {
            AsyncImage(
                url = it,
                contentDescription = null,
                modifier =
                    Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(uiEnhanced(4.dp, 8.dp))),
                contentScale = ContentScale.Crop,
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = songTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            val subtitle =
                buildString {
                    append(artistName)
                    if (duration != null) {
                        append(" \u2022 ")
                        append(duration)
                    }
                }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        onLike?.let { action ->
            IconButton(onClick = action, shapes = IconButtonDefaults.shapes()) {
                Icon(
                    imageVector = if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(if (isLiked) Res.string.unlike else Res.string.action_like),
                    tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QueueMenuActionButton(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val shape = RoundedCornerShape(20.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier =
            modifier
                .semantics { role = Role.Button }
                .clip(shape)
                .then(
                    if (onLongClick != null) {
                        Modifier.combinedClickable(
                            onClick = onClick,
                            onLongClick = {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongClick()
                            },
                        )
                    } else {
                        Modifier.clickable(onClick = onClick)
                    },
                ),
    ) {
        Column(
            modifier = Modifier.padding(top = 14.dp, start = 12.dp, bottom = 14.dp, end = 12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                icon,
                contentDescription = null,
            )

            Spacer(Modifier.height(4.dp))

            Text(
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
                fontSize = 12.sp,
                text = title,
            )
        }
    }
}
