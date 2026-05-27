/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.composeApp.state.AppState
import com.metrolist.composeApp.ui.screens.settings.AboutScreen
import com.metrolist.composeApp.ui.screens.settings.AppearanceSettingsScreen
import com.metrolist.composeApp.ui.screens.settings.ContentSettingsScreen
import com.metrolist.composeApp.ui.screens.settings.ListenTogetherSettingsScreen
import com.metrolist.composeApp.ui.screens.settings.LyricsSettingsScreen
import com.metrolist.composeApp.ui.screens.settings.PlayerSettingsScreen
import com.metrolist.composeApp.ui.screens.settings.PrivacySettingsScreen
import com.metrolist.composeApp.ui.screens.settings.SettingsGroup
import com.metrolist.composeApp.ui.screens.settings.SettingsNavigationWithIcon
import com.metrolist.composeApp.ui.screens.settings.StorageSettingsScreen
import com.metrolist.composeApp.ui.screens.settings.ThemeSettingsScreen
import com.metrolist.composeApp.state.UiState

@Composable
fun SettingsScreen(colorScheme: ColorScheme) {
    when {
        UiState.showThemeSettings -> {
            ThemeSettingsScreen(colorScheme)
        }

        UiState.showAppearanceSettings -> {
            AppearanceSettingsScreen(colorScheme)
        }

        UiState.showPlayerSettings -> {
            PlayerSettingsScreen(colorScheme)
        }

        UiState.showContentSettings -> {
            ContentSettingsScreen(colorScheme)
        }

        UiState.showLyricsSettings -> {
            LyricsSettingsScreen(colorScheme)
        }

        UiState.showPrivacySettings -> {
            PrivacySettingsScreen(colorScheme)
        }

        UiState.showStorageSettings -> {
            StorageSettingsScreen(colorScheme)
        }

        UiState.showAboutSettings -> {
            AboutScreen(colorScheme)
        }

        UiState.showListenTogetherSettings -> {
            ListenTogetherSettingsScreen(colorScheme)
        }

        else -> {
            val scrollState = rememberScrollState()

            Column(
                modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(scrollState),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { UiState.showSettings = false }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        "Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }

                SettingsGroup(title = "User Interface", colorScheme = colorScheme) {
                    SettingsNavigationWithIcon(
                        title = "Appearance",
                        subtitle = "Theme, colors, and visual preferences",
                        icon = Icons.Outlined.Palette,
                        colorScheme = colorScheme,
                        onClick = { UiState.showAppearanceSettings = true },
                    )
                }

                Spacer(Modifier.height(16.dp))

                SettingsGroup(title = "Player & Content", colorScheme = colorScheme) {
                    SettingsNavigationWithIcon(
                        title = "Player & Audio",
                        subtitle = "Playback settings and audio preferences",
                        icon = Icons.Outlined.PlayArrow,
                        colorScheme = colorScheme,
                        onClick = { UiState.showPlayerSettings = true },
                    )
                    SettingsNavigationWithIcon(
                        title = "Content & Filters",
                        subtitle = "Content filtering and display options",
                        icon = Icons.Outlined.Language,
                        colorScheme = colorScheme,
                        onClick = { UiState.showContentSettings = true },
                    )
                    SettingsNavigationWithIcon(
                        title = "Lyrics",
                        subtitle = "Lyrics providers and priority settings",
                        icon = Icons.Outlined.Translate,
                        colorScheme = colorScheme,
                        onClick = { UiState.showLyricsSettings = true },
                    )
                }

                Spacer(Modifier.height(16.dp))

                SettingsGroup(title = "Social", colorScheme = colorScheme) {
                    SettingsNavigationWithIcon(
                        title = "Listen Together",
                        subtitle = "Shared listening sessions and sync settings",
                        icon = Icons.Outlined.People,
                        colorScheme = colorScheme,
                        onClick = { UiState.showListenTogetherSettings = true },
                    )
                }

                Spacer(Modifier.height(16.dp))

                SettingsGroup(title = "Privacy & Security", colorScheme = colorScheme) {
                    SettingsNavigationWithIcon(
                        title = "Privacy",
                        subtitle = "History and data privacy controls",
                        icon = Icons.Outlined.Security,
                        colorScheme = colorScheme,
                        onClick = { UiState.showPrivacySettings = true },
                    )
                }

                Spacer(Modifier.height(16.dp))

                SettingsGroup(title = "Storage & Data", colorScheme = colorScheme) {
                    SettingsNavigationWithIcon(
                        title = "Storage",
                        subtitle = "Cache management and storage settings",
                        icon = Icons.Outlined.Storage,
                        colorScheme = colorScheme,
                        onClick = { UiState.showStorageSettings = true },
                    )
                }

                Spacer(Modifier.height(16.dp))

                SettingsGroup(title = "System & About", colorScheme = colorScheme) {
                    SettingsNavigationWithIcon(
                        title = "About",
                        subtitle = "App information and updates",
                        icon = Icons.Outlined.Info,
                        colorScheme = colorScheme,
                        onClick = { UiState.showAboutSettings = true },
                    )
                }
            }
        }
    }
}
