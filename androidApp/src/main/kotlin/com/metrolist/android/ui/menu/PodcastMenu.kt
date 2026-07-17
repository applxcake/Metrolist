package com.metrolist.android.ui.menu

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PlayerMenuActionGroup
import com.metrolist.shared.ui.components.PlayerMenuPrimaryActions
import com.metrolist.shared.ui.icons.MetrolistIcons

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PodcastMenu(
    podcast: PodcastItem,
    onDismiss: () -> Unit,
    onPlay: (() -> Unit)? = null,
    onShuffle: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onRemoveFromLibrary: (() -> Unit)? = null,
) {
    val downloadAction = rememberMediaDownloadAction(podcast, onDownload)
    val speedDialToggle = rememberSpeedDialToggle(podcast)
    MediaMenuBottomSheet(onDismissRequest = onDismiss) {
        MediaMenuHeader(
            title = podcast.title,
            subtitle = podcast.author,
            thumbnail = podcast.thumbnail,
        )
        PlayerMenuPrimaryActions(
            actions =
                listOfNotNull(
                    onPlay?.let {
                        PlayerMenuAction(MetrolistIcons.Filled.PlayArrow, "Play", onClick = {
                            it()
                            onDismiss()
                        })
                    },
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
                    onRemoveFromLibrary?.let {
                        PlayerMenuAction(MetrolistIcons.Filled.VisibilityOff, "Remove from library", onClick = {
                            it()
                            onDismiss()
                        })
                    },
                    PlayerMenuAction(
                        if (downloadAction.isDownloaded) MetrolistIcons.Outlined.OfflinePin else MetrolistIcons.Outlined.Download,
                        if (downloadAction.isDownloaded) "Remove download" else "Download",
                        if (downloadAction.isDownloaded) "Delete downloaded episodes" else "Save podcast episodes",
                    ) {
                        downloadAction.invoke()
                        onDismiss()
                    },
                ),
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}
