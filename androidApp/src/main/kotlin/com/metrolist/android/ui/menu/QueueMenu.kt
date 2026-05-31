/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.menu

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.android.R
import com.metrolist.android.ui.component.Material3CardItem
import com.metrolist.android.ui.component.Material3CardsGroup

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueMenu(
    songTitle: String,
    artistName: String,
    albumName: String?,
    duration: String?,
    thumbnailUrl: String?,
    isLiked: Boolean,
    onDismiss: () -> Unit,
    onStartRadio: () -> Unit = {},
    onAddToPlaylist: () -> Unit = {},
    onPlayNext: () -> Unit = {},
    onAddToQueue: () -> Unit = {},
    onDownload: () -> Unit = {},
    onGoToAlbum: () -> Unit = {},
    onGoToArtist: () -> Unit = {},
    onLike: () -> Unit = {},
    onShare: () -> Unit = {},
    onRefetch: () -> Unit = {},
    onShowInfo: () -> Unit = {},
    onRemoveFromQueue: () -> Unit = {},
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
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
                    onLike = {
                        onLike()
                    },
                )
            }

            // Primary Action Grid
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QueueMenuActionButton(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.Sensors,
                        title = stringResource(R.string.start_radio),
                        onClick = {
                            onStartRadio()
                            onDismiss()
                        },
                    )
                    QueueMenuActionButton(
                        modifier = Modifier.weight(1f),
                        icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
                        title = stringResource(R.string.add_to_playlist),
                        onClick = {
                            onAddToPlaylist()
                            onDismiss()
                        },
                    )
                    QueueMenuActionButton(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.Share,
                        title = stringResource(R.string.share),
                        onClick = {
                            onShare()
                            onDismiss()
                        },
                    )
                }
            }

            // Queue actions
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Material3CardsGroup(
                    items =
                        listOf(
                            Material3CardItem(
                                icon = Icons.Outlined.Delete,
                                title = { Text(stringResource(R.string.remove_from_queue)) },
                                onClick = {
                                    onRemoveFromQueue()
                                    onDismiss()
                                },
                            ),
                            Material3CardItem(
                                icon = Icons.AutoMirrored.Outlined.QueueMusic,
                                title = { Text(stringResource(R.string.play_next)) },
                                description = { Text(stringResource(R.string.play_next_desc)) },
                                onClick = {
                                    onPlayNext()
                                    onDismiss()
                                },
                            ),
                            Material3CardItem(
                                icon = Icons.AutoMirrored.Outlined.QueueMusic,
                                title = { Text(stringResource(R.string.add_to_queue)) },
                                description = { Text(stringResource(R.string.add_to_queue_desc)) },
                                onClick = {
                                    onAddToQueue()
                                    onDismiss()
                                },
                            ),
                        ),
                )
            }

            // Download
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Material3CardsGroup(
                    items =
                        listOf(
                            Material3CardItem(
                                icon = Icons.Outlined.Download,
                                title = { Text(stringResource(R.string.action_download)) },
                                description = { Text(stringResource(R.string.download_desc)) },
                                onClick = {
                                    onDownload()
                                    onDismiss()
                                },
                            ),
                        ),
                )
            }

            // Navigation
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Material3CardsGroup(
                    items =
                        listOfNotNull(
                            Material3CardItem(
                                icon = Icons.Outlined.Person,
                                title = { Text(stringResource(R.string.view_artist)) },
                                description =
                                    artistName.takeIf { it.isNotBlank() }?.let {
                                        { Text(it) }
                                    },
                                onClick = {
                                    onGoToArtist()
                                    onDismiss()
                                },
                            ),
                            albumName?.takeIf { it.isNotBlank() }?.let {
                                Material3CardItem(
                                    icon = Icons.Outlined.Album,
                                    title = { Text(stringResource(R.string.view_album)) },
                                    description = { Text(it) },
                                    onClick = {
                                        onGoToAlbum()
                                        onDismiss()
                                    },
                                )
                            },
                        ),
                )
            }

            // Refetch and Details
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Material3CardsGroup(
                    items =
                        listOf(
                            Material3CardItem(
                                icon = Icons.Outlined.Refresh,
                                title = { Text(stringResource(R.string.refetch)) },
                                description = { Text(stringResource(R.string.refetch_desc)) },
                                onClick = {
                                    onRefetch()
                                    onDismiss()
                                },
                            ),
                            Material3CardItem(
                                icon = Icons.Outlined.Info,
                                title = { Text(stringResource(R.string.details)) },
                                description = { Text(stringResource(R.string.details_desc)) },
                                onClick = {
                                    onShowInfo()
                                    onDismiss()
                                },
                            ),
                        ),
                )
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
    onLike: () -> Unit,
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
                        .clip(RoundedCornerShape(8.dp)),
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

        IconButton(onClick = onLike) {
            Icon(
                imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = stringResource(R.string.like),
                tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun QueueMenuActionButton(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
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
