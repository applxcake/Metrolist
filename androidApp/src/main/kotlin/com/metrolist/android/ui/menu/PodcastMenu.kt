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
                        PlayerMenuAction(MetrolistIcons.Filled.PlayArrow, stringResource(R.string.play), onClick = {
                            it()
                            onDismiss()
                        })
                    },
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
                    onRemoveFromLibrary?.let {
                        PlayerMenuAction(MetrolistIcons.Filled.VisibilityOff, stringResource(R.string.remove_from_library), onClick = {
                            it()
                            onDismiss()
                        })
                    },
                    PlayerMenuAction(
                        if (downloadAction.isDownloaded) MetrolistIcons.Outlined.OfflinePin else MetrolistIcons.Outlined.Download,
                        stringResource(if (downloadAction.isDownloaded) R.string.remove_download else R.string.action_download),
                        stringResource(
                            if (downloadAction.isDownloaded) R.string.delete_downloaded_episodes else R.string.save_podcast_episodes,
                        ),
                    ) {
                        downloadAction.invoke()
                        onDismiss()
                    },
                ),
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}
