/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.metrolist.music.R
import com.metrolist.music.constants.AudioQuality
import com.metrolist.music.constants.DefaultLibraryChip
import com.metrolist.music.constants.DefaultOpenTab
import com.metrolist.music.constants.getPreferences

/**
 * Player Settings screen with proper preferences integration.
 */
@Composable
fun PlayerSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPlayerStyle: () -> Unit = {},
) {
    val prefs = getPreferences()

    SettingsSubScreen(
        title = stringResource(R.string.player_settings_title),
        onNavigateBack = onNavigateBack,
    ) {
        // Player section
        SettingsSubScreenGroup(
            title = stringResource(R.string.player_settings_player_section),
            items =
                listOf(
                    // Navigation item to sub-screen
                    NavigationSettingsItem(
                        title = stringResource(R.string.player_settings_player_style),
                        description = stringResource(R.string.player_settings_player_style_description),
                        onClick = onNavigateToPlayerStyle,
                    ),
                    // Switch items
                    SwitchSettingsItem(
                        title = stringResource(R.string.player_settings_hide_thumbnail),
                        description = stringResource(R.string.player_settings_hide_thumbnail_description),
                        checked = prefs.hidePlayerThumbnail.value,
                        onCheckedChange = { prefs.hidePlayerThumbnail.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.player_settings_enable_swipe),
                        checked = prefs.swipeThumbnail.value,
                        onCheckedChange = { prefs.swipeThumbnail.value = it },
                    ),
                    // Integer/Percentage chooser
                    IntegerChooserSettingsItem(
                        title = stringResource(R.string.player_settings_swipe_sensitivity),
                        value = prefs.swipeSensitivity.value.toInt(),
                        valueRange = 0f..100f,
                        steps = 99,
                        isPercentage = true,
                        onValueChange = { prefs.swipeSensitivity.value = it.toFloat() },
                    ),
                ),
        )

        // Misc section
        SettingsSubScreenGroup(
            title = stringResource(R.string.player_settings_misc),
            items =
                listOf(
                    // List chooser with enum
                    ListChooserSettingsItem(
                        title = stringResource(R.string.player_settings_default_open_tab),
                        options = DefaultOpenTab.entries,
                        selectedOption = DefaultOpenTab.valueOf(prefs.defaultOpenTab.value),
                        optionToString = { it.displayName },
                        onOptionSelected = { prefs.defaultOpenTab.value = it.name },
                    ),
                    ListChooserSettingsItem(
                        title = stringResource(R.string.player_settings_default_library_chip),
                        options = DefaultLibraryChip.entries,
                        selectedOption = DefaultLibraryChip.valueOf(prefs.defaultLibraryChip.value),
                        optionToString = { it.displayName },
                        onOptionSelected = { prefs.defaultLibraryChip.value = it.name },
                    ),
                ),
        )

        // Audio section
        SettingsSubScreenGroup(
            title = stringResource(R.string.player_settings_audio),
            items =
                listOf(
                    IntegerChooserSettingsItem(
                        title = stringResource(R.string.player_settings_crossfade_duration),
                        description = stringResource(R.string.player_settings_crossfade_description),
                        value = prefs.crossfadeDuration.value.toInt(),
                        valueRange = 0f..15f,
                        steps = 14,
                        isPercentage = false,
                        onValueChange = { prefs.crossfadeDuration.value = it.toFloat() },
                    ),
                    ListChooserSettingsItem(
                        title = stringResource(R.string.player_settings_audio_quality),
                        options = AudioQuality.entries,
                        selectedOption = AudioQuality.valueOf(prefs.audioQuality.value),
                        optionToString = {
                            when (it) {
                                AudioQuality.AUTO -> stringResource(R.string.player_settings_audio_quality_auto)
                                AudioQuality.HIGH -> stringResource(R.string.player_settings_audio_quality_high)
                                AudioQuality.LOW -> stringResource(R.string.player_settings_audio_quality_low)
                            }
                        },
                        onOptionSelected = { prefs.audioQuality.value = it.name },
                    ),
                ),
        )
    }
}
