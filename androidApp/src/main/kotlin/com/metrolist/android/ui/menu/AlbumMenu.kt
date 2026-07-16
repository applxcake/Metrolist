/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.menu

import android.widget.Toast
import com.metrolist.shared.ui.icons.MetrolistIcons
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.ui.component.Material3CardItem
import com.metrolist.android.ui.component.Material3CardsGroup
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.shared.model.AlbumItem
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumMenu(
    album: AlbumItem,
    onDismiss: () -> Unit,
    onPlay: (() -> Unit)? = null,
    onShuffle: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onGoToArtist: (() -> Unit)? = null,
    onHideFromLibrary: (() -> Unit)? = null,
) {
    val artistName = album.artists.joinToString(", ") { it.name }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val downloadManager: SongDownloadManager = koinInject()
    val requireDownloadNotifications = rememberDownloadPermissionGate()
    val speedDialToggle = rememberSpeedDialToggle(album)

    AdaptiveModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                AlbumMenuHeader(
                    albumTitle = album.title,
                    artistName = artistName,
                    thumbnailUrl = album.thumbnail,
                )
            }

            if (onPlay != null || onShuffle != null || onShare != null) item {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    onPlay?.let { action -> AlbumMenuActionButton(
                        modifier = Modifier.weight(1f),
                        icon = MetrolistIcons.Outlined.PlayArrow,
                        title = "Play",
                        onClick = { action(); onDismiss() },
                    ) }
                    onShuffle?.let { action -> AlbumMenuActionButton(
                        modifier = Modifier.weight(1f),
                        icon = MetrolistIcons.Outlined.Shuffle,
                        title = "Shuffle",
                        onClick = { action(); onDismiss() },
                    ) }
                    onShare?.let { action -> AlbumMenuActionButton(
                        modifier = Modifier.weight(1f),
                        icon = MetrolistIcons.Outlined.Share,
                        title = "Share",
                        onClick = { action(); onDismiss() },
                    ) }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                Material3CardsGroup(
                    items = listOfNotNull(
                        Material3CardItem(
                            icon = MetrolistIcons.Outlined.Download,
                            title = { Text("Download") },
                            description = { Text("Save album songs") },
                            onClick = {
                                requireDownloadNotifications {
                                    if (onDownload != null) {
                                        onDownload()
                                    } else {
                                        coroutineScope.launch {
                                            val completed = downloadManager.downloadAlbum(album.id)
                                            Toast.makeText(context, "Queued $completed songs", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                                onDismiss()
                            },
                        ),
                        onPlayNext?.let { action -> Material3CardItem(
                            icon = MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                            title = { Text("Play next") },
                            description = { Text("Play this album next") },
                            onClick = { action(); onDismiss() },
                        ) },
                        onAddToQueue?.let { action -> Material3CardItem(
                            icon = MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                            title = { Text("Add to queue") },
                            description = { Text("Add to end of queue") },
                            onClick = { action(); onDismiss() },
                        ) },
                        speedDialToggle?.let { toggle ->
                            Material3CardItem(
                                icon = MetrolistIcons.Filled.PushPin,
                                title = { Text(if (toggle.isPinned) "Remove from Speed Dial" else "Pin to Speed Dial") },
                                description = { Text(if (toggle.isPinned) "Remove this shortcut" else "Keep this shortcut on Home") },
                                onClick = { toggle.toggle(); onDismiss() },
                            )
                        },
                        onHideFromLibrary?.let { action ->
                            Material3CardItem(
                                icon = MetrolistIcons.Filled.VisibilityOff,
                                title = { Text("Hide from library") },
                                onClick = { action(); onDismiss() },
                            )
                        },
                    ),
                )
            }

            if (onGoToArtist != null) item {
                Spacer(modifier = Modifier.height(16.dp))
                Material3CardsGroup(
                    items = listOfNotNull(
                        Material3CardItem(
                            icon = MetrolistIcons.Outlined.Person,
                            title = { Text("View artist") },
                            description = artistName.takeIf { it.isNotBlank() }?.let { { Text(it) } },
                            onClick = { onGoToArtist(); onDismiss() },
                        ),
                    ),
                )
            }
        }
    }
}

@Composable
private fun AlbumMenuHeader(
    albumTitle: String,
    artistName: String,
    thumbnailUrl: String?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        thumbnailUrl?.let {
            AsyncImage(
                url = it,
                contentDescription = null,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop,
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = albumTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = artistName,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AlbumMenuActionButton(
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
            Icon(icon, contentDescription = null)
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
