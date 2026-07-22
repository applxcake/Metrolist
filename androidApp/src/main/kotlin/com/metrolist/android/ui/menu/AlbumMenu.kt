package com.metrolist.android.ui.menu

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PlayerMenuActionGroup
import com.metrolist.shared.ui.components.PlayerMenuPrimaryActions
import com.metrolist.shared.ui.icons.MetrolistIcons

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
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
    onAddToPlaylist: (() -> Unit)? = null,
    onGoToArtist: (() -> Unit)? = null,
    onHideFromLibrary: (() -> Unit)? = null,
    onExport: (() -> Unit)? = null,
) {
    val downloadAction = rememberMediaDownloadAction(album, onDownload)
    val speedDialToggle = rememberSpeedDialToggle(album)
    val artistName = album.artists.joinToString(", ") { it.name }

    MediaMenuBottomSheet(onDismissRequest = onDismiss) {
        MediaMenuHeader(
            title = album.title,
            subtitle = artistName,
            thumbnail = album.thumbnail,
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
                    onShare?.let {
                        PlayerMenuAction(MetrolistIcons.Outlined.Share, stringResource(R.string.share), onClick = {
                            it()
                            onDismiss()
                        })
                    },
                ),
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        if (onPlayNext != null || onAddToQueue != null || onAddToPlaylist != null) {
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
                        onAddToPlaylist?.let {
                            PlayerMenuAction(
                                MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                                stringResource(
                                    R.string.add_to_playlist,
                                ),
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
                        PlayerMenuAction(MetrolistIcons.Filled.VisibilityOff, stringResource(R.string.remove_from_library), onClick = {
                            it()
                            onDismiss()
                        })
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
                            PlayerMenuAction(MetrolistIcons.Outlined.Share, stringResource(R.string.export_album), onClick = {
                                it()
                                onDismiss()
                            })
                        },
                    ),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        if (onGoToArtist != null) {
            Spacer(Modifier.height(12.dp))
            PlayerMenuActionGroup(
                actions =
                    listOf(
                        PlayerMenuAction(MetrolistIcons.Outlined.Person, stringResource(R.string.view_artist), artistName, onClick = {
                            onGoToArtist()
                            onDismiss()
                        }),
                    ),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}
