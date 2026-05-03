/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.metrolist.music.R
import com.metrolist.music.constants.AudioQuality
import com.metrolist.music.constants.getPreferences

/**
 * Player Settings screen with proper preferences integration.
 * Matches the design with Player & Audio sections.
 */
@Composable
fun PlayerSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPlayerStyle: () -> Unit = {},
) {
    val prefs = getPreferences()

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
                        selectedOption = AudioQuality.valueOf(prefs.audioQuality.value),
                        optionToString = {
                            when (it) {
                                AudioQuality.AUTO -> stringResource(R.string.audio_quality_auto)
                                AudioQuality.HIGH -> stringResource(R.string.audio_quality_high)
                                AudioQuality.LOW -> stringResource(R.string.audio_quality_low)
                                AudioQuality.VERY_HIGH -> stringResource(R.string.audio_quality_very_high)
                            }
                        },
                        onOptionSelected = { prefs.audioQuality.value = it.name },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.audio_normalization),
                        checked = prefs.audioNormalization.value,
                        onCheckedChange = { prefs.audioNormalization.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.audio_offload),
                        description = stringResource(R.string.audio_offload_description),
                        checked = prefs.audioOffload.value,
                        onCheckedChange = { prefs.audioOffload.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.seek_seconds_addup),
                        description = stringResource(R.string.seek_seconds_addup_description),
                        checked = prefs.seekExtraSeconds.value,
                        onCheckedChange = { prefs.seekExtraSeconds.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.skip_silence),
                        description = stringResource(R.string.skip_silence_desc),
                        checked = prefs.skipSilence.value,
                        onCheckedChange = { prefs.skipSilence.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.skip_silence_instant),
                        description = stringResource(R.string.skip_silence_instant_desc),
                        checked = prefs.skipSilenceInstant.value,
                        onCheckedChange = { prefs.skipSilenceInstant.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.auto_skip_next_on_error),
                        description = stringResource(R.string.auto_skip_next_on_error_desc),
                        checked = prefs.autoSkipNextOnError.value,
                        onCheckedChange = { prefs.autoSkipNextOnError.value = it },
                    ),
                    // TODO: make this only show if the build variant is google-cast enabled
                    SwitchSettingsItem(
                        title = stringResource(R.string.google_cast),
                        description = stringResource(R.string.google_cast_description),
                        checked = prefs.enableGoogleCast.value,
                        onCheckedChange = { prefs.enableGoogleCast.value = it },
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
                        checked = prefs.crossfadeEnabled.value,
                        onCheckedChange = { prefs.crossfadeEnabled.value = it },
                        isBeta = true,
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.crossfade_gapless),
                        description = stringResource(R.string.crossfade_gapless_desc),
                        checked = prefs.crossfadeGapless.value,
                        onCheckedChange = { prefs.crossfadeGapless.value = it },
                        enabled = prefs.crossfadeEnabled.value,
                    ),
                    IntegerChooserSettingsItem(
                        title = stringResource(R.string.crossfade_duration),
                        value = prefs.crossfadeDuration.value.toInt(),
                        valueRange = 1f..15f,
                        steps = 13,
                        isPercentage = false,
                        onValueChange = { prefs.crossfadeDuration.value = it.toFloat() },
                        enabled = prefs.crossfadeEnabled.value,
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
                        checked = prefs.persistentQueue.value,
                        onCheckedChange = { prefs.persistentQueue.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.persistent_shuffle_title),
                        description = stringResource(R.string.persistent_shuffle_desc),
                        checked = prefs.persistentShuffleAcrossQueues.value,
                        onCheckedChange = { prefs.persistentShuffleAcrossQueues.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.auto_load_more),
                        description = stringResource(R.string.auto_load_more_desc),
                        checked = prefs.autoLoadMore.value,
                        onCheckedChange = { prefs.autoLoadMore.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.disable_load_more_when_repeat_all),
                        description = stringResource(R.string.disable_load_more_when_repeat_all_desc),
                        checked = prefs.disableLoadMoreWhenRepeatAll.value,
                        onCheckedChange = { prefs.disableLoadMoreWhenRepeatAll.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.enable_similar_content),
                        description = stringResource(R.string.similar_content_desc),
                        checked = prefs.similarContent.value,
                        onCheckedChange = { prefs.similarContent.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.remember_shuffle_and_repeat),
                        description = stringResource(R.string.remember_shuffle_and_repeat_desc),
                        checked = prefs.rememberShuffleAndRepeat.value,
                        onCheckedChange = { prefs.rememberShuffleAndRepeat.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.shuffle_playlist_first),
                        description = stringResource(R.string.shuffle_playlist_first_desc),
                        checked = prefs.shufflePlaylistFirst.value,
                        onCheckedChange = { prefs.shufflePlaylistFirst.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.prevent_duplicate_tracks_in_queue),
                        description = stringResource(R.string.prevent_duplicate_tracks_in_queue_desc),
                        checked = prefs.preventDuplicateTracksInQueue.value,
                        onCheckedChange = { prefs.preventDuplicateTracksInQueue.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.auto_download_on_like),
                        description = stringResource(R.string.auto_download_on_like_desc),
                        checked = prefs.autoDownloadOnLike.value,
                        onCheckedChange = { prefs.autoDownloadOnLike.value = it },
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
                        checked = prefs.stopMusicOnTaskClear.value,
                        onCheckedChange = { prefs.stopMusicOnTaskClear.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.pause_music_when_media_is_muted),
                        checked = prefs.pauseOnMute.value,
                        onCheckedChange = { prefs.pauseOnMute.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.resume_on_bluetooth_connect),
                        checked = prefs.resumeOnBluetoothConnect.value,
                        onCheckedChange = { prefs.resumeOnBluetoothConnect.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.keep_screen_on_when_player_is_expanded),
                        checked = prefs.keepScreenOn.value,
                        onCheckedChange = { prefs.keepScreenOn.value = it },
                    ),
                ),
        )
    }
}
