/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.utils.AppIcon
import com.metrolist.android.utils.IconUtils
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
    val context = LocalContext.current
    val selectedAppIcon = AppIcon.fromPreference(Settings.shared.appIcon)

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
            title = stringResource(R.string.appearance_app_icon),
            items =
                listOf(
                    ListChooserSettingsItem(
                        title = stringResource(R.string.appearance_app_icon),
                        description =
                            stringResource(
                                R.string.appearance_app_icon_description,
                                stringResource(selectedAppIcon.labelRes),
                                stringResource(R.string.appearance_app_icon_credit),
                            ),
                        options = AppIcon.entries,
                        selectedOption = selectedAppIcon,
                        optionToString = { stringResource(it.labelRes) },
                        optionIcon = { icon ->
                            Image(
                                painter = painterResource(icon.previewRes),
                                contentDescription = null,
                                modifier =
                                    Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                            )
                        },
                        onOptionSelected = { icon ->
                            Settings.shared.appIcon = icon.name
                            IconUtils.setIcon(context, icon)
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
                        title = stringResource(R.string.voice_search_setting),
                        description = stringResource(R.string.voice_search_setting_desc),
                        checked = Settings.shared.voiceSearchEnabled,
                        onCheckedChange = { Settings.shared.voiceSearchEnabled = it },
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
                        title = stringResource(R.string.appearance_colorful_menu_icons),
                        description = stringResource(R.string.appearance_colorful_menu_icons_description),
                        checked = Settings.shared.useColorfulIcons,
                        onCheckedChange = { Settings.shared.useColorfulIcons = it },
                    ),
                ),
        )
        SettingsSubScreenGroup(
            title = stringResource(R.string.appearance_auto_playlists),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_liked_playlist),
                        checked = Settings.shared.showLikedPlaylist,
                        onCheckedChange = { Settings.shared.showLikedPlaylist = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_downloaded_playlist),
                        checked = Settings.shared.showDownloadedPlaylist,
                        onCheckedChange = { Settings.shared.showDownloadedPlaylist = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_top_playlist),
                        checked = Settings.shared.showTopPlaylist,
                        onCheckedChange = { Settings.shared.showTopPlaylist = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_uploaded_playlist),
                        checked = Settings.shared.showUploadedPlaylist,
                        onCheckedChange = { Settings.shared.showUploadedPlaylist = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_cached_playlist),
                        checked = Settings.shared.showCachedPlaylist,
                        onCheckedChange = { Settings.shared.showCachedPlaylist = it },
                    ),
                ),
        )
    }
}
