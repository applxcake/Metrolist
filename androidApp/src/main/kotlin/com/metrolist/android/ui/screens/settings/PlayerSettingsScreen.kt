/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.CrossfadePreview

enum class AudioQuality {
    AUTO,
    HIGH,
    LOW,
    ;

    companion object {
        fun fromPreference(value: String): AudioQuality =
            when (value) {
                LOW.name -> LOW
                HIGH.name, "VERY_HIGH" -> HIGH
                else -> AUTO
            }
    }
}

/**
 * Player Settings screen with proper preferences integration.
 * Matches the design with Player & Audio sections.
 */
@Composable
fun PlayerSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPlayerStyle: () -> Unit = {},
) {
    val playerConnection = LocalPlayerConnection.current
    val requireDownloadNotifications = rememberDownloadPermissionGate()
    SettingsSubScreen(
        title = stringResource(R.string.player_settings_title),
        onNavigateBack = onNavigateBack,
    ) {
        // Category section
        SettingsSubScreenGroup(
            title = stringResource(R.string.player_settings_category),
            items =
                listOfNotNull(
                    ListChooserSettingsItem(
                        title = stringResource(R.string.audio_quality),
                        options = AudioQuality.entries,
                        selectedOption = AudioQuality.fromPreference(Settings.shared.audioQuality),
                        optionToString = {
                            when (it) {
                                AudioQuality.AUTO -> stringResource(R.string.audio_quality_auto)
                                AudioQuality.HIGH -> stringResource(R.string.audio_quality_high)
                                AudioQuality.LOW -> stringResource(R.string.audio_quality_low)
                            }
                        },
                        onOptionSelected = { Settings.shared.audioQuality = it.name },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.audio_normalization),
                        checked = Settings.shared.audioNormalization,
                        onCheckedChange = {
                            Settings.shared.audioNormalization = it
                            playerConnection?.applyAudioPreferences()
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.skip_silence),
                        description = stringResource(R.string.skip_silence_desc),
                        checked = Settings.shared.skipSilence,
                        onCheckedChange = {
                            Settings.shared.skipSilence = it
                            playerConnection?.applyAudioPreferences()
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.auto_skip_next_on_error),
                        description = stringResource(R.string.auto_skip_next_on_error_desc),
                        checked = Settings.shared.autoSkipNextOnError,
                        onCheckedChange = { Settings.shared.autoSkipNextOnError = it },
                    ),
                    IntegerChooserSettingsItem(
                        title = stringResource(R.string.seek_duration),
                        description = stringResource(R.string.seek_duration_description),
                        value = Settings.shared.seekDurationSeconds,
                        valueRange = 5f..30f,
                        steps = 4,
                        isPercentage = false,
                        onValueChange = { Settings.shared.seekDurationSeconds = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.github_n_transform),
                        description = stringResource(R.string.github_n_transform_desc),
                        checked = Settings.shared.githubNTransformEnabled,
                        onCheckedChange = { Settings.shared.githubNTransformEnabled = it },
                    ),
                    if (Settings.shared.githubNTransformEnabled) {
                        TextInputSettingsItem(
                            title = stringResource(R.string.github_n_transform_config_url),
                            dialogTitle = stringResource(R.string.github_n_transform_config_url),
                            dialogDescription = stringResource(R.string.github_n_transform_config_url_dialog_desc),
                            label = stringResource(R.string.github_n_transform_config_url),
                            currentValue = Settings.shared.githubNTransformConfigUrl,
                            placeholder = Settings.DEFAULT_FARADAY_PLAYER_CONFIG_URL,
                            onValueChange = { Settings.shared.githubNTransformConfigUrl = it.trim() },
                        )
                    } else {
                        null
                    },
                ),
        )

        // Track transition section
        SettingsSubScreenGroup(
            title = stringResource(R.string.crossfade),
            isBeta = true,
        ) {
            val items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.crossfade),
                        description = stringResource(R.string.track_transition_fade_desc),
                        checked = Settings.shared.crossfadeEnabled,
                        onCheckedChange = {
                            Settings.shared.crossfadeEnabled = it
                            playerConnection?.applyAudioPreferences()
                        },
                        isBeta = true,
                    ),
                    if (Settings.shared.crossfadeEnabled) {
                        IntegerChooserSettingsItem(
                            title = stringResource(R.string.crossfade_duration),
                            value = Settings.shared.crossfadeDuration.toInt(),
                            valueRange = 1f..15f,
                            steps = 13,
                            isPercentage = false,
                            onValueChange = { Settings.shared.crossfadeDuration = it.toFloat() },
                        )
                    } else {
                        null
                    },
                ).filterNotNull()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items.forEachIndexed { index, item ->
                    SettingsSubScreenItemRow(item = item, isFirst = index == 0, isLast = false)
                }
                if (Settings.shared.crossfadeEnabled) {
                    CrossfadePreview(
                        durationText =
                            Settings.shared.crossfadeDuration.toInt().coerceAtLeast(1).let { seconds ->
                                pluralStringResource(R.plurals.seconds, seconds, seconds)
                            },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }

        // Queue section
        SettingsSubScreenGroup(
            title = stringResource(R.string.player_settings_queue_section),
            items =
                listOfNotNull(
                    SwitchSettingsItem(
                        title = stringResource(R.string.persistent_queue),
                        description = stringResource(R.string.persistent_queue_desc),
                        checked = Settings.shared.persistentQueue,
                        onCheckedChange = { Settings.shared.persistentQueue = it },
                    ),
                    if (Settings.shared.persistentQueue) {
                        SwitchSettingsItem(
                            title = stringResource(R.string.prompt_continue_playback),
                            description = stringResource(R.string.prompt_continue_playback_desc),
                            checked = Settings.shared.promptContinuePlayback,
                            onCheckedChange = { Settings.shared.promptContinuePlayback = it },
                        )
                    } else {
                        null
                    },
                    SwitchSettingsItem(
                        title = stringResource(R.string.persistent_shuffle_title),
                        description = stringResource(R.string.persistent_shuffle_desc),
                        checked = Settings.shared.persistentShuffleAcrossQueues,
                        onCheckedChange = { Settings.shared.persistentShuffleAcrossQueues = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.prevent_duplicate_tracks_in_queue),
                        description = stringResource(R.string.prevent_duplicate_tracks_in_queue_desc),
                        checked = Settings.shared.preventDuplicateTracksInQueue,
                        onCheckedChange = { Settings.shared.preventDuplicateTracksInQueue = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.auto_load_more),
                        description = stringResource(R.string.auto_load_more_desc),
                        checked = Settings.shared.autoLoadMore,
                        onCheckedChange = { Settings.shared.autoLoadMore = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.disable_load_more_when_repeat_all),
                        description = stringResource(R.string.disable_load_more_when_repeat_all_desc),
                        checked = Settings.shared.disableLoadMoreWhenRepeatAll,
                        onCheckedChange = { Settings.shared.disableLoadMoreWhenRepeatAll = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.enable_similar_content),
                        description = stringResource(R.string.similar_content_desc),
                        checked = Settings.shared.similarContent,
                        onCheckedChange = { Settings.shared.similarContent = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.remember_shuffle_and_repeat),
                        description = stringResource(R.string.remember_shuffle_and_repeat_desc),
                        checked = Settings.shared.rememberShuffleAndRepeat,
                        onCheckedChange = { Settings.shared.rememberShuffleAndRepeat = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.auto_download_on_like),
                        description = stringResource(R.string.auto_download_on_like_desc),
                        checked = Settings.shared.autoDownloadOnLike,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                requireDownloadNotifications { Settings.shared.autoDownloadOnLike = true }
                            } else {
                                Settings.shared.autoDownloadOnLike = false
                            }
                        },
                    ),
                ),
        )

        // Queue behavior section
        SettingsSubScreenGroup(
            title = stringResource(R.string.player_settings_queue_section),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.stop_music_on_task_clear),
                        checked = Settings.shared.stopMusicOnTaskClear,
                        onCheckedChange = { Settings.shared.stopMusicOnTaskClear = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.resume_on_bluetooth_connect),
                        checked = Settings.shared.resumeOnBluetoothConnect,
                        onCheckedChange = { Settings.shared.resumeOnBluetoothConnect = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.keep_screen_on_when_player_is_expanded),
                        checked = Settings.shared.keepScreenOn,
                        onCheckedChange = { Settings.shared.keepScreenOn = it },
                    ),
                ),
        )
    }
}
