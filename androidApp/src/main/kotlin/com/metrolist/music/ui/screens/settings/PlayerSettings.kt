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
fun PlayerSettings(
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    var skipSilence by remember { mutableStateOf(false) }
    var audioNormalization by remember { mutableStateOf(true) }
    var persistentQueue by remember { mutableStateOf(true) }
    var autoPlay by remember { mutableStateOf(false) }
    var gaplessPlayback by remember { mutableStateOf(true) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Player & Audio") },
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

            // Playback Section
            Material3SettingsGroup(
                title = "Playback",
                items = listOf(
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Audio Normalization") },
                        description = { Text("Normalize volume across tracks") },
                        onClick = { audioNormalization = !audioNormalization },
                        trailingContent = {
                            Switch(
                                checked = audioNormalization,
                                onCheckedChange = { audioNormalization = it }
                            )
                        }
                    ),
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Gapless Playback") },
                        description = { Text("Seamless transitions between tracks") },
                        onClick = { gaplessPlayback = !gaplessPlayback },
                        trailingContent = {
                            Switch(
                                checked = gaplessPlayback,
                                onCheckedChange = { gaplessPlayback = it }
                            )
                        }
                    ),
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Skip Silence") },
                        description = { Text("Skip silent parts in tracks") },
                        onClick = { skipSilence = !skipSilence },
                        trailingContent = {
                            Switch(
                                checked = skipSilence,
                                onCheckedChange = { skipSilence = it }
                            )
                        }
                    )
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Queue Section
            Material3SettingsGroup(
                title = "Queue",
                items = listOf(
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Persistent Queue") },
                        description = { Text("Remember queue between app restarts") },
                        onClick = { persistentQueue = !persistentQueue },
                        trailingContent = {
                            Switch(
                                checked = persistentQueue,
                                onCheckedChange = { persistentQueue = it }
                            )
                        }
                    ),
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Auto Play") },
                        description = { Text("Automatically play similar songs when queue ends") },
                        onClick = { autoPlay = !autoPlay },
                        trailingContent = {
                            Switch(
                                checked = autoPlay,
                                onCheckedChange = { autoPlay = it }
                            )
                        }
                    )
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Controls Section
            Material3SettingsGroup(
                title = "Controls",
                items = listOf(
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Seek Increment") },
                        description = { Text("15s forward/backward seek") },
                        onClick = { /* TODO: Show seek increment dialog */ }
                    ),
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Headphone Controls") },
                        description = { Text("Configure headphone button actions") },
                        onClick = { /* TODO: Show headphone controls settings */ }
                    ),
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Sleep Timer") },
                        description = { Text("Set automatic playback stop timer") },
                        onClick = { /* TODO: Show sleep timer dialog */ }
                    )
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Audio Effects Section
            Material3SettingsGroup(
                title = "Audio Effects",
                items = listOf(
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Equalizer") },
                        description = { Text("Adjust sound frequencies") },
                        onClick = { /* TODO: Open equalizer */ }
                    ),
                    Material3SettingsItem(
                        icon = null,
                        title = { Text("Audio Effects") },
                        description = { Text("Bass boost, reverb, and other effects") },
                        onClick = { /* TODO: Open audio effects */ }
                    )
                )
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}