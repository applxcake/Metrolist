/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem

@Composable
fun ContentFiltersSettingsScreen(onNavigateBack: () -> Unit) {
    // Stubbed state variables for demonstration
    var enableExplicitFilter by remember { mutableStateOf(false) }
    var enableLanguageFilter by remember { mutableStateOf(true) }
    var enableGenreFilter by remember { mutableStateOf(false) }
    var enableDurationFilter by remember { mutableStateOf(false) }
    var selectedLanguageFilter by remember { mutableStateOf("All Languages") }

    LegacySettingsSubScreen(
        title = "Content & Filters",
        onNavigateBack = onNavigateBack,
    ) {
        Material3SettingsGroup(
            title = "Content Filtering",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Filter explicit content") },
                        description = { Text("Hide songs with explicit lyrics") },
                        trailingContent = {
                            Switch(
                                checked = enableExplicitFilter,
                                onCheckedChange = { enableExplicitFilter = it },
                            )
                        },
                        onClick = { enableExplicitFilter = !enableExplicitFilter },
                    ),
                    Material3SettingsItem(
                        title = { Text("Language filter") },
                        description = { Text("Current: $selectedLanguageFilter") },
                        onClick = { /* TODO: Show language selection */ },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Advanced Filters",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Genre filtering") },
                        description = { Text("Filter content by music genre") },
                        trailingContent = {
                            Switch(
                                checked = enableGenreFilter,
                                onCheckedChange = { enableGenreFilter = it },
                            )
                        },
                        onClick = { enableGenreFilter = !enableGenreFilter },
                    ),
                    Material3SettingsItem(
                        title = { Text("Duration filtering") },
                        description = { Text("Filter songs by length") },
                        trailingContent = {
                            Switch(
                                checked = enableDurationFilter,
                                onCheckedChange = { enableDurationFilter = it },
                            )
                        },
                        onClick = { enableDurationFilter = !enableDurationFilter },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Recommendations",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Improve recommendations") },
                        description = { Text("Use filters to enhance music suggestions") },
                        trailingContent = {
                            Switch(
                                checked = enableLanguageFilter,
                                onCheckedChange = { enableLanguageFilter = it },
                            )
                        },
                        onClick = { enableLanguageFilter = !enableLanguageFilter },
                    ),
                ),
        )
    }
}
