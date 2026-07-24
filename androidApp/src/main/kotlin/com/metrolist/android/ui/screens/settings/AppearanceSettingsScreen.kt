/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.normalizeDefaultOpenTab

enum class DefaultOpenTab(
    @StringRes val labelRes: Int,
) {
    HOME(R.string.home),
    SEARCH(R.string.search),
    SONGS(R.string.songs),
    ARTISTS(R.string.artists),
    ALBUMS(R.string.albums),
    PLAYLISTS(R.string.playlists),
    MYSTERIOUS(R.string.mysterious_fourth_tab),
}

enum class DefaultLibraryChip(
    @StringRes val labelRes: Int,
) {
    LIBRARY(R.string.filter_library),
    LIKED(R.string.liked),
    DOWNLOADED(R.string.filter_downloaded),
    CACHED(R.string.cached_playlist),
}

@Composable
fun AppearanceSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPlayerStyle: () -> Unit = {},
    onNavigateToStyle: () -> Unit = {},
) {
    val context = LocalContext.current
    var showHomeTab by remember { mutableStateOf(Settings.shared.showBottomNavHome) }
    var showSearchTab by remember { mutableStateOf(Settings.shared.showBottomNavSearch) }
    var showLibraryTab by remember { mutableStateOf(Settings.shared.showBottomNavLibrary) }

    fun normalizeStartupTab() {
        Settings.shared.defaultOpenTab =
            normalizeDefaultOpenTab(
                current = Settings.shared.defaultOpenTab,
                showHome = showHomeTab,
                showSearch = showSearchTab,
                showLibrary = showLibraryTab,
            )
    }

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
                                stringResource(R.string.dynamic_theme_unavailable_description)
                            } else {
                                null
                            },
                    ),
                ),
        )

        // Mini player option moved into Player style settings.

        SettingsSubScreenGroup(
            title = stringResource(R.string.appearance_navigation_tabs),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_home_tab),
                        checked = showHomeTab,
                        onCheckedChange = {
                            showHomeTab = it
                            Settings.shared.showBottomNavHome = it
                            normalizeStartupTab()
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_search_tab),
                        checked = showSearchTab,
                        onCheckedChange = {
                            showSearchTab = it
                            Settings.shared.showBottomNavSearch = it
                            normalizeStartupTab()
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_library_tab),
                        checked = showLibraryTab,
                        onCheckedChange = {
                            showLibraryTab = it
                            Settings.shared.showBottomNavLibrary = it
                            normalizeStartupTab()
                        },
                    ),
                ),
        )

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
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_anchor_mini_player_to_navbar),
                        description = stringResource(R.string.appearance_anchor_mini_player_to_navbar_description),
                        checked = Settings.shared.androidMiniPlayerAnchorToNavBar,
                        onCheckedChange = { Settings.shared.androidMiniPlayerAnchorToNavBar = it },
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
                        options =
                            DefaultOpenTab.entries.filter { tab ->
                                when (tab) {
                                    DefaultOpenTab.HOME -> showHomeTab

                                    DefaultOpenTab.SEARCH -> showSearchTab

                                    DefaultOpenTab.SONGS,
                                    DefaultOpenTab.ARTISTS,
                                    DefaultOpenTab.ALBUMS,
                                    DefaultOpenTab.PLAYLISTS,
                                    -> showLibraryTab

                                    DefaultOpenTab.MYSTERIOUS -> !showHomeTab && !showSearchTab && !showLibraryTab
                                }
                            },
                        selectedOption =
                            DefaultOpenTab.valueOf(
                                normalizeDefaultOpenTab(
                                    current = Settings.shared.defaultOpenTab,
                                    showHome = showHomeTab,
                                    showSearch = showSearchTab,
                                    showLibrary = showLibraryTab,
                                ),
                            ),
                        optionToString = { stringResource(it.labelRes) },
                        onOptionSelected = { Settings.shared.defaultOpenTab = it.name },
                    ),
                    ListChooserSettingsItem(
                        title = stringResource(R.string.appearance_change_default_library_chip),
                        options = DefaultLibraryChip.entries,
                        selectedOption = DefaultLibraryChip.valueOf(Settings.shared.defaultLibraryChip),
                        optionToString = { stringResource(it.labelRes) },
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
