/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.metrolist.music.R
import com.metrolist.music.constants.*
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem
import com.metrolist.music.utils.rememberPreference

@Composable
fun IntegrationsScreen(onNavigateBack: () -> Unit) {
    var discordRpcEnabled by rememberPreference(EnableDiscordRPCKey, false)
    var lastfmScrobblingEnabled by rememberPreference(EnableLastFMScrobblingKey, false)
    var lastfmUsername by rememberPreference(LastFMUsernameKey, "")
    var checkForUpdates by rememberPreference(CheckForUpdatesKey, true)

    SettingsSubScreen(
        title = "Integrations",
        onNavigateBack = onNavigateBack
    ) {
        Material3SettingsGroup(
            title = "Discord Rich Presence",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.discord),
                    title = { Text("Enable Discord RPC") },
                    description = { Text("Shows what you're listening to in Discord") },
                    trailingContent = {
                        Switch(
                            checked = discordRpcEnabled,
                            onCheckedChange = { discordRpcEnabled = it }
                        )
                    },
                    onClick = { discordRpcEnabled = !discordRpcEnabled }
                )
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Last.fm Scrobbling",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.music_note),
                    title = { Text("Last.fm scrobbling") },
                    description = { Text(if (lastfmUsername.isNotBlank()) "Signed in as $lastfmUsername" else "Not connected") },
                    trailingContent = {
                        Switch(
                            checked = lastfmScrobblingEnabled,
                            onCheckedChange = { lastfmScrobblingEnabled = it }
                        )
                    },
                    onClick = { lastfmScrobblingEnabled = !lastfmScrobblingEnabled }
                )
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Updates",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.update),
                    title = { Text("Check for updates") },
                    description = { Text("Automatically checks for new app versions") },
                    trailingContent = {
                        Switch(
                            checked = checkForUpdates,
                            onCheckedChange = { checkForUpdates = it }
                        )
                    },
                    onClick = { checkForUpdates = !checkForUpdates }
                )
            )
        )
    }
}
