/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.metrolist.music.R
import com.metrolist.music.constants.*
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem
import com.metrolist.music.utils.rememberPreference

@Composable
fun PlayerAudioScreen(onNavigateBack: () -> Unit) {
    var audioQuality by rememberPreference(AudioQualityKey, "AUTO")
    var audioOffload by rememberPreference(AudioOffload, false)
    
    var persistentQueue by rememberPreference(PersistentQueueKey, true)
    var persistentShuffleAcrossQueues by rememberPreference(PersistentShuffleAcrossQueuesKey, false)
    var rememberShuffleAndRepeat by rememberPreference(RememberShuffleAndRepeatKey, true)
    
    var useNewPlayerDesign by rememberPreference(UseNewPlayerDesignKey, false)
    var hidePlayerThumbnail by rememberPreference(HidePlayerThumbnailKey, false)
    var cropAlbumArt by rememberPreference(CropAlbumArtKey, false)
    var showLyrics by rememberPreference(ShowLyricsKey, true)
    
    var seekExtraSeconds by rememberPreference(SeekExtraSeconds, false)
    var pauseOnMute by rememberPreference(PauseOnMute, false)

    SettingsSubScreen(
        title = "Player & Audio",
        onNavigateBack = onNavigateBack
    ) {
        Material3SettingsGroup(
            title = "Audio Quality",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.ic_tune),
                    title = { Text("Audio quality") },
                    description = { Text("Current: $audioQuality") },
                    onClick = { /* TODO: Show dialog */ }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.speed),
                    title = { Text("Audio offload") },
                    description = { Text("Reduces CPU usage during audio playback") },
                    trailingContent = {
                        Switch(
                            checked = audioOffload,
                            onCheckedChange = { audioOffload = it }
                        )
                    },
                    onClick = { audioOffload = !audioOffload }
                )
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Playback Behavior",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.playlist_play),
                    title = { Text("Persistent queue") },
                    description = { Text("Remembers queue between app sessions") },
                    trailingContent = {
                        Switch(
                            checked = persistentQueue,
                            onCheckedChange = { persistentQueue = it }
                        )
                    },
                    onClick = { persistentQueue = !persistentQueue }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.shuffle),
                    title = { Text("Persistent shuffle across queues") },
                    description = { Text("Maintains shuffle state when switching between queues") },
                    trailingContent = {
                        Switch(
                            checked = persistentShuffleAcrossQueues,
                            onCheckedChange = { persistentShuffleAcrossQueues = it }
                        )
                    },
                    onClick = { persistentShuffleAcrossQueues = !persistentShuffleAcrossQueues }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.repeat),
                    title = { Text("Remember shuffle and repeat") },
                    description = { Text("Remembers shuffle and repeat mode between sessions") },
                    trailingContent = {
                        Switch(
                            checked = rememberShuffleAndRepeat,
                            onCheckedChange = { rememberShuffleAndRepeat = it }
                        )
                    },
                    onClick = { rememberShuffleAndRepeat = !rememberShuffleAndRepeat }
                )
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Player Interface",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.app_logo),
                    title = { Text("New player design") },
                    description = { Text("Enhanced player interface with improved layout") },
                    trailingContent = {
                        Switch(
                            checked = useNewPlayerDesign,
                            onCheckedChange = { useNewPlayerDesign = it }
                        )
                    },
                    onClick = { useNewPlayerDesign = !useNewPlayerDesign }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.hide_image),
                    title = { Text("Hide player thumbnail") },
                    description = { Text("Hides album artwork thumbnail in player") },
                    trailingContent = {
                        Switch(
                            checked = hidePlayerThumbnail,
                            onCheckedChange = { hidePlayerThumbnail = it }
                        )
                    },
                    onClick = { hidePlayerThumbnail = !hidePlayerThumbnail }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.crop),
                    title = { Text("Crop album art") },
                    description = { Text("Crops album artwork to fit player dimensions") },
                    trailingContent = {
                        Switch(
                            checked = cropAlbumArt,
                            onCheckedChange = { cropAlbumArt = it }
                        )
                    },
                    onClick = { cropAlbumArt = !cropAlbumArt }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.lyrics),
                    title = { Text("Show lyrics") },
                    description = { Text("Displays lyrics in the player when available") },
                    trailingContent = {
                        Switch(
                            checked = showLyrics,
                            onCheckedChange = { showLyrics = it }
                        )
                    },
                    onClick = { showLyrics = !showLyrics }
                )
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Advanced",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.fast_forward),
                    title = { Text("Seek extra seconds") },
                    description = { Text("Adds extra seconds when seeking forward/backward") },
                    trailingContent = {
                        Switch(
                            checked = seekExtraSeconds,
                            onCheckedChange = { seekExtraSeconds = it }
                        )
                    },
                    onClick = { seekExtraSeconds = !seekExtraSeconds }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.volume_off),
                    title = { Text("Pause on mute") },
                    description = { Text("Automatically pauses playback when volume is muted") },
                    trailingContent = {
                        Switch(
                            checked = pauseOnMute,
                            onCheckedChange = { pauseOnMute = it }
                        )
                    },
                    onClick = { pauseOnMute = !pauseOnMute }
                )
            )
        )
    }
}
