/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FontDownload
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
import com.metrolist.shared.constants.useGoogleSans

@Composable
fun AppearanceScreen(onNavigateBack: () -> Unit) {
    var enableHighRefreshRate by rememberPreference(EnableHighRefreshRateKey, false)
    var dynamicTheme by rememberPreference(DynamicThemeKey, true)
    var pureBlack by rememberPreference(PureBlackKey, false)
    var pureBlackMiniPlayer by rememberPreference(PureBlackMiniPlayerKey, false)
    var hidePlayerThumbnail by rememberPreference(HidePlayerThumbnailKey, false)
    var cropAlbumArt by rememberPreference(CropAlbumArtKey, false)
    var sliderStyle by rememberPreference(SliderStyleKey, "DEFAULT")
    var useGoogleSans by rememberPreference(useGoogleSans, false)

    SettingsSubScreen(
        title = "Appearance",
        onNavigateBack = onNavigateBack
    ) {
        Material3SettingsGroup(
            title = "Display",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.album),
                    title = { Text("Use Google Sans") },
                    description = { Text("Uses Google Sans instead of the system's default font") },
                    trailingContent = {
                        Switch(
                            checked = useGoogleSans,
                            onCheckedChange = { useGoogleSans = it }
                        )
                    },
                    onClick = { useGoogleSans != useGoogleSans }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.speed),
                    title = { Text("Enable high refresh rate") },
                    description = { Text("Higher refresh rates provide smoother visual experience") },
                    trailingContent = {
                        Switch(
                            checked = enableHighRefreshRate,
                            onCheckedChange = { enableHighRefreshRate = it }
                        )
                    },
                    onClick = { enableHighRefreshRate = !enableHighRefreshRate }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.palette),
                    title = { Text("Enable dynamic theme") },
                    description = { Text("Uses colors from album artwork and system accent color") },
                    trailingContent = {
                        Switch(
                            checked = dynamicTheme,
                            onCheckedChange = { dynamicTheme = it }
                        )
                    },
                    onClick = { dynamicTheme = !dynamicTheme }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.contrast),
                    title = { Text("Pure Black") },
                    description = { Text("Use pure black background in dark mode (Night Mode)") },
                    trailingContent = {
                        Switch(
                            checked = pureBlack,
                            onCheckedChange = { pureBlack = it }
                        )
                    },
                    onClick = { pureBlack = !pureBlack }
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
                            checked = pureBlackMiniPlayer,
                            onCheckedChange = { pureBlackMiniPlayer = it }
                        )
                    },
                    onClick = { pureBlackMiniPlayer = !pureBlackMiniPlayer }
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
                            checked = hidePlayerThumbnail,
                            onCheckedChange = { hidePlayerThumbnail = it }
                        )
                    },
                    onClick = { hidePlayerThumbnail = !hidePlayerThumbnail }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.crop),
                    title = { Text("Crop album art") },
                    description = { Text("Crop album artwork to fit player interface") },
                    trailingContent = {
                        Switch(
                            checked = cropAlbumArt,
                            onCheckedChange = { cropAlbumArt = it }
                        )
                    },
                    onClick = { cropAlbumArt = !cropAlbumArt }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.tune),
                    title = { Text("Slider Style") },
                    description = { Text("Current: $sliderStyle") },
                    onClick = { /* TODO: Show dialog */ }
                )
            )
        )
    }
}
