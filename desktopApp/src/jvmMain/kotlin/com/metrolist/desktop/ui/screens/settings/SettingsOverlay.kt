/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons

private enum class SettingsSection(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val screen: @Composable (ColorScheme) -> Unit,
) {
    APPEARANCE(
        "Appearance",
        "Theme, colors, and visual preferences",
        MetrolistIcons.Outlined.Palette,
        { cs -> AppearanceSettingsScreen(cs) },
    ),
    PLAYER(
        "Player & Audio",
        "Playback settings and audio preferences",
        MetrolistIcons.Outlined.PlayArrow,
        { cs -> PlayerSettingsScreen(cs) },
    ),
    CONTENT(
        "Content & Filters",
        "Content filtering and display options",
        MetrolistIcons.Outlined.Language,
        { cs -> ContentSettingsScreen(cs) },
    ),
    LYRICS(
        "Lyrics",
        "Lyrics providers and priority settings",
        MetrolistIcons.Outlined.Translate,
        { cs -> LyricsSettingsScreen(cs) },
    ),
    PRIVACY(
        "Privacy",
        "History and data privacy controls",
        MetrolistIcons.Outlined.Security,
        { cs -> PrivacySettingsScreen(cs) },
    ),
    STORAGE(
        "Storage",
        "Cache management and storage settings",
        MetrolistIcons.Outlined.Storage,
        { cs -> StorageSettingsScreen(cs) },
    ),
    BACKUP_RESTORE(
        "Backup and restore",
        "Export or restore app data",
        MetrolistIcons.Outlined.SettingsBackupRestore,
        { cs -> BackupRestoreSettingsScreen(cs) },
    ),
    UPDATES("Updates", "App update settings", MetrolistIcons.Outlined.Update, { cs -> UpdatesSettingsScreen(cs) }),
    DEVTOOLS("Devtools", "Playback client diagnostics", MetrolistIcons.Outlined.Adb, { cs -> DevtoolsSettingsScreen(cs) }),
    ABOUT("About Metrolist", "App information and release notes", MetrolistIcons.Outlined.Info, { cs -> AboutScreen(cs) }),
}

@Composable
fun SettingsOverlay(colorScheme: ColorScheme) {
    var devtoolsUnlocked by remember { mutableStateOf(Settings.shared.devtoolsUnlocked) }

    val sections =
        SettingsSection.entries.map {
            OverlaySection(
                title = it.title,
                subtitle = it.subtitle,
                icon = it.icon,
                content = it.screen,
            )
        }

    OverlayScaffold(
        title = "Settings",
        onDismiss = { UiState.showSettings = false },
        sections = sections,
        colorScheme = colorScheme,
        searchLabel = "Search settings",
        sectionVisible = { index ->
            SettingsSection.entries[index] != SettingsSection.DEVTOOLS || devtoolsUnlocked
        },
        content = { index ->
            if (UiState.showThemeSettings) {
                ThemeSettingsScreen()
            } else if (SettingsSection.entries[index] == SettingsSection.ABOUT) {
                AboutScreen(
                    colorScheme = colorScheme,
                    onDevtoolsUnlocked = { devtoolsUnlocked = true },
                )
            } else {
                sections[index].content(colorScheme)
            }
        },
    )
}
