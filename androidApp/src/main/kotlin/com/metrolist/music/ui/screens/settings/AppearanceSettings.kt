/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSettings(
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    var dynamicTheme by remember { mutableStateOf(true) }
    var darkMode by remember { mutableStateOf(false) }
    var pureBlack by remember { mutableStateOf(false) }
    var cropAlbumArt by remember { mutableStateOf(true) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Appearance") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Theme Section
            Material3SettingsGroup(
                title = "Theme",
                items = listOf(
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Dynamic Theme") },
                        description = { Text("Use colors from album artwork") },
                        onClick = { dynamicTheme = !dynamicTheme },
                        trailingContent = {
                            Switch(
                                checked = dynamicTheme,
                                onCheckedChange = { dynamicTheme = it }
                            )
                        }
                    ),
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Dark Mode") },
                        description = { Text("Use dark theme") },
                        onClick = { darkMode = !darkMode },
                        trailingContent = {
                            Switch(
                                checked = darkMode,
                                onCheckedChange = { darkMode = it }
                            )
                        }
                    ),
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Pure Black") },
                        description = { Text("Use pure black background in dark mode") },
                        onClick = { pureBlack = !pureBlack },
                        trailingContent = {
                            Switch(
                                checked = pureBlack,
                                onCheckedChange = { pureBlack = it },
                                enabled = darkMode
                            )
                        }
                    )
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Display Section
            Material3SettingsGroup(
                title = "Display",
                items = listOf(
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Crop Album Art") },
                        description = { Text("Crop album artwork to square") },
                        onClick = { cropAlbumArt = !cropAlbumArt },
                        trailingContent = {
                            Switch(
                                checked = cropAlbumArt,
                                onCheckedChange = { cropAlbumArt = it }
                            )
                        }
                    ),
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Grid Size") },
                        description = { Text("Adjust grid item size") },
                        onClick = { /* TODO: Show grid size dialog */ }
                    ),
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Density Scale") },
                        description = { Text("Adjust interface density") },
                        onClick = { /* TODO: Show density scale dialog */ }
                    )
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Lyrics Section
            Material3SettingsGroup(
                title = "Lyrics",
                items = listOf(
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Lyrics Text Size") },
                        description = { Text("Adjust lyrics font size") },
                        onClick = { /* TODO: Show text size dialog */ }
                    ),
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Lyrics Animation") },
                        description = { Text("Lyrics scroll and highlight animation") },
                        onClick = { /* TODO: Show animation options */ }
                    ),
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Glow Effect") },
                        description = { Text("Add glow effect to active lyrics") },
                        onClick = { /* TODO: Toggle glow effect */ }
                    )
                )
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}