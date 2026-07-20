package com.metrolist.android.ui.menu

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PlayerMenuActionGroup
import com.metrolist.shared.ui.components.PlayerMenuPrimaryActions
import com.metrolist.shared.ui.icons.MetrolistIcons

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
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
    onExport: (() -> Unit)? = null,
    fallbackIcon: ImageVector? = null,
    loadSongs: suspend () -> List<SongItem> = { loadMediaItemSongs(playlist) },
    showSpeedDialAction: Boolean = true,
    hideFromLibraryLabel: String = "Remove from library",
) {
    val downloadAction = rememberMediaDownloadAction(playlist, onDownload, loadSongs)
    val speedDialToggle = rememberSpeedDialToggle(playlist).takeIf { showSpeedDialAction }
    val shareAction = onShare.takeUnless { playlist.id.startsWith("LP") || playlist.id.startsWith("auto:") }

    MediaMenuBottomSheet(onDismissRequest = onDismiss) {
        MediaMenuHeader(
            title = playlist.title,
            subtitle = playlist.author,
            thumbnail = playlist.thumbnail,
            fallbackIcon = fallbackIcon,
            actions =
                listOfNotNull(
                    onPlay?.let {
                        MediaMenuHeaderAction(
                            MetrolistIcons.Filled.PlayArrow,
                            "Play",
                            onClick = {
                                it()
                                onDismiss()
                            },
                            isPrimary = true,
                        )
                    },
                ),
        )

        PlayerMenuPrimaryActions(
            actions =
                listOfNotNull(
                    onShuffle?.let {
                        PlayerMenuAction(MetrolistIcons.Outlined.Shuffle, "Shuffle", onClick = {
                            it()
                            onDismiss()
                        })
                    },
                    shareAction?.let {
                        PlayerMenuAction(MetrolistIcons.Outlined.Share, "Share", onClick = {
                            it()
                            onDismiss()
                        })
                    },
                ),
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        if (onPlayNext != null || onAddToQueue != null) {
            Spacer(Modifier.height(12.dp))
            PlayerMenuActionGroup(
                actions =
                    listOfNotNull(
                        onPlayNext?.let {
                            PlayerMenuAction(MetrolistIcons.AutoMirrored.Outlined.QueueMusic, "Play next", "Add to the top of your queue", onClick = {
                                it()
                                onDismiss()
                            })
                        },
                        onAddToQueue?.let {
                            PlayerMenuAction(MetrolistIcons.AutoMirrored.Outlined.QueueMusic, "Add to queue", "Add to the bottom of the queue", onClick = {
                                it()
                                onDismiss()
                            })
                        },
                    ),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        Spacer(Modifier.height(12.dp))
        PlayerMenuActionGroup(
            actions =
                listOfNotNull(
                    speedDialToggle?.let { toggle ->
                        PlayerMenuAction(
                            MetrolistIcons.Filled.PushPin,
                            if (toggle.isPinned) "Unpin from Speed Dial" else "Pin to Speed Dial",
                            onClick = {
                                toggle.toggle()
                                onDismiss()
                            },
                        )
                    },
                    onHideFromLibrary?.let {
                        PlayerMenuAction(MetrolistIcons.Filled.VisibilityOff, hideFromLibraryLabel, onClick = {
                            it()
                            onDismiss()
                        })
                    },
                    PlayerMenuAction(
                        if (downloadAction.isDownloaded) MetrolistIcons.Outlined.OfflinePin else MetrolistIcons.Outlined.Download,
                        if (downloadAction.isDownloaded) "Remove download" else "Download",
                        if (downloadAction.isDownloaded) "Delete downloaded audio" else "Make available for offline playback",
                    ) {
                        downloadAction.invoke()
                        onDismiss()
                    },
                ),
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        if (onExport != null) {
            Spacer(Modifier.height(12.dp))
            PlayerMenuActionGroup(
                actions =
                    listOf(
                        onExport.let {
                            PlayerMenuAction(MetrolistIcons.Outlined.Share, "Export playlist", onClick = {
                                it()
                                onDismiss()
                            })
                        },
                    ),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        if (onRename != null || onDelete != null) {
            Spacer(Modifier.height(12.dp))
            PlayerMenuActionGroup(
                actions =
                    listOfNotNull(
                        onRename?.let {
                            PlayerMenuAction(MetrolistIcons.Outlined.Edit, "Rename", "Change playlist name", onClick = {
                                it()
                                onDismiss()
                            })
                        },
                        onDelete?.let {
                            PlayerMenuAction(MetrolistIcons.Outlined.Delete, "Delete playlist", onClick = {
                                it()
                                onDismiss()
                            })
                        },
                    ),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

internal enum class PlaylistActionCardPosition {
    SINGLE,
    FIRST,
    MIDDLE,
    LAST,
}

internal fun playlistActionCardPosition(
    index: Int,
    count: Int,
): PlaylistActionCardPosition =
    when {
        count <= 1 -> PlaylistActionCardPosition.SINGLE
        index <= 0 -> PlaylistActionCardPosition.FIRST
        index >= count - 1 -> PlaylistActionCardPosition.LAST
        else -> PlaylistActionCardPosition.MIDDLE
    }
