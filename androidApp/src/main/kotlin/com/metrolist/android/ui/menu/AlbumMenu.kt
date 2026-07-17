package com.metrolist.android.ui.menu

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
                    onShare?.let {
                        PlayerMenuAction(MetrolistIcons.Outlined.Share, "Share", onClick = {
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
                        onAddToPlaylist?.let {
                            PlayerMenuAction(MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd, "Add to playlist", onClick = {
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
                        PlayerMenuAction(MetrolistIcons.Filled.VisibilityOff, "Remove from library", onClick = {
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
                            PlayerMenuAction(MetrolistIcons.Outlined.Share, "Export album", onClick = {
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
                        PlayerMenuAction(MetrolistIcons.Outlined.Person, "View artist", artistName, onClick = {
                            onGoToArtist()
                            onDismiss()
                        }),
                    ),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}
