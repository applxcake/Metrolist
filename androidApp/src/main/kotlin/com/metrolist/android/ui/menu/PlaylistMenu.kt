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
import com.metrolist.shared.model.PlaylistItem
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

internal enum class PlaylistActionCardPosition { SINGLE, FIRST, MIDDLE, LAST }

internal fun playlistActionCardPosition(index: Int, actionCount: Int): PlaylistActionCardPosition {
    require(actionCount > 0 && index in 0 until actionCount)
    return when {
        actionCount == 1 -> PlaylistActionCardPosition.SINGLE
        index == 0 -> PlaylistActionCardPosition.FIRST
        index == actionCount - 1 -> PlaylistActionCardPosition.LAST
        else -> PlaylistActionCardPosition.MIDDLE
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistMenu(
    playlist: PlaylistItem,
    onDismiss: () -> Unit,
    onPlay: (() -> Unit)? = null,
    onShuffle: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onHideFromLibrary: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val downloadManager: SongDownloadManager = koinInject()
    val requireDownloadNotifications = rememberDownloadPermissionGate()
    val speedDialToggle = rememberSpeedDialToggle(playlist)

    AdaptiveModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                PlaylistMenuHeader(
                    playlistTitle = playlist.title,
                    authorName = playlist.author,
                    thumbnailUrl = playlist.thumbnail,
                )
            }

            if (onPlay != null || onShuffle != null || onShare != null) item {
                val actions = listOfNotNull(
                    onPlay?.let { Triple(MetrolistIcons.Outlined.PlayArrow, "Play", it) },
                    onShuffle?.let { Triple(MetrolistIcons.Outlined.Shuffle, "Shuffle", it) },
                    onShare?.let { Triple(MetrolistIcons.Outlined.Share, "Share", it) },
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    actions.forEachIndexed { index, (icon, title, action) ->
                        PlaylistMenuActionButton(
                            modifier = Modifier.weight(1f),
                            icon = icon,
                            title = title,
                            position = playlistActionCardPosition(index, actions.size),
                            onClick = { action(); onDismiss() },
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                Material3CardsGroup(
                    items = listOfNotNull(
                        Material3CardItem(
                            icon = MetrolistIcons.Outlined.Download,
                            title = { Text("Download") },
                            description = { Text("Save playlist songs") },
                            onClick = {
                                requireDownloadNotifications {
                                    if (onDownload != null) {
                                        onDownload()
                                    } else {
                                        coroutineScope.launch {
                                            val completed = downloadManager.downloadPlaylist(playlist.id)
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
                            description = { Text("Play this playlist next") },
                            onClick = { action(); onDismiss() },
                        ) },
                        onAddToQueue?.let { action -> Material3CardItem(
                            icon = MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                            title = { Text("Add to queue") },
                            description = { Text("Add to end of queue") },
                            onClick = { action(); onDismiss() },
                        ) },
                        onRename?.let { action -> Material3CardItem(
                            icon = MetrolistIcons.Outlined.Edit,
                            title = { Text("Rename") },
                            description = { Text("Change playlist name") },
                            onClick = { action(); onDismiss() },
                        ) },
                        onDelete?.let { action -> Material3CardItem(
                            icon = MetrolistIcons.Outlined.Delete,
                            title = { Text("Delete") },
                            description = { Text("Delete this playlist") },
                            onClick = { action(); onDismiss() },
                        ) },
                        onHideFromLibrary?.let { action -> Material3CardItem(
                            icon = MetrolistIcons.Filled.VisibilityOff,
                            title = { Text("Hide from library") },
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
                    ),
                )
            }
        }
    }
}

@Composable
private fun PlaylistMenuHeader(
    playlistTitle: String,
    authorName: String?,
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
                text = playlistTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            authorName?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PlaylistMenuActionButton(
    icon: ImageVector,
    title: String,
    position: PlaylistActionCardPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = when (position) {
            PlaylistActionCardPosition.SINGLE -> RoundedCornerShape(20.dp)
            PlaylistActionCardPosition.FIRST -> RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp)
            PlaylistActionCardPosition.MIDDLE -> RoundedCornerShape(6.dp)
            PlaylistActionCardPosition.LAST -> RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp)
        },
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
