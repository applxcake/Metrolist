package com.metrolist.music.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Headset
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.metrolist.music.R
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToAppearance: () -> Unit,
    onNavigateToPlayerAudio: () -> Unit,
    onNavigateToContentFilters: () -> Unit,
    onNavigateToAiTranslation: () -> Unit,
    onNavigateToPrivacy: () -> Unit,
    onNavigateToStorage: () -> Unit,
    onNavigateToBackupRestore: () -> Unit,
    onNavigateToAccount: () -> Unit,
    onNavigateToIntegrations: () -> Unit,
    onNavigateToUpdates: () -> Unit,
    onNavigateToAbout: () -> Unit
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            item {
                Material3SettingsGroup(
                    title = "User Interface",
                    items = listOf(
                        Material3SettingsItem(
                            Icons.Outlined.Palette,
                            title = { Text("Appearance") },
                            description = { Text("Theme, colors, and visual preferences") },
                            onClick = onNavigateToAppearance
                        )
                    )
                )
            }

            item {
                Material3SettingsGroup(
                    title = "Player & Content",
                    items = listOf(
                        Material3SettingsItem(
                            Icons.Outlined.Headset,
                            title = { Text("Player & Audio") },
                            description = { Text("Playback settings and audio preferences") },
                            onClick = onNavigateToPlayerAudio
                        ),
                        Material3SettingsItem(
                            Icons.Outlined.Tune,
                            title = { Text("Content & Filters") },
                            description = { Text("Content filtering and display options") },
                            onClick = onNavigateToContentFilters
                        ),
                        Material3SettingsItem(
                            Icons.Outlined.Translate,
                            title = { Text("AI & Translation") },
                            description = { Text("AI-powered lyrics translation settings") },
                            onClick = onNavigateToAiTranslation
                        )
                    )
                )
            }

            item {
                Material3SettingsGroup(
                    title = "Privacy & Account",
                    items = listOf(
                        Material3SettingsItem(
                            Icons.Outlined.Lock,
                            title = { Text("Privacy") },
                            description = { Text("Listening history and data privacy controls") },
                            onClick = onNavigateToPrivacy
                        ),
                        Material3SettingsItem(
                            Icons.Outlined.Person,
                            title = { Text("Account") },
                            description = { Text("Google account and authentication") },
                            onClick = onNavigateToAccount
                        )
                    )
                )
            }

            item {
                Material3SettingsGroup(
                    title = "Data & Storage",
                    items = listOf(
                        Material3SettingsItem(
                            Icons.Outlined.Storage,
                            title = { Text("Storage") },
                            description = { Text("Cache management and storage settings") },
                            onClick = onNavigateToStorage
                        ),
                        Material3SettingsItem(
                            Icons.Outlined.Backup,
                            title = { Text("Backup & Restore") },
                            description = { Text("Data backup and restore options") },
                            onClick = onNavigateToBackupRestore
                        ),
                        Material3SettingsItem(
                            Icons.Outlined.Link,
                            title = { Text("Integrations") },
                            description = { Text("Discord, Last.fm, and other services") },
                            onClick = onNavigateToIntegrations
                        )
                    )
                )
            }

            item {
                Material3SettingsGroup(
                    title = "About",
                    items = listOf(
                        Material3SettingsItem(
                            Icons.Outlined.SystemUpdate,
                            title = { Text("Updates") },
                            description = { Text("Check for app updates and changelog") },
                            onClick = onNavigateToUpdates
                        ),
                        Material3SettingsItem(
                            Icons.Outlined.Info,
                            title = { Text("About Metrolist") },
                            description = { Text("Version 13.3.0 • Open source music player") },
                            onClick = onNavigateToAbout
                        )
                    )
                )
            }
        }
    }
}
