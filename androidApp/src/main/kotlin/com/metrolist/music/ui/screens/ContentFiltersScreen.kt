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
fun ContentFiltersScreen(onNavigateBack: () -> Unit) {
    var contentLanguage by rememberPreference(ContentLanguageKey, "en")
    var contentCountry by rememberPreference(ContentCountryKey, "US")
    
    var hideExplicit by rememberPreference(HideExplicitKey, false)
    var hideVideoSongs by rememberPreference(HideVideoSongsKey, false)
    
    var showArtistDescription by rememberPreference(ShowArtistDescriptionKey, true)
    var showArtistSubscriberCount by rememberPreference(ShowArtistSubscriberCountKey, true)
    var showMonthlyListeners by rememberPreference(ShowMonthlyListenersKey, true)
    
    var randomizeHomeOrder by rememberPreference(RandomizeHomeOrderKey, false)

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
                    description = { Text("Current: ${LanguageCodeToName[contentLanguage] ?: contentLanguage}") },
                    onClick = { /* TODO: Show dialog */ }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.cloud),
                    title = { Text("Default content country") },
                    description = { Text("Current: ${CountryCodeToName[contentCountry] ?: contentCountry}") },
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
                            checked = hideExplicit,
                            onCheckedChange = { hideExplicit = it }
                        )
                    },
                    onClick = { hideExplicit = !hideExplicit }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.play),
                    title = { Text("Hide video songs") },
                    description = { Text("Hides songs that are music videos rather than audio tracks") },
                    trailingContent = {
                        Switch(
                            checked = hideVideoSongs,
                            onCheckedChange = { hideVideoSongs = it }
                        )
                    },
                    onClick = { hideVideoSongs = !hideVideoSongs }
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
                            checked = showArtistDescription,
                            onCheckedChange = { showArtistDescription = it }
                        )
                    },
                    onClick = { showArtistDescription = !showArtistDescription }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.group),
                    title = { Text("Show subscriber count") },
                    description = { Text("Displays subscriber count on artist pages") },
                    trailingContent = {
                        Switch(
                            checked = showArtistSubscriberCount,
                            onCheckedChange = { showArtistSubscriberCount = it }
                        )
                    },
                    onClick = { showArtistSubscriberCount = !showArtistSubscriberCount }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.play),
                    title = { Text("Show monthly listeners") },
                    description = { Text("Displays monthly listener count on artist pages") },
                    trailingContent = {
                        Switch(
                            checked = showMonthlyListeners,
                            onCheckedChange = { showMonthlyListeners = it }
                        )
                    },
                    onClick = { showMonthlyListeners = !showMonthlyListeners }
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
                            checked = randomizeHomeOrder,
                            onCheckedChange = { randomizeHomeOrder = it }
                        )
                    },
                    onClick = { randomizeHomeOrder = !randomizeHomeOrder }
                )
            )
        )
    }
}
