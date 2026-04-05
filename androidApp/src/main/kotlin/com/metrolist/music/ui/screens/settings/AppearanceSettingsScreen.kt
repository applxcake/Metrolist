package com.metrolist.music.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.SelectionSettingsItem
import com.metrolist.music.ui.component.SettingsSwitchType
import com.metrolist.music.ui.component.SwitchSettingsItem

@Composable
fun AppearanceSettingsScreen(onNavigateBack: () -> Unit) {
    // Stubbed state variables for demonstration - these should connect to actual preferences
    var enableDynamicIcon by remember { mutableStateOf(true) }
    var enableNewMiniPlayerDesign by remember { mutableStateOf(true) }
    var enablePureBlackMiniPlayer by remember { mutableStateOf(false) }
    var hidePlayerThumbnail by remember { mutableStateOf(false) }
    var enableSwipeToChangeTrack by remember { mutableStateOf(true) }
    var slimBottomNavigation by remember { mutableStateOf(false) }
    var swipeSongGesture by remember { mutableStateOf(false) }
    var swipeSongGestureInPlaylist by remember { mutableStateOf(false) }
    var enableHighRefreshRate by remember { mutableStateOf(true) }
    var showLikedPlaylist by remember { mutableStateOf(true) }
    var showDownloadedPlaylist by remember { mutableStateOf(true) }
    var showTopPlaylist by remember { mutableStateOf(true) }
    var showUploadedPlaylist by remember { mutableStateOf(true) }
    var showCachedPlaylist by remember { mutableStateOf(true) }

    SettingsSubScreen(
        title = "Appearance",
        onNavigateBack = onNavigateBack,
    ) {
        item {
            Material3SettingsGroup(
                title = "Theme",
                items =
                    listOf(
                        SelectionSettingsItem(
                            title = "Style",
                            currentValue = "Dark theme, colors",
                            onClick = { /* TODO: Navigate to theme selection */ },
                        ),
                        SwitchSettingsItem(
                            title = "Enable dynamic icon",
                            checked = enableDynamicIcon,
                            onCheckedChange = { enableDynamicIcon = it },
                            switchType = SettingsSwitchType.Expressive,
                        ),
                    ),
            )
        }

        item {
            Material3SettingsGroup(
                title = "Mini player",
                items =
                    listOf(
                        SwitchSettingsItem(
                            title = "New mini player design",
                            checked = enableNewMiniPlayerDesign,
                            onCheckedChange = { enableNewMiniPlayerDesign = it },
                            switchType = SettingsSwitchType.Expressive,
                        ),
                        SwitchSettingsItem(
                            title = "Mini player pure black",
                            checked = enablePureBlackMiniPlayer,
                            onCheckedChange = { enablePureBlackMiniPlayer = it },
                            switchType = SettingsSwitchType.Expressive,
                        ),
                    ),
            )
        }

        item {
            Material3SettingsGroup(
                title = "Player",
                items =
                    listOf(
                        SelectionSettingsItem(
                            title = "Player style",
                            currentValue = "Player, cover, background, slider, button colors",
                            onClick = { /* TODO: Navigate to player style selection */ },
                        ),
                        SwitchSettingsItem(
                            title = "Hide player thumbnail",
                            description = "Replace album art with app logo player",
                            checked = hidePlayerThumbnail,
                            onCheckedChange = { hidePlayerThumbnail = it },
                            switchType = SettingsSwitchType.Expressive,
                        ),
                        SwitchSettingsItem(
                            title = "Enable swipe to change track",
                            checked = enableSwipeToChangeTrack,
                            onCheckedChange = { enableSwipeToChangeTrack = it },
                            switchType = SettingsSwitchType.Expressive,
                        ),
                        SelectionSettingsItem(
                            title = "Mini player swipe sensitivity",
                            currentValue = "73%",
                            onClick = { /* TODO: Navigate to sensitivity adjustment */ },
                        ),
                    ),
            )
        }

        item {
            Material3SettingsGroup(
                title = "Lyrics",
                items =
                    listOf(
                        SelectionSettingsItem(
                            title = "Lyrics style",
                            currentValue = "Lyrics alignment, scroll, fullscreen",
                            onClick = { /* TODO: Navigate to lyrics settings */ },
                        ),
                    ),
            )
        }

        item {
            Material3SettingsGroup(
                title = "Misc",
                items =
                    listOf(
                        SelectionSettingsItem(
                            title = "Default open tab",
                            currentValue = "Home",
                            onClick = { /* TODO: Navigate to default tab selection */ },
                        ),
                        SelectionSettingsItem(
                            title = "Change default library chip",
                            currentValue = "Library",
                            onClick = { /* TODO: Navigate to library chip selection */ },
                        ),
                        SwitchSettingsItem(
                            title = "Slim bottom navigation bar",
                            description = "Remove labels from the navigation bar",
                            checked = slimBottomNavigation,
                            onCheckedChange = { slimBottomNavigation = it },
                            switchType = SettingsSwitchType.Expressive,
                        ),
                        SwitchSettingsItem(
                            title = "Swipe song gesture",
                            description = "Swipe song to the left to add it to the queue or to the right to play it next",
                            checked = swipeSongGesture,
                            onCheckedChange = { swipeSongGesture = it },
                            switchType = SettingsSwitchType.Expressive,
                        ),
                        SwitchSettingsItem(
                            title = "Swipe song gesture in playlist",
                            description = "Swipe song to remove it from the playlist",
                            checked = swipeSongGestureInPlaylist,
                            onCheckedChange = { swipeSongGestureInPlaylist = it },
                            switchType = SettingsSwitchType.Expressive,
                        ),
                        SwitchSettingsItem(
                            title = "Enable high refresh rate",
                            description = "Forces the display to run at its highest supported refresh rate (e.g. 120Hz)",
                            checked = enableHighRefreshRate,
                            onCheckedChange = { enableHighRefreshRate = it },
                            switchType = SettingsSwitchType.Expressive,
                        ),
                    ),
            )
        }

        item {
            Material3SettingsGroup(
                title = "Auto playlists",
                items =
                    listOf(
                        SwitchSettingsItem(
                            title = "Show \"Liked\" playlist",
                            checked = showLikedPlaylist,
                            onCheckedChange = { showLikedPlaylist = it },
                            switchType = SettingsSwitchType.Expressive,
                        ),
                        SwitchSettingsItem(
                            title = "Show \"Downloaded\" playlist",
                            checked = showDownloadedPlaylist,
                            onCheckedChange = { showDownloadedPlaylist = it },
                            switchType = SettingsSwitchType.Expressive,
                        ),
                        SwitchSettingsItem(
                            title = "Show \"Top\" playlist",
                            checked = showTopPlaylist,
                            onCheckedChange = { showTopPlaylist = it },
                            switchType = SettingsSwitchType.Expressive,
                        ),
                        SwitchSettingsItem(
                            title = "Show \"Uploaded\" playlist",
                            checked = showUploadedPlaylist,
                            onCheckedChange = { showUploadedPlaylist = it },
                            switchType = SettingsSwitchType.Expressive,
                        ),
                        SwitchSettingsItem(
                            title = "Show \"Cached\" playlist",
                            checked = showCachedPlaylist,
                            onCheckedChange = { showCachedPlaylist = it },
                            switchType = SettingsSwitchType.Expressive,
                        ),
                    ),
            )
        }
    }
}
