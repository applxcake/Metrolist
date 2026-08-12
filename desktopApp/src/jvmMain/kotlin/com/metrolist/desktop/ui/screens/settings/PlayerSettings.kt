/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.ListenTogetherState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.ui.components.EnumDialog
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.CrossfadePreview
import com.metrolist.shared.ui.components.SeekDurationSelector
import kotlin.math.roundToInt

@Composable
fun PlayerSettingsScreen(colorScheme: ColorScheme) {
    val isInListenTogetherRoom by ListenTogetherState.listenTogetherManager.isInRoom.collectAsState()
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(32.dp),
    ) {
        item {
            Text(
                "Player",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 24.dp),
            )
        }

        item {
            var showQualityDialog by remember { mutableStateOf(false) }
            Material3SettingsGroup(
                title = "Audio Quality",
                colorScheme = colorScheme,
                searchKeywords = listOf("audio", "quality", "streaming", "download"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = { Text("Audio quality") },
                            description = {
                                Text(
                                    when (Settings.shared.audioQuality) {
                                        "HIGH" -> "High quality"
                                        "LOW" -> "Low quality"
                                        else -> "Auto"
                                    },
                                )
                            },
                            onClick = { showQualityDialog = true },
                        ),
                    ),
            )

            if (showQualityDialog) {
                EnumDialog(
                    onDismiss = { showQualityDialog = false },
                    onSelect = {
                        Settings.shared.audioQuality = it
                        showQualityDialog = false
                    },
                    title = "Audio Quality",
                    current = Settings.shared.audioQuality,
                    values = listOf("LOW", "AUTO", "HIGH"),
                    valueText = { quality ->
                        when (quality) {
                            "HIGH" -> "High quality"
                            "LOW" -> "Low quality"
                            else -> "Auto"
                        }
                    },
                    colorScheme = colorScheme,
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }

        item {
            Material3SettingsGroup(
                title = "Crossfade",
                colorScheme = colorScheme,
                searchKeywords = listOf("crossfade", "fade", "transition", "duration", "playback speed", "speed", "gapless"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = {
                                Column {
                                    Text(
                                        text =
                                            if (isInListenTogetherRoom) {
                                                "Playback speed: 1.00x (fixed during Listen Together)"
                                            } else {
                                                "Playback speed: %.2fx".format(Settings.shared.playbackSpeed)
                                            },
                                    )
                                    if (!isInListenTogetherRoom) {
                                        Slider(
                                            value = Settings.shared.playbackSpeed.coerceIn(0.5f, 2f),
                                            onValueChange = { PlayerState.setPlaybackSpeed((it * 20).toInt() / 20f) },
                                            valueRange = 0.5f..2f,
                                            steps = 29,
                                        )
                                    }
                                }
                            },
                            enabled = true,
                            onClick = null,
                        ),
                        Material3SettingsItem(
                            title = { Text("Crossfade") },
                            description = { Text("Smoothly fades between the current and next track") },
                            checked = Settings.shared.crossfadeEnabled,
                            onClick = { Settings.shared.crossfadeEnabled = !Settings.shared.crossfadeEnabled },
                            trailingContent = { SettingsSwitch(checked = Settings.shared.crossfadeEnabled) },
                        ),
                        Material3SettingsItem(
                            title = {
                                Column {
                                    CrossfadePreview(
                                        durationText = "${Settings.shared.crossfadeDuration.roundToInt().coerceAtLeast(1)} seconds",
                                    )
                                    Slider(
                                        value = Settings.shared.crossfadeDuration.coerceIn(1f, 15f),
                                        onValueChange = { Settings.shared.crossfadeDuration = it.roundToInt().toFloat() },
                                        enabled = Settings.shared.crossfadeEnabled,
                                        valueRange = 1f..15f,
                                        steps = 13,
                                    )
                                }
                            },
                            enabled = true,
                            onClick = null,
                        ),
                        Material3SettingsItem(
                            title = { Text("Disable for gapless albums") },
                            description = { Text("Don't crossfade if the album is gapless") },
                            checked = Settings.shared.crossfadeGapless,
                            onClick = { Settings.shared.crossfadeGapless = !Settings.shared.crossfadeGapless },
                            trailingContent = { SettingsSwitch(checked = Settings.shared.crossfadeGapless) },
                        ),
                    ),
            )
        }

        item { Spacer(Modifier.height(16.dp)) }

        item {
            Material3SettingsGroup(
                title = "Playback Behavior",
                colorScheme = colorScheme,
                searchKeywords = listOf("playback", "repeat", "shuffle", "crossfade", "gapless", "behavior"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = { Text("Persistent queue") },
                            description = { Text("Remembers queue between app sessions") },
                            checked = Settings.shared.persistentQueue,
                            onClick = { Settings.shared.persistentQueue = !Settings.shared.persistentQueue },
                            trailingContent = { SettingsSwitch(checked = Settings.shared.persistentQueue) },
                        ),
                        Material3SettingsItem(
                            title = { Text("Persistent shuffle across queues") },
                            description = { Text("Maintains shuffle state when switching between queues") },
                            checked = Settings.shared.persistentShuffleAcrossQueues,
                            onClick = { Settings.shared.persistentShuffleAcrossQueues = !Settings.shared.persistentShuffleAcrossQueues },
                            trailingContent = { SettingsSwitch(checked = Settings.shared.persistentShuffleAcrossQueues) },
                        ),
                        Material3SettingsItem(
                            title = { Text("Prevent duplicate tracks in queue") },
                            description = { Text("Moves an already queued track to the new position") },
                            checked = Settings.shared.preventDuplicateTracksInQueue,
                            onClick = { Settings.shared.preventDuplicateTracksInQueue = !Settings.shared.preventDuplicateTracksInQueue },
                            trailingContent = { SettingsSwitch(checked = Settings.shared.preventDuplicateTracksInQueue) },
                        ),
                        Material3SettingsItem(
                            title = { Text("Remember shuffle and repeat") },
                            description = { Text("Remembers shuffle and repeat mode between sessions") },
                            checked = Settings.shared.rememberShuffleAndRepeat,
                            onClick = { Settings.shared.rememberShuffleAndRepeat = !Settings.shared.rememberShuffleAndRepeat },
                            trailingContent = { SettingsSwitch(checked = Settings.shared.rememberShuffleAndRepeat) },
                        ),
                    ),
            )
        }

        item { Spacer(Modifier.height(16.dp)) }

        item {
            Material3SettingsGroup(
                title = "Player Interface",
                colorScheme = colorScheme,
                searchKeywords = listOf("interface", "player", "visualizer", "waveform", "progress"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = { Text("Rounded rectangle play button") },
                            description = { Text("Uses a rounded rectangle shape for the main play/pause button instead of pill") },
                            checked = Settings.shared.useRoundedRectPlayButton,
                            onClick = { Settings.shared.useRoundedRectPlayButton = !Settings.shared.useRoundedRectPlayButton },
                            trailingContent = { SettingsSwitch(checked = Settings.shared.useRoundedRectPlayButton) },
                        ),
                    ),
            )
        }

        item { Spacer(Modifier.height(16.dp)) }

        item {
            Material3SettingsGroup(
                title = "Advanced",
                colorScheme = colorScheme,
                searchKeywords = listOf("advanced", "cache", "buffer", "audio", "codec"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = {
                                SeekDurationSelector(
                                    value = Settings.shared.seekDurationSeconds,
                                    onValueChange = { Settings.shared.seekDurationSeconds = it },
                                )
                            },
                            enabled = true,
                            onClick = null,
                        ),
                    ),
            )
        }
    }
}
