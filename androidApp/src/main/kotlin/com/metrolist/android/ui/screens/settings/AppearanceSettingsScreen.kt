/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R
import com.metrolist.shared.settings.Settings

enum class DefaultOpenTab(
    val displayName: String,
) {
    HOME("Home"),
    SONGS("Songs"),
    ARTISTS("Artists"),
    ALBUMS("Albums"),
    PLAYLISTS("Playlists"),
}

enum class DefaultLibraryChip(
    val displayName: String,
) {
    LIBRARY("Library"),
    LIKED("Liked"),
    DOWNLOADED("Downloaded"),
    CACHED("Cached"),
}

@Composable
fun AppearanceSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPlayerStyle: () -> Unit = {},
    onNavigateToStyle: () -> Unit = {},
) {
    SettingsSubScreen(
        title = stringResource(R.string.appearance_title),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.appearance_theme),
            items =
                listOf(
                    NavigationSettingsItem(
                        title = stringResource(R.string.appearance_style),
                        description = stringResource(R.string.appearance_style_description),
                        onClick = onNavigateToStyle,
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_enable_dynamic_icon),
                        checked = Settings.shared.enableDynamicIcon,
                        onCheckedChange = { Settings.shared.enableDynamicIcon = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.enable_dynamic_theme),
                        checked = Settings.shared.dynamicTheme,
                        onCheckedChange = { Settings.shared.dynamicTheme = it },
                        enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                        description =
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                                "Dynamic theme is only available on Android 12 or higher :("
                            } else {
                                null
                            },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.fonts),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.use_google_sans),
                        checked = Settings.shared.useGoogleSans,
                        onCheckedChange = { Settings.shared.useGoogleSans = it },
                    ),
                ),
        )

        // Mini player option moved into Player style settings.

        SettingsSubScreenGroup(
            title = stringResource(R.string.appearance_player),
            items =
                listOf(
                    NavigationSettingsItem(
                        title = stringResource(R.string.appearance_player_style),
                        description = stringResource(R.string.appearance_player_style_description),
                        onClick = onNavigateToPlayerStyle,
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_hide_player_thumbnail),
                        checked = Settings.shared.hidePlayerThumbnail,
                        onCheckedChange = { Settings.shared.hidePlayerThumbnail = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_enable_swipe_to_change_track),
                        checked = Settings.shared.swipeThumbnail,
                        onCheckedChange = { Settings.shared.swipeThumbnail = it },
                    ),
                    IntegerChooserSettingsItem(
                        title = stringResource(R.string.appearance_mini_player_swipe_sensitivity),
                        value = Settings.shared.swipeSensitivity.toInt(),
                        valueRange = 0f..100f,
                        steps = 99,
                        isPercentage = true,
                        onValueChange = { Settings.shared.swipeSensitivity = it.toFloat() },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.appearance_misc),
            items =
                listOf(
                    ListChooserSettingsItem(
                        title = stringResource(R.string.appearance_default_open_tab),
                        options = DefaultOpenTab.entries,
                        selectedOption = DefaultOpenTab.valueOf(Settings.shared.defaultOpenTab),
                        optionToString = { it.displayName },
                        onOptionSelected = { Settings.shared.defaultOpenTab = it.name },
                    ),
                    ListChooserSettingsItem(
                        title = stringResource(R.string.appearance_change_default_library_chip),
                        options = DefaultLibraryChip.entries,
                        selectedOption = DefaultLibraryChip.valueOf(Settings.shared.defaultLibraryChip),
                        optionToString = { it.displayName },
                        onOptionSelected = { Settings.shared.defaultLibraryChip = it.name },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_slim_bottom_nav),
                        description = stringResource(R.string.appearance_slim_bottom_nav_description),
                        checked = Settings.shared.slimNavBar,
                        onCheckedChange = { Settings.shared.slimNavBar = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_swipe_song_gesture),
                        description = stringResource(R.string.appearance_swipe_song_gesture_description),
                        checked = Settings.shared.swipeToSong,
                        onCheckedChange = { Settings.shared.swipeToSong = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_swipe_song_gesture_playlists),
                        description = stringResource(R.string.appearance_swipe_song_gesture_playlists_description),
                        checked = Settings.shared.swipeToRemoveSong,
                        onCheckedChange = { Settings.shared.swipeToRemoveSong = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_enable_haptic_feedback),
                        description = stringResource(R.string.appearance_enable_haptic_feedback_description),
                        checked = Settings.shared.enableHapticFeedback,
                        onCheckedChange = { Settings.shared.enableHapticFeedback = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_enable_high_refresh_rate),
                        description = stringResource(R.string.appearance_enable_high_refresh_rate_description),
                        checked = Settings.shared.enableHighRefreshRate,
                        onCheckedChange = { Settings.shared.enableHighRefreshRate = it },
                    ),
                    SwitchSettingsItem(
                        title = "Show home greeting",
                        description = "Display a personalized greeting on the home screen",
                        checked = Settings.shared.showHomeGreeting,
                        onCheckedChange = { Settings.shared.showHomeGreeting = it },
                    ),
                    SwitchSettingsItem(
                        title = "Colorful menu icons",
                        description = "Use different accent colors for menu icons",
                        checked = Settings.shared.useColorfulIcons,
                        onCheckedChange = { Settings.shared.useColorfulIcons = it },
                    ),
                ),
        )
        val visiblePlaylists =
            remember(Settings.shared.visibleAutoPlaylists) {
                Settings.shared.visibleAutoPlaylists
                    .split(",")
                    .filter { it.isNotBlank() }
                    .toSet()
            }

        SettingsSubScreenGroup(
            title = stringResource(R.string.appearance_auto_playlists),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_liked_playlist),
                        checked = "liked" in visiblePlaylists,
                        onCheckedChange = { isChecked ->
                            val updated =
                                if (isChecked) visiblePlaylists + "liked" else visiblePlaylists - "liked"
                            Settings.shared.visibleAutoPlaylists = updated.joinToString(",")
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_downloaded_playlist),
                        checked = "downloaded" in visiblePlaylists,
                        onCheckedChange = { isChecked ->
                            val updated =
                                if (isChecked) visiblePlaylists + "downloaded" else visiblePlaylists - "downloaded"
                            Settings.shared.visibleAutoPlaylists = updated.joinToString(",")
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_top_playlist),
                        checked = "top" in visiblePlaylists,
                        onCheckedChange = { isChecked ->
                            val updated =
                                if (isChecked) visiblePlaylists + "top" else visiblePlaylists - "top"
                            Settings.shared.visibleAutoPlaylists = updated.joinToString(",")
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_uploaded_playlist),
                        checked = "uploaded" in visiblePlaylists,
                        onCheckedChange = { isChecked ->
                            val updated =
                                if (isChecked) visiblePlaylists + "uploaded" else visiblePlaylists - "uploaded"
                            Settings.shared.visibleAutoPlaylists = updated.joinToString(",")
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_cached_playlist),
                        checked = "cached" in visiblePlaylists,
                        onCheckedChange = { isChecked ->
                            val updated =
                                if (isChecked) visiblePlaylists + "cached" else visiblePlaylists - "cached"
                            Settings.shared.visibleAutoPlaylists = updated.joinToString(",")
                        },
                    ),
                ),
        )
    }
}
