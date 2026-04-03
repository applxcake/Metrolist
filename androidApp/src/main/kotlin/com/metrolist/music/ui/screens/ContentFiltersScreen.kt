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
fun ContentFiltersScreen(onNavigateBack: () -> Unit) {
    val prefs = getPreferences()

    SettingsSubScreen(
        title = "Content & Filters",
        onNavigateBack = onNavigateBack
    ) {
        Material3SettingsGroup(
            title = "Localization",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.language),
                    title = { Text("Default content language") },
                    description = { Text("Current: ${LanguageCodeToName[prefs.contentLanguage.value] ?: prefs.contentLanguage.value}") },
                    onClick = { /* TODO: Show dialog */ }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.cloud),
                    title = { Text("Default content country") },
                    description = { Text("Current: ${CountryCodeToName[prefs.contentCountry.value] ?: prefs.contentCountry.value}") },
                    onClick = { /* TODO: Show dialog */ }
                )
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Content Filtering",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.explicit),
                    title = { Text("Hide explicit content") },
                    description = { Text("Filters songs marked as explicit from search and recommendations") },
                    trailingContent = {
                        Switch(
                            checked = prefs.hideExplicit.value,
                            onCheckedChange = { prefs.hideExplicit.value = it }
                        )
                    },
                    onClick = { prefs.hideExplicit.value  = !prefs.hideExplicit.value }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.play),
                    title = { Text("Hide video songs") },
                    description = { Text("Hides songs that are music videos rather than audio tracks") },
                    trailingContent = {
                        Switch(
                            checked = prefs.hideVideoSongs.value,
                            onCheckedChange = { prefs.hideVideoSongs.value = it }
                        )
                    },
                    onClick = { prefs.hideVideoSongs.value = !prefs.hideVideoSongs.value }
                )
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Artist Page Display",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.info),
                    title = { Text("Show artist description") },
                    description = { Text("Displays artist biography and description on artist pages") },
                    trailingContent = {
                        Switch(
                            checked = prefs.showArtistDescription.value,
                            onCheckedChange = { prefs.showArtistDescription.value = it }
                        )
                    },
                    onClick = { prefs.showArtistDescription.value = !prefs.showArtistDescription.value }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.group),
                    title = { Text("Show subscriber count") },
                    description = { Text("Displays subscriber count on artist pages") },
                    trailingContent = {
                        Switch(
                            checked = prefs.showArtistSubscriberCount.value,
                            onCheckedChange = { prefs.showArtistSubscriberCount.value = it }
                        )
                    },
                    onClick = { prefs.showArtistSubscriberCount.value = !prefs.showArtistSubscriberCount.value }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.play),
                    title = { Text("Show monthly listeners") },
                    description = { Text("Displays monthly listener count on artist pages") },
                    trailingContent = {
                        Switch(
                            checked = prefs.showMonthlyListeners.value,
                            onCheckedChange = { prefs.showMonthlyListeners.value = it }
                        )
                    },
                    onClick = { prefs.showMonthlyListeners.value = !prefs.showMonthlyListeners.value }
                )
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Home Page",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.shuffle),
                    title = { Text("Randomize home order") },
                    description = { Text("Randomizes the order of content sections on the home screen") },
                    trailingContent = {
                        Switch(
                            checked = prefs.randomizeHomeOrder.value,
                            onCheckedChange = { prefs.randomizeHomeOrder.value = it }
                        )
                    },
                    onClick = { prefs.randomizeHomeOrder.value = !prefs.randomizeHomeOrder.value }
                )
            )
        )
    }
}
