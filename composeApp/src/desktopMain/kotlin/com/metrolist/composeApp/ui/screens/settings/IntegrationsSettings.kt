/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.screens.settings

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
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Update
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
import com.metrolist.shared.settings.Settings
import com.metrolist.composeApp.state.AppState
import com.metrolist.composeApp.state.UiState
import com.metrolist.composeApp.state.DiscordRpcState

@Composable
fun IntegrationsSettingsScreen(colorScheme: ColorScheme) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { UiState.showIntegrationsSettings = false }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                "Integrations",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        SettingsGroup(title = "Discord Rich Presence", colorScheme = colorScheme) {
            SettingsToggleWithIcon(
                title = "Enable Discord RPC",
                subtitle = "Shows what you're listening to in Discord",
                icon = Icons.Outlined.Forum,
                checked = DiscordRpcState.discordRpcEnabled,
                onCheckedChange = { DiscordRpcState.toggleDiscordRpc(it) },
                colorScheme = colorScheme,
            )

            if (DiscordRpcState.discordRpcEnabled) {
                Column(modifier = Modifier.padding(start = 16.dp)) {
                    SettingsToggle(
                        title = "Show buttons",
                        subtitle = "Displays buttons in Discord status (visible to others)",
                        checked = DiscordRpcState.discordRpcShowButtons,
                        onCheckedChange = { DiscordRpcState.toggleDiscordRpcShowButtons(it) },
                        colorScheme = colorScheme,
                    )

                    if (DiscordRpcState.discordRpcShowButtons) {
                        Spacer(Modifier.height(8.dp))

                        SettingsToggle(
                            title = "Show button 1",
                            subtitle = "\"Listen on YouTube Music\" button",
                            checked = DiscordRpcState.discordRpcButton1Visible,
                            onCheckedChange = { DiscordRpcState.toggleDiscordRpcButton1Visible(it) },
                            colorScheme = colorScheme,
                        )

                        SettingsToggle(
                            title = "Show button 2",
                            subtitle = "\"View on Metrolist Desktop\" button",
                            checked = DiscordRpcState.discordRpcButton2Visible,
                            onCheckedChange = { DiscordRpcState.toggleDiscordRpcButton2Visible(it) },
                            colorScheme = colorScheme,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        SettingsGroup(title = "Last.fm Scrobbling", colorScheme = colorScheme) {
            SettingsNavigationWithIcon(
                title = "Last.fm settings",
                subtitle = if (Settings.shared.lastFmUsername.isNotBlank()) "Signed in as ${Settings.shared.lastFmUsername}" else "Not connected",
                icon = Icons.Outlined.MusicNote,
                colorScheme = colorScheme,
                onClick = { UiState.showLastFmSettings = true },
            )
        }

        Spacer(Modifier.height(16.dp))

        SettingsGroup(title = "Updates", colorScheme = colorScheme) {
            SettingsToggleWithIcon(
                title = "Check for updates",
                subtitle = "Automatically checks for new app versions",
                icon = Icons.Outlined.Update,
                checked = Settings.shared.checkForUpdates,
                onCheckedChange = { Settings.shared.checkForUpdates = it },
                colorScheme = colorScheme,
            )

            if (UiState.availableUpdate != null) {
                SettingsNavigationWithIcon(
                    title = "Update available",
                    subtitle = "Version ${UiState.availableUpdate} is available",
                    icon = Icons.Outlined.NewReleases,
                    colorScheme = colorScheme,
                    onClick = { AppState.openUpdatePage() },
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}
