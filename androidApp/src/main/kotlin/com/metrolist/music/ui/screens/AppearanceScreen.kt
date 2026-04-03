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

@Composable
fun AppearanceScreen(onNavigateBack: () -> Unit) {
    val prefs = getPreferences()

    SettingsSubScreen(
        title = "Appearance",
        onNavigateBack = onNavigateBack
    ) {
        /* TODO: make all of the options work (google sans already works) */
        Material3SettingsGroup(
            title = "Display",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.album),
                    title = { Text("Use Google Sans") },
                    description = { Text("Uses Google Sans instead of the system's default font") },
                    trailingContent = {
                        Switch(
                            checked = prefs.useGoogleSans.value,
                            onCheckedChange = { prefs.useGoogleSans.value = it }
                        )
                    },
                    onClick = { prefs.useGoogleSans.value != prefs.useGoogleSans.value }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.speed),
                    title = { Text("Enable high refresh rate") },
                    description = { Text("Higher refresh rates provide smoother visual experience") },
                    trailingContent = {
                        Switch(
                            checked = prefs.enableHighRefreshRate.value,
                            onCheckedChange = { prefs.enableHighRefreshRate.value = it }
                        )
                    },
                    onClick = { prefs.enableHighRefreshRate.value = !prefs.enableHighRefreshRate.value }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.palette),
                    title = { Text("Enable dynamic theme") },
                    description = { Text("Uses colors from album artwork and system accent color") },
                    trailingContent = {
                        Switch(
                            checked = prefs.dynamicTheme.value,
                            onCheckedChange = { prefs.dynamicTheme.value = it }
                        )
                    },
                    onClick = { prefs.dynamicTheme.value = !prefs.dynamicTheme.value }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.contrast),
                    title = { Text("Pure Black") },
                    description = { Text("Use pure black background in dark mode (Night Mode)") },
                    trailingContent = {
                        Switch(
                            checked = prefs.pureBlack.value,
                            onCheckedChange = { prefs.pureBlack.value = it }
                        )
                    },
                    onClick = { prefs.pureBlack.value = !prefs.pureBlack.value }
                )
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Layouts",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.contrast),
                    title = { Text("Pure black mini-player") },
                    description = { Text("Dark theme mini-player uses pure black background") },
                    trailingContent = {
                        Switch(
                            checked = prefs.pureBlackMiniPlayer.value,
                            onCheckedChange = { prefs.pureBlackMiniPlayer.value = it }
                        )
                    },
                    onClick = { prefs.pureBlackMiniPlayer.value = !prefs.pureBlackMiniPlayer.value }
                )
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Player",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.hide_image),
                    title = { Text("Hide player thumbnail") },
                    description = { Text("Hide album artwork in the player interface") },
                    trailingContent = {
                        Switch(
                            checked = prefs.hidePlayerThumbnail.value,
                            onCheckedChange = { prefs.hidePlayerThumbnail.value = it }
                        )
                    },
                    onClick = { prefs.hidePlayerThumbnail.value = !prefs.hidePlayerThumbnail.value }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.crop),
                    title = { Text("Crop album art") },
                    description = { Text("Crop album artwork to fit player interface") },
                    trailingContent = {
                        Switch(
                            checked = prefs.cropAlbumArt.value,
                            onCheckedChange = { prefs.cropAlbumArt.value = it }
                        )
                    },
                    onClick = { prefs.cropAlbumArt.value = !prefs.cropAlbumArt.value }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.tune),
                    title = { Text("Slider Style") },
                    description = { Text("Current: ${prefs.sliderStyle.value}") },
                    onClick = { /* TODO: Show dialog */ }
                )
            )
        )
    }
}
