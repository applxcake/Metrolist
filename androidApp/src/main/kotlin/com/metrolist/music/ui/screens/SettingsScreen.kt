package com.metrolist.music.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.metrolist.music.R
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem
import com.metrolist.music.viewmodels.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel(),
    onNavigateToHistory: () -> Unit = {},
    onNavigateToAccount: () -> Unit = {}
) {
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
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

            // User Interface Section
            Material3SettingsGroup(
                title = "User Interface",
                items = listOf(
                    Material3SettingsItem(
                        icon = null, // Will add proper icons later
                        title = { Text("Appearance") },
                        description = { Text("Theme, colors, and visual preferences") },
                        onClick = { /* TODO: Navigate to appearance settings */ }
                    )
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Player & Content Section
            Material3SettingsGroup(
                title = "Player & Content",
                items = listOf(
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Player & Audio") },
                        description = { Text("Playback settings and audio preferences") },
                        onClick = { /* TODO: Navigate to player settings */ }
                    ),
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Content & Filters") },
                        description = { Text("Content filtering and display options") },
                        onClick = { /* TODO: Navigate to content settings */ }
                    ),
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("AI & Translation") },
                        description = { Text("AI-powered lyrics translation settings") },
                        onClick = { /* TODO: Navigate to AI settings */ }
                    )
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Privacy & Security Section
            Material3SettingsGroup(
                title = "Privacy & Security",
                items = listOf(
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Privacy") },
                        description = { Text("Listening history and data privacy controls") },
                        onClick = onNavigateToHistory
                    )
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Storage & Data Section
            Material3SettingsGroup(
                title = "Storage & Data",
                items = listOf(
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Storage") },
                        description = { Text("Cache management and storage settings") },
                        onClick = { /* TODO: Navigate to storage settings */ }
                    ),
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Backup & Restore") },
                        description = { Text("Data backup and restore options") },
                        onClick = { /* TODO: Navigate to backup settings */ }
                    )
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Account & Integration Section
            Material3SettingsGroup(
                title = "Account & Integration",
                items = listOf(
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Account") },
                        description = { Text("Google account and authentication") },
                        onClick = onNavigateToAccount
                    ),
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Integrations") },
                        description = { Text("Discord, Last.fm, and other services") },
                        onClick = { /* TODO: Navigate to integrations */ }
                    )
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            // System & About Section
            Material3SettingsGroup(
                title = "System & About",
                items = listOf(
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Updates") },
                        description = { Text("Check for app updates and changelog") },
                        onClick = { /* TODO: Check for updates */ }
                    ),
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("About Metrolist") },
                        description = { Text("Version 13.3.0 • Open source music player") },
                        onClick = { /* TODO: Show about info */ }
                    )
                )
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
