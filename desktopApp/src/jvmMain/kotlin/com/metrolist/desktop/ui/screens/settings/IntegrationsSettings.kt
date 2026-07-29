/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.DiscordRpcState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons

@Composable
fun IntegrationsSettingsScreen(colorScheme: ColorScheme) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(32.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Integrations",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        item {
            SettingsGroup(title = "Discord Rich Presence", colorScheme = colorScheme) {
                SettingsToggleWithIcon(
                    title = "Enable Discord RPC",
                    subtitle = "Shows what you're listening to in Discord",
                    icon = MetrolistIcons.Outlined.Forum,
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
        }

        item { Spacer(Modifier.height(16.dp)) }

        item {
            SettingsGroup(title = "Scrobbling", colorScheme = colorScheme) {
                SettingsNavigationWithIcon(
                    title = "Last.fm & ListenBrainz",
                    subtitle = "Configure scrobbling accounts and Now Playing updates",
                    icon = MetrolistIcons.Outlined.MusicNote,
                    colorScheme = colorScheme,
                    onClick = { UiState.showLastFmSettings = true },
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }

        item {
            SettingsGroup(title = "Updates", colorScheme = colorScheme) {
                SettingsToggleWithIcon(
                    title = "Check for updates",
                    subtitle = "Automatically checks for new app versions",
                    icon = MetrolistIcons.Outlined.Update,
                    checked = Settings.shared.checkForUpdates,
                    onCheckedChange = {
                        Settings.shared.checkForUpdates = it
                        if (it) AppState.checkForUpdates()
                    },
                    colorScheme = colorScheme,
                )

                if (UiState.availableUpdate != null) {
                    SettingsNavigationWithIcon(
                        title =
                            when {
                                UiState.isDownloadingUpdate -> "Downloading update manager"
                                UiState.updateDownloadError != null -> "Update failed"
                                else -> "Update available"
                            },
                        subtitle = UiState.updateDownloadError ?: "Version ${UiState.availableUpdate} is available",
                        icon = MetrolistIcons.Outlined.NewReleases,
                        colorScheme = colorScheme,
                        onClick = { AppState.installUpdate() },
                    )
                }
            }
        }
    }
}
