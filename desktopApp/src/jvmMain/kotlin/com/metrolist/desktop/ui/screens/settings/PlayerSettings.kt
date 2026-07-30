/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import kotlin.math.roundToInt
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
            SettingsGroup(
                title = "Audio Quality",
                colorScheme = colorScheme,
                searchKeywords = listOf("audio", "quality", "streaming", "download"),
            ) {
                var showQualityDialog by remember { mutableStateOf(false) }
                SettingsActionRow(
                    title = "Audio quality",
                    subtitle =
                        when (Settings.shared.audioQuality) {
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
                            Settings.shared.audioQuality = it
                            showQualityDialog = false
                        },
                        title = "Audio Quality",
                        current = Settings.shared.audioQuality,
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
            }
        }

        item { Spacer(Modifier.height(16.dp)) }

        item {
            SettingsGroup(
                title = "Crossfade",
                colorScheme = colorScheme,
                searchKeywords = listOf("crossfade", "fade", "transition", "duration", "playback speed", "speed", "gapless"),
            ) {
                Text(
                    text =
                        if (isInListenTogetherRoom) {
                            "Playback speed: 1.00x (fixed during Listen Together)"
                        } else {
                            "Playback speed: %.2fx".format(Settings.shared.playbackSpeed)
                        },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                if (!isInListenTogetherRoom) {
                    Slider(
                        value = Settings.shared.playbackSpeed.coerceIn(0.5f, 2f),
                        onValueChange = { PlayerState.setPlaybackSpeed((it * 20).toInt() / 20f) },
                        valueRange = 0.5f..2f,
                        steps = 29,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                SettingsToggle(
                    title = "Crossfade",
                    subtitle = "Smoothly fades between the current and next track",
                    checked = Settings.shared.crossfadeEnabled,
                    onCheckedChange = { Settings.shared.crossfadeEnabled = it },
                    colorScheme = colorScheme,
                )
                CrossfadePreview(
                    durationText = "${Settings.shared.crossfadeDuration.roundToInt().coerceAtLeast(1)} seconds",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                Slider(
                    value = Settings.shared.crossfadeDuration.coerceIn(1f, 15f),
                    onValueChange = { Settings.shared.crossfadeDuration = it.roundToInt().toFloat() },
                    enabled = Settings.shared.crossfadeEnabled,
                    valueRange = 1f..15f,
                    steps = 13,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                SettingsToggle(
                    title = "Disable for gapless albums",
                    subtitle = "Don't crossfade if the album is gapless",
                    checked = Settings.shared.crossfadeGapless,
                    onCheckedChange = { Settings.shared.crossfadeGapless = it },
                    colorScheme = colorScheme,
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }

        item {
            SettingsGroup(
                title = "Playback Behavior",
                colorScheme = colorScheme,
                searchKeywords = listOf("playback", "repeat", "shuffle", "crossfade", "gapless", "behavior"),
            ) {
                SettingsToggle(
                    title = "Persistent queue",
                    subtitle = "Remembers queue between app sessions",
                    checked = Settings.shared.persistentQueue,
                    onCheckedChange = { Settings.shared.persistentQueue = it },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "Persistent shuffle across queues",
                    subtitle = "Maintains shuffle state when switching between queues",
                    checked = Settings.shared.persistentShuffleAcrossQueues,
                    onCheckedChange = { Settings.shared.persistentShuffleAcrossQueues = it },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "Prevent duplicate tracks in queue",
                    subtitle = "Moves an already queued track to the new position",
                    checked = Settings.shared.preventDuplicateTracksInQueue,
                    onCheckedChange = { Settings.shared.preventDuplicateTracksInQueue = it },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "Remember shuffle and repeat",
                    subtitle = "Remembers shuffle and repeat mode between sessions",
                    checked = Settings.shared.rememberShuffleAndRepeat,
                    onCheckedChange = { Settings.shared.rememberShuffleAndRepeat = it },
                    colorScheme = colorScheme,
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }

        item {
            SettingsGroup(
                title = "Player Interface",
                colorScheme = colorScheme,
                searchKeywords = listOf("interface", "player", "visualizer", "waveform", "progress"),
            ) {
                SettingsToggle(
                    title = "New player design",
                    subtitle = "Enhanced player interface with improved layout",
                    checked = Settings.shared.newPlayerDesign,
                    onCheckedChange = { Settings.shared.newPlayerDesign = it },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "Rounded rectangle play button",
                    subtitle = "Uses a rounded rectangle shape for the main play/pause button instead of pill",
                    checked = Settings.shared.useRoundedRectPlayButton,
                    onCheckedChange = { Settings.shared.useRoundedRectPlayButton = it },
                    colorScheme = colorScheme,
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }

        item {
            SettingsGroup(
                title = "Advanced",
                colorScheme = colorScheme,
                searchKeywords = listOf("advanced", "cache", "buffer", "audio", "codec"),
            ) {
                SeekDurationSelector(
                    value = Settings.shared.seekDurationSeconds,
                    onValueChange = { Settings.shared.seekDurationSeconds = it },
                )

                SettingsToggle(
                    title = "Pause on mute",
                    subtitle = "Automatically pauses playback when volume is muted",
                    checked = Settings.shared.pauseOnMute,
                    onCheckedChange = { Settings.shared.pauseOnMute = it },
                    colorScheme = colorScheme,
                )
            }
        }
    }
}
