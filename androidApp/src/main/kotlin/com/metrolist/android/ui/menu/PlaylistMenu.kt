package com.metrolist.android.ui.menu

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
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
    hideFromLibraryLabel: String? = null,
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
                            stringResource(R.string.play),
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
                        PlayerMenuAction(MetrolistIcons.Outlined.Shuffle, stringResource(R.string.shuffle), onClick = {
                            it()
                            onDismiss()
                        })
                    },
                    shareAction?.let {
                        PlayerMenuAction(MetrolistIcons.Outlined.Share, stringResource(R.string.share), onClick = {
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
                            PlayerMenuAction(
                                MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                                stringResource(
                                    R.string.play_next,
                                ),
                                stringResource(R.string.play_next_desc),
                                onClick = {
                                    it()
                                    onDismiss()
                                },
                            )
                        },
                        onAddToQueue?.let {
                            PlayerMenuAction(
                                MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                                stringResource(
                                    R.string.add_to_queue,
                                ),
                                stringResource(R.string.add_to_queue_desc),
                                onClick = {
                                    it()
                                    onDismiss()
                                },
                            )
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
                            stringResource(if (toggle.isPinned) R.string.unpin_from_speed_dial else R.string.pin_to_speed_dial),
                            onClick = {
                                toggle.toggle()
                                onDismiss()
                            },
                        )
                    },
                    onHideFromLibrary?.let {
                        PlayerMenuAction(
                            MetrolistIcons.Filled.VisibilityOff,
                            hideFromLibraryLabel ?: stringResource(R.string.remove_from_library),
                            onClick = {
                                it()
                                onDismiss()
                            },
                        )
                    },
                    PlayerMenuAction(
                        if (downloadAction.isDownloaded) MetrolistIcons.Outlined.OfflinePin else MetrolistIcons.Outlined.Download,
                        stringResource(if (downloadAction.isDownloaded) R.string.remove_download else R.string.action_download),
                        stringResource(if (downloadAction.isDownloaded) R.string.delete_downloaded_audio else R.string.download_desc),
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
                            PlayerMenuAction(MetrolistIcons.Outlined.Share, stringResource(R.string.export_playlist), onClick = {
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
                            PlayerMenuAction(
                                MetrolistIcons.Outlined.Edit,
                                stringResource(
                                    R.string.rename,
                                ),
                                stringResource(R.string.rename_playlist_description),
                                onClick = {
                                    it()
                                    onDismiss()
                                },
                            )
                        },
                        onDelete?.let {
                            PlayerMenuAction(MetrolistIcons.Outlined.Delete, stringResource(R.string.delete_playlist), onClick = {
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
