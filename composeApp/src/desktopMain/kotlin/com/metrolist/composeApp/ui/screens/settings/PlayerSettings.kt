/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.composeApp.state.AppState
import com.metrolist.composeApp.state.SettingsState
import com.metrolist.composeApp.ui.components.EnumDialog

@Composable
fun PlayerSettingsScreen(colorScheme: ColorScheme) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(rememberScrollState()),
    ) {
        Text(
            "Player",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 24.dp),
        )

        SettingsGroup(
            title = "Audio Quality",
            colorScheme = colorScheme,
            searchKeywords = listOf("audio", "quality", "streaming", "download"),
        ) {
            var showQualityDialog by remember { mutableStateOf(false) }
            SettingsActionRow(
                title = "Audio quality",
                subtitle =
                    when (SettingsState.audioQuality) {
                        "VERY_HIGH" -> "Very high quality"
                        "HIGH" -> "High quality"
                        "LOW" -> "Low quality"
                        else -> "Auto"
                    },
                colorScheme = colorScheme,
                onClick = { showQualityDialog = true },
            )

            if (showQualityDialog) {
                EnumDialog(
                    onDismiss = { showQualityDialog = false },
                    onSelect = {
                        SettingsState.audioQuality = it
                        showQualityDialog = false
                    },
                    title = "Audio Quality",
                    current = SettingsState.audioQuality,
                    values = listOf("AUTO", "HIGH", "LOW", "VERY_HIGH"),
                    valueText = { quality ->
                        when (quality) {
                            "VERY_HIGH" -> "Very high quality"
                            "HIGH" -> "High quality"
                            "LOW" -> "Low quality"
                            else -> "Auto"
                        }
                    },
                    colorScheme = colorScheme,
                )
            }

            SettingsToggle(
                title = "Audio offload",
                subtitle = "Reduces CPU usage during audio playback",
                checked = SettingsState.audioOffload,
                onCheckedChange = { SettingsState.audioOffload = it },
                colorScheme = colorScheme,
            )
        }

        Spacer(Modifier.height(16.dp))

        SettingsGroup(
            title = "Playback Behavior",
            colorScheme = colorScheme,
            searchKeywords = listOf("playback", "repeat", "shuffle", "crossfade", "gapless", "behavior"),
        ) {
            SettingsToggle(
                title = "Persistent queue",
                subtitle = "Remembers queue between app sessions",
                checked = SettingsState.persistentQueue,
                onCheckedChange = { SettingsState.persistentQueue = it },
                colorScheme = colorScheme,
            )

            SettingsToggle(
                title = "Persistent shuffle across queues",
                subtitle = "Maintains shuffle state when switching between queues",
                checked = SettingsState.persistentShuffleAcrossQueues,
                onCheckedChange = { SettingsState.persistentShuffleAcrossQueues = it },
                colorScheme = colorScheme,
            )

            SettingsToggle(
                title = "Remember shuffle and repeat",
                subtitle = "Remembers shuffle and repeat mode between sessions",
                checked = SettingsState.rememberShuffleAndRepeat,
                onCheckedChange = { SettingsState.rememberShuffleAndRepeat = it },
                colorScheme = colorScheme,
            )
        }

        Spacer(Modifier.height(16.dp))

        SettingsGroup(
            title = "Player Interface",
            colorScheme = colorScheme,
            searchKeywords = listOf("interface", "player", "visualizer", "waveform", "lyrics", "progress"),
        ) {
            SettingsToggle(
                title = "New player design",
                subtitle = "Enhanced player interface with improved layout",
                checked = SettingsState.newPlayerDesign,
                onCheckedChange = { SettingsState.newPlayerDesign = it },
                colorScheme = colorScheme,
            )

            SettingsToggle(
                title = "Hide player thumbnail",
                subtitle = "Hides album artwork thumbnail in player",
                checked = SettingsState.hidePlayerThumbnail,
                onCheckedChange = { SettingsState.hidePlayerThumbnail = it },
                colorScheme = colorScheme,
            )

            SettingsToggle(
                title = "Crop album art",
                subtitle = "Crops album artwork to fit player dimensions",
                checked = SettingsState.cropAlbumArt,
                onCheckedChange = { SettingsState.cropAlbumArt = it },
                colorScheme = colorScheme,
            )

            SettingsToggle(
                title = "Rounded rectangle play button",
                subtitle = "Uses a rounded rectangle shape for the main play/pause button instead of pill",
                checked = SettingsState.useRoundedRectPlayButton,
                onCheckedChange = { SettingsState.useRoundedRectPlayButton = it },
                colorScheme = colorScheme,
            )

            SettingsToggle(
                title = "Show lyrics",
                subtitle = "Displays lyrics in the player when available",
                checked = SettingsState.showLyrics,
                onCheckedChange = { SettingsState.showLyrics = it },
                colorScheme = colorScheme,
            )
        }

        Spacer(Modifier.height(16.dp))

        SettingsGroup(
            title = "Advanced",
            colorScheme = colorScheme,
            searchKeywords = listOf("advanced", "cache", "buffer", "audio", "codec"),
        ) {
            SettingsToggle(
                title = "Seek extra seconds",
                subtitle = "Adds extra seconds when seeking forward/backward",
                checked = SettingsState.seekExtraSeconds,
                onCheckedChange = { SettingsState.seekExtraSeconds = it },
                colorScheme = colorScheme,
            )

            SettingsToggle(
                title = "Pause on mute",
                subtitle = "Automatically pauses playback when volume is muted",
                checked = SettingsState.pauseOnMute,
                onCheckedChange = { SettingsState.pauseOnMute = it },
                colorScheme = colorScheme,
            )
        }

        Spacer(Modifier.height(8.dp))
    }
}
