/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.metrolist.music.constants.AudioQuality

@Composable
fun AppearanceSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPlayerStyle: () -> Unit = {},
) {
    // Example state - in a real implementation, these would come from Preferences
    var hidePlayerThumbnail by remember { mutableStateOf(false) }
    var enableSwipeToChangeTrack by remember { mutableStateOf(true) }
    var swipeSensitivity by remember { mutableIntStateOf(73) }
    var defaultOpenTab by remember { mutableStateOf(DefaultOpenTab.HOME) }
    var defaultLibraryChip by remember { mutableStateOf(DefaultLibraryChip.LIBRARY) }

    SettingsSubScreen(
        title = "Appearance",
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = "Theme",
            items =
                listOf(
                    NavigationSettingsItem(
                        title = "Style",
                        description = "App theme, colors",
                        onClick = onNavigateToPlayerStyle,
                    ),
                    SwitchSettingsItem(
                        title = "Enable dynamic icon",
                        checked = hidePlayerThumbnail,
                        onCheckedChange = { hidePlayerThumbnail = it },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = "Mini player",
            items =
                listOf(
                    SwitchSettingsItem(
                        title = "Pure black mini player",
                        checked = hidePlayerThumbnail,
                        onCheckedChange = { hidePlayerThumbnail = it },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = "Player",
            items =
                listOf(
                    NavigationSettingsItem(
                        title = "Player style",
                        description = "Player, cover, backgrounds, slider, button colors",
                        onClick = onNavigateToPlayerStyle,
                    ),
                    SwitchSettingsItem(
                        title = "Hide player thumbnail",
                        checked = enableSwipeToChangeTrack,
                        onCheckedChange = { enableSwipeToChangeTrack = it },
                    ),
                    SwitchSettingsItem(
                        title = "Enable swipe to change track",
                        checked = enableSwipeToChangeTrack,
                        onCheckedChange = { enableSwipeToChangeTrack = it },
                    ),
                    IntegerChooserSettingsItem(
                        title = "Mini player swipe sensitivity",
                        value = swipeSensitivity,
                        valueRange = 0f..100f,
                        steps = 99,
                        isPercentage = true,
                        onValueChange = { swipeSensitivity = it },
                    )
                ),
        )

        SettingsSubScreenGroup(
            title = "Misc",
            items =
                listOf(
                    ListChooserSettingsItem(
                        title = "Default open tab",
                        options = DefaultOpenTab.entries,
                        selectedOption = defaultOpenTab,
                        optionToString = { it.displayName },
                        onOptionSelected = { defaultOpenTab = it },
                    ),
                    ListChooserSettingsItem(
                        title = "Change default library chip",
                        options = DefaultLibraryChip.entries,
                        selectedOption = defaultLibraryChip,
                        optionToString = { it.displayName },
                        onOptionSelected = { defaultLibraryChip = it },
                    ),
                    SwitchSettingsItem(
                        title = "Slim bottom navigation bar",
                        description = "Remove labels from the navigation bar",
                        checked = enableSwipeToChangeTrack,
                        onCheckedChange = { enableSwipeToChangeTrack = it },
                    ),
                    SwitchSettingsItem(
                        title = "Swipe song gesture",
                        description = "Swipe on a song to the left to add it to the queue, or to the right to play it next",
                        checked = enableSwipeToChangeTrack,
                        onCheckedChange = { enableSwipeToChangeTrack = it },
                    ),
                    SwitchSettingsItem(
                        title = "Swipe song gesture in playlists",
                        description = "Swipe on a song to remove it from a playlist",
                        checked = enableSwipeToChangeTrack,
                        onCheckedChange = { enableSwipeToChangeTrack = it },
                    ),
                    SwitchSettingsItem(
                        title = "Enable high refresh rate",
                        description = "Forces the display to run at its highest supported refresh rate (e.g. 120Hz instead of 60Hz)",
                        checked = enableSwipeToChangeTrack,
                        onCheckedChange = { enableSwipeToChangeTrack = it },
                    ),
                ),
        )
        SettingsSubScreenGroup(
            title = "Auto playlists",
            items =
                listOf(
                    SwitchSettingsItem(
                        title = "Show \"Liked\" playlist",
                        checked = enableSwipeToChangeTrack,
                        onCheckedChange = { enableSwipeToChangeTrack = it },
                    ),
                    SwitchSettingsItem(
                        title = "Show \"Downloaded\" playlist",
                        checked = enableSwipeToChangeTrack,
                        onCheckedChange = { enableSwipeToChangeTrack = it },
                    ),
                    SwitchSettingsItem(
                        title = "Show \"Top\" playlist",
                        checked = enableSwipeToChangeTrack,
                        onCheckedChange = { enableSwipeToChangeTrack = it },
                    ),
                    SwitchSettingsItem(
                        title = "Show \"Uploaded\" playlist",
                        checked = enableSwipeToChangeTrack,
                        onCheckedChange = { enableSwipeToChangeTrack = it },
                    ),
                    SwitchSettingsItem(
                        title = "Show \"Cached\" playlist",
                        checked = enableSwipeToChangeTrack,
                        onCheckedChange = { enableSwipeToChangeTrack = it },
                    ),
                ),
        )
    }
}

enum class DefaultOpenTab(
    val displayName: String,
) {
    HOME("Home"),
    SEARCH("Search"),
    LIBRARY("Library"),
}

enum class DefaultLibraryChip(
    val displayName: String,
) {
    LIBRARY("Library"),
    LIKED("Liked"),
    DOWNLOADED("Downloaded"),
    CACHED("Cached"),
}
