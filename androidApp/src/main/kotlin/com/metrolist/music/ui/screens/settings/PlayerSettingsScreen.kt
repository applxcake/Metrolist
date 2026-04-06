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

/**
 * Example Player Settings screen demonstrating the settings sub-screen components.
 * This serves as a reference implementation for creating new settings sub-screens.
 */
@Composable
fun PlayerSettingsScreen(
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
        title = "Player",
        onNavigateBack = onNavigateBack,
    ) {
        // Player section
        SettingsSubScreenGroup(
            title = "Player",
            items =
                listOf(
                    // Navigation item to sub-screen
                    NavigationSettingsItem(
                        title = "Player style",
                        description = "Player, cover, background, slider, button colors",
                        onClick = onNavigateToPlayerStyle,
                    ),
                    // Switch items
                    SwitchSettingsItem(
                        title = "Hide player thumbnail",
                        description = "Replace album artwork with app logo player",
                        checked = hidePlayerThumbnail,
                        onCheckedChange = { hidePlayerThumbnail = it },
                    ),
                    SwitchSettingsItem(
                        title = "Enable swipe to change track",
                        checked = enableSwipeToChangeTrack,
                        onCheckedChange = { enableSwipeToChangeTrack = it },
                    ),
                    // Integer/Percentage chooser
                    IntegerChooserSettingsItem(
                        title = "Mini player swipe sensitivity",
                        value = swipeSensitivity,
                        valueRange = 0f..100f,
                        steps = 99,
                        isPercentage = true,
                        onValueChange = { swipeSensitivity = it },
                    ),
                ),
        )

        // Misc section
        SettingsSubScreenGroup(
            title = "Misc",
            items =
                listOf(
                    // List chooser with enum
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
                ),
        )

        // Audio section with more examples
        SettingsSubScreenGroup(
            title = "Audio",
            items =
                listOf(
                    // Raw integer chooser (not percentage)
                    IntegerChooserSettingsItem(
                        title = "Crossfade duration",
                        description = "Seconds of overlap between songs",
                        value = 5,
                        valueRange = 0f..15f,
                        steps = 14,
                        isPercentage = false,
                        onValueChange = { /* Save to preferences */ },
                    ),
                    // List chooser with custom type
                    ListChooserSettingsItem(
                        title = "Audio quality",
                        options = AudioQuality.entries,
                        selectedOption = AudioQuality.AUTO,
                        optionToString = {
                            when (it) {
                                AudioQuality.AUTO -> "Auto"
                                AudioQuality.HIGH -> "High"
                                AudioQuality.LOW -> "Low"
                            }
                        },
                        onOptionSelected = { /* Save to preferences */ },
                    ),
                ),
        )
    }
}
