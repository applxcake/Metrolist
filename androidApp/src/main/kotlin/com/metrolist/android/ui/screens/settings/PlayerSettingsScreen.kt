/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R
import com.metrolist.shared.settings.Settings

enum class AudioQuality {
    AUTO,
    HIGH,
    LOW;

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
    SettingsSubScreen(
        title = stringResource(R.string.player_settings_title),
        onNavigateBack = onNavigateBack,
    ) {
        // Category section
        SettingsSubScreenGroup(
            title = stringResource(R.string.player_settings_category),
            items =
                listOf(
                    // Audio quality chooser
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
                        onCheckedChange = { Settings.shared.audioNormalization = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.audio_offload),
                        description = stringResource(R.string.audio_offload_description),
                        checked = Settings.shared.audioOffload,
                        onCheckedChange = { Settings.shared.audioOffload = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.seek_seconds_addup),
                        description = stringResource(R.string.seek_seconds_addup_description),
                        checked = Settings.shared.seekExtraSeconds,
                        onCheckedChange = { Settings.shared.seekExtraSeconds = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.skip_silence),
                        description = stringResource(R.string.skip_silence_desc),
                        checked = Settings.shared.skipSilence,
                        onCheckedChange = { Settings.shared.skipSilence = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.skip_silence_instant),
                        description = stringResource(R.string.skip_silence_instant_desc),
                        checked = Settings.shared.skipSilenceInstant,
                        onCheckedChange = { Settings.shared.skipSilenceInstant = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.auto_skip_next_on_error),
                        description = stringResource(R.string.auto_skip_next_on_error_desc),
                        checked = Settings.shared.autoSkipNextOnError,
                        onCheckedChange = { Settings.shared.autoSkipNextOnError = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.github_n_transform),
                        description = stringResource(R.string.github_n_transform_desc),
                        checked = Settings.shared.githubNTransformEnabled,
                        onCheckedChange = { Settings.shared.githubNTransformEnabled = it },
                    ),
                    TextInputSettingsItem(
                        title = stringResource(R.string.github_n_transform_config_url),
                        dialogTitle = stringResource(R.string.github_n_transform_config_url),
                        dialogDescription = stringResource(R.string.github_n_transform_config_url_dialog_desc),
                        label = stringResource(R.string.github_n_transform_config_url),
                        currentValue = Settings.shared.githubNTransformConfigUrl,
                        placeholder = Settings.DEFAULT_FARADAY_PLAYER_CONFIG_URL,
                        enabled = Settings.shared.githubNTransformEnabled,
                        onValueChange = { Settings.shared.githubNTransformConfigUrl = it.trim() },
                    ),
                    // TODO: make this only show if the build variant is google-cast enabled
                    SwitchSettingsItem(
                        title = stringResource(R.string.google_cast),
                        description = stringResource(R.string.google_cast_description),
                        checked = Settings.shared.enableGoogleCast,
                        onCheckedChange = { Settings.shared.enableGoogleCast = it },
                    ),
                ),
        )

        // Crossfade section
        SettingsSubScreenGroup(
            title = stringResource(R.string.crossfade),
            isBeta = true,
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.crossfade),
                        description = stringResource(R.string.crossfade_desc),
                        checked = Settings.shared.crossfadeEnabled,
                        onCheckedChange = { Settings.shared.crossfadeEnabled = it },
                        isBeta = true,
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.crossfade_gapless),
                        description = stringResource(R.string.crossfade_gapless_desc),
                        checked = Settings.shared.crossfadeGapless,
                        onCheckedChange = { Settings.shared.crossfadeGapless = it },
                        enabled = Settings.shared.crossfadeEnabled,
                    ),
                    IntegerChooserSettingsItem(
                        title = stringResource(R.string.crossfade_duration),
                        value = Settings.shared.crossfadeDuration.toInt(),
                        valueRange = 1f..15f,
                        steps = 13,
                        isPercentage = false,
                        onValueChange = { Settings.shared.crossfadeDuration = it.toFloat() },
                        enabled = Settings.shared.crossfadeEnabled,
                    ),
                ),
        )

        // Queue section
        SettingsSubScreenGroup(
            title = stringResource(R.string.player_settings_queue_section),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.persistent_queue),
                        description = stringResource(R.string.persistent_queue_desc),
                        checked = Settings.shared.persistentQueue,
                        onCheckedChange = { Settings.shared.persistentQueue = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.prompt_continue_playback),
                        description = stringResource(R.string.prompt_continue_playback_desc),
                        checked = Settings.shared.promptContinuePlayback,
                        onCheckedChange = { Settings.shared.promptContinuePlayback = it },
                        enabled = Settings.shared.persistentQueue,
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.persistent_shuffle_title),
                        description = stringResource(R.string.persistent_shuffle_desc),
                        checked = Settings.shared.persistentShuffleAcrossQueues,
                        onCheckedChange = { Settings.shared.persistentShuffleAcrossQueues = it },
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
                        title = stringResource(R.string.shuffle_playlist_first),
                        description = stringResource(R.string.shuffle_playlist_first_desc),
                        checked = Settings.shared.shufflePlaylistFirst,
                        onCheckedChange = { Settings.shared.shufflePlaylistFirst = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.prevent_duplicate_tracks_in_queue),
                        description = stringResource(R.string.prevent_duplicate_tracks_in_queue_desc),
                        checked = Settings.shared.preventDuplicateTracksInQueue,
                        onCheckedChange = { Settings.shared.preventDuplicateTracksInQueue = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.auto_download_on_like),
                        description = stringResource(R.string.auto_download_on_like_desc),
                        checked = Settings.shared.autoDownloadOnLike,
                        onCheckedChange = { Settings.shared.autoDownloadOnLike = it },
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
                        title = stringResource(R.string.pause_music_when_media_is_muted),
                        checked = Settings.shared.pauseOnMute,
                        onCheckedChange = { Settings.shared.pauseOnMute = it },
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
