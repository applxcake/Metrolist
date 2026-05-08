/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.metrolist.music.R
import com.metrolist.music.constants.DefaultLibraryChip
import com.metrolist.music.constants.DefaultOpenTab
import com.metrolist.music.constants.getPreferences

@Composable
fun AppearanceSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPlayerStyle: () -> Unit = {},
) {
    val prefs = getPreferences()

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
                        onClick = onNavigateToPlayerStyle,
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_enable_dynamic_icon),
                        checked = prefs.enableDynamicIcon.value,
                        onCheckedChange = { prefs.enableDynamicIcon.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.enable_dynamic_theme),
                        checked = prefs.dynamicTheme.value,
                        onCheckedChange = { prefs.dynamicTheme.value = it },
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
                        checked = prefs.useGoogleSans.value,
                        onCheckedChange = { prefs.useGoogleSans.value = it },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.appearance_mini_player),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_pure_black_mini_player),
                        checked = prefs.pureBlackMiniPlayer.value,
                        onCheckedChange = { prefs.pureBlackMiniPlayer.value = it },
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
                        checked = prefs.hidePlayerThumbnail.value,
                        onCheckedChange = { prefs.hidePlayerThumbnail.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_enable_swipe_to_change_track),
                        checked = prefs.swipeThumbnail.value,
                        onCheckedChange = { prefs.swipeThumbnail.value = it },
                    ),
                    IntegerChooserSettingsItem(
                        title = stringResource(R.string.appearance_mini_player_swipe_sensitivity),
                        value = prefs.swipeSensitivity.value.toInt(),
                        valueRange = 0f..100f,
                        steps = 99,
                        isPercentage = true,
                        onValueChange = { prefs.swipeSensitivity.value = it.toFloat() },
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
                        selectedOption = DefaultOpenTab.valueOf(prefs.defaultOpenTab.value),
                        optionToString = { it.displayName },
                        onOptionSelected = { prefs.defaultOpenTab.value = it.name },
                    ),
                    ListChooserSettingsItem(
                        title = stringResource(R.string.appearance_change_default_library_chip),
                        options = DefaultLibraryChip.entries,
                        selectedOption = DefaultLibraryChip.valueOf(prefs.defaultLibraryChip.value),
                        optionToString = { it.displayName },
                        onOptionSelected = { prefs.defaultLibraryChip.value = it.name },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_slim_bottom_nav),
                        description = stringResource(R.string.appearance_slim_bottom_nav_description),
                        checked = prefs.slimNavBar.value,
                        onCheckedChange = { prefs.slimNavBar.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_swipe_song_gesture),
                        description = stringResource(R.string.appearance_swipe_song_gesture_description),
                        checked = prefs.swipeToSong.value,
                        onCheckedChange = { prefs.swipeToSong.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_swipe_song_gesture_playlists),
                        description = stringResource(R.string.appearance_swipe_song_gesture_playlists_description),
                        checked = prefs.swipeToRemoveSong.value,
                        onCheckedChange = { prefs.swipeToRemoveSong.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_enable_high_refresh_rate),
                        description = stringResource(R.string.appearance_enable_high_refresh_rate_description),
                        checked = prefs.enableHighRefreshRate.value,
                        onCheckedChange = { prefs.enableHighRefreshRate.value = it },
                    ),
                ),
        )
        val visiblePlaylists =
            remember(prefs.visibleAutoPlaylists.value) {
                prefs.visibleAutoPlaylists.value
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
                            prefs.visibleAutoPlaylists.value = updated.joinToString(",")
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_downloaded_playlist),
                        checked = "downloaded" in visiblePlaylists,
                        onCheckedChange = { isChecked ->
                            val updated =
                                if (isChecked) visiblePlaylists + "downloaded" else visiblePlaylists - "downloaded"
                            prefs.visibleAutoPlaylists.value = updated.joinToString(",")
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_top_playlist),
                        checked = "top" in visiblePlaylists,
                        onCheckedChange = { isChecked ->
                            val updated =
                                if (isChecked) visiblePlaylists + "top" else visiblePlaylists - "top"
                            prefs.visibleAutoPlaylists.value = updated.joinToString(",")
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_uploaded_playlist),
                        checked = "uploaded" in visiblePlaylists,
                        onCheckedChange = { isChecked ->
                            val updated =
                                if (isChecked) visiblePlaylists + "uploaded" else visiblePlaylists - "uploaded"
                            prefs.visibleAutoPlaylists.value = updated.joinToString(",")
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.appearance_show_cached_playlist),
                        checked = "cached" in visiblePlaylists,
                        onCheckedChange = { isChecked ->
                            val updated =
                                if (isChecked) visiblePlaylists + "cached" else visiblePlaylists - "cached"
                            prefs.visibleAutoPlaylists.value = updated.joinToString(",")
                        },
                    ),
                ),
        )
    }
}
