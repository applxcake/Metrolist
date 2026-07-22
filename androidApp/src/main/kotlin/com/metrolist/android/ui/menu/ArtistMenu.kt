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
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PlayerMenuActionGroup
import com.metrolist.shared.ui.components.PlayerMenuPrimaryActions
import com.metrolist.shared.ui.icons.MetrolistIcons

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ArtistMenu(
    artist: ArtistItem,
    onDismiss: () -> Unit,
    onPlay: (() -> Unit)? = null,
    onShuffle: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onHideFromLibrary: (() -> Unit)? = null,
) {
    val speedDialToggle = rememberSpeedDialToggle(artist)
    MediaMenuBottomSheet(onDismissRequest = onDismiss) {
        MediaMenuHeader(
            title = artist.title,
            subtitle = artist.subscribers,
            thumbnail = artist.thumbnail,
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
        if (speedDialToggle != null || onHideFromLibrary != null) {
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
                    ),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}
