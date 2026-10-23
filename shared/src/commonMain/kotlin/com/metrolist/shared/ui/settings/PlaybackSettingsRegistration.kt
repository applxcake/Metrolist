/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@file:Suppress("FunctionName", "ktlint:standard:no-wildcard-imports")

package com.metrolist.shared.ui.settings

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import com.metrolist.shared.generated.resources.*
import com.metrolist.shared.settings.KeepScreenOnMode
import com.metrolist.shared.settings.LoudnessLevel
import com.metrolist.shared.settings.MusicVideoQuality
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.utils.formatPlaybackPitch
import com.metrolist.shared.utils.formatPlaybackSpeed
import com.metrolist.shared.utils.playbackPitchToSemitones
import com.metrolist.shared.utils.semitonesToPlaybackPitch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
internal fun SettingsUiRegistryBuilder.registerPlaybackSettings(host: SharedSettingsHost) {
    val settings = Settings.shared
    val audioQualityChoices =
        listOf(
            SettingsChoice("LOW", stringResource(Res.string.audio_quality_low)),
            SettingsChoice("AUTO", stringResource(Res.string.audio_quality_auto)),
            SettingsChoice("HIGH", stringResource(Res.string.audio_quality_high)),
        )
    val loudnessLevelChoices =
        LoudnessLevel.entries.map { level ->
            SettingsChoice(
                level.name,
                stringResource(
                    when (level) {
                        LoudnessLevel.AGGRESSIVE -> Res.string.loudness_level_aggressive
                        LoudnessLevel.LOUD -> Res.string.loudness_level_loud
                        LoudnessLevel.BALANCED -> Res.string.loudness_level_balanced
                        LoudnessLevel.QUIET -> Res.string.loudness_level_quiet
                    },
                ),
            )
        }
    val musicVideoQualityChoices =
        listOf(
            SettingsChoice(MusicVideoQuality.AUTO.name, stringResource(Res.string.audio_quality_auto)),
            SettingsChoice(MusicVideoQuality.P2160.name, "4K (2160p)"),
            SettingsChoice(MusicVideoQuality.P1080.name, "1080p"),
            SettingsChoice(MusicVideoQuality.P720.name, "720p"),
            SettingsChoice(MusicVideoQuality.P480.name, "480p"),
        )
    page(
        id = SettingsPageId.PLAYER,
        title = stringResource(Res.string.player_settings_title),
        subtitle = stringResource(Res.string.settings_player_audio_description),
        icon = MetrolistIcons.Outlined.PlayArrow,
        tone = SettingsTone.ROSE,
    ) {
        if (host.platform != SettingsPlatform.IOS) {
            group("cast", stringResource(Res.string.cast)) {
                switch(
                    id = "castEnabled",
                    title = stringResource(Res.string.cast),
                    description = stringResource(Res.string.cast_description),
                    checked = settings.castEnabled,
                ) {
                    settings.castEnabled = it
                }
            }
        }
        group("audio", stringResource(Res.string.general)) {
            choice(
                id = "audioQuality",
                title = stringResource(Res.string.audio_quality),
                valueLabel = audioQualityChoices.firstOrNull { it.id == settings.audioQuality }?.label,
                choices = audioQualityChoices,
                selectedChoiceId = settings.audioQuality,
            ) {
                settings.audioQuality = it
                host.onSettingChanged(SettingsChangeEffect.AUDIO, null)
            }
            switch("audioNormalization", stringResource(Res.string.audio_normalization), checked = settings.audioNormalization) {
                settings.audioNormalization = it
                host.onSettingChanged(SettingsChangeEffect.AUDIO, null)
            }
            choice(
                id = "loudnessLevel",
                title = stringResource(Res.string.loudness_level),
                valueLabel = loudnessLevelChoices.first { it.id == settings.loudnessLevel.name }.label,
                choices = loudnessLevelChoices,
                selectedChoiceId = settings.loudnessLevel.name,
                enabled = settings.audioNormalization,
            ) {
                settings.loudnessLevel = LoudnessLevel.valueOf(it)
                host.onSettingChanged(SettingsChangeEffect.AUDIO, null)
            }
            switch(
                id = "skipSilence",
                title = stringResource(Res.string.skip_silence),
                description = stringResource(Res.string.skip_silence_desc),
                checked = settings.skipSilence,
            ) {
                settings.skipSilence = it
                host.onSettingChanged(SettingsChangeEffect.AUDIO, null)
            }
            if (host.platform != SettingsPlatform.IOS) {
                switch(
                    id = "skipSilenceInstant",
                    title = stringResource(Res.string.skip_silence_instant),
                    description = stringResource(Res.string.skip_silence_instant_desc),
                    checked = settings.skipSilenceInstant,
                    enabled = settings.skipSilence,
                ) {
                    settings.skipSilenceInstant = it
                    host.onSettingChanged(SettingsChangeEffect.AUDIO, null)
                }
            }
            switch(
                id = "autoSkipOnError",
                title = stringResource(Res.string.auto_skip_next_on_error),
                description = stringResource(Res.string.auto_skip_next_on_error_desc),
                checked = settings.autoSkipNextOnError,
            ) { settings.autoSkipNextOnError = it }
            slider(
                id = "seekDuration",
                title = stringResource(Res.string.seek_duration),
                description =
                    stringResource(
                        when (host.platform) {
                            SettingsPlatform.DESKTOP -> Res.string.seek_duration_description
                            SettingsPlatform.ANDROID -> Res.string.seek_duration_description_android
                            SettingsPlatform.IOS -> Res.string.seek_duration_description_skip_controls
                        },
                    ),
                valueLabel = stringResource(Res.string.settings_seconds_value, settings.seekDurationSeconds),
                value = settings.seekDurationSeconds.toFloat(),
                range = 5f..30f,
                steps = 4,
                valueFormatter = { stringResource(Res.string.settings_seconds_value, it.roundToInt()) },
            ) { settings.seekDurationSeconds = it.roundToInt() }
            if (host.platform != SettingsPlatform.DESKTOP) {
                switch(
                    id = "seekExtraSeconds",
                    title = stringResource(Res.string.seek_seconds_addup),
                    description = stringResource(Res.string.seek_seconds_addup_desc),
                    checked = settings.seekExtraSeconds,
                ) { settings.seekExtraSeconds = it }
            }
            if (host.platform != SettingsPlatform.IOS) {
                switch(
                    id = "varispeed",
                    title = stringResource(Res.string.varispeed),
                    description = stringResource(Res.string.varispeed_description),
                    checked = settings.varispeed,
                ) { enabled ->
                    settings.varispeed = enabled
                    if (enabled) {
                        settings.playbackPitch = settings.playbackSpeed
                        host.onFloatSettingChanged(SettingsChangeEffect.PLAYBACK_PITCH, settings.playbackPitch)
                    }
                }
            }
            if (host.platform == SettingsPlatform.ANDROID) {
                switch(
                    id = "audioTrackPlaybackParams",
                    title = stringResource(Res.string.audio_track_playback_params),
                    description = stringResource(Res.string.audio_track_playback_params_description),
                    checked = settings.audioTrackPlaybackParams,
                ) { settings.audioTrackPlaybackParams = it }
            }
            if (host.platform == SettingsPlatform.DESKTOP) {
                val playbackSpeed = host.playbackSpeedOverride ?: settings.playbackSpeed
                slider(
                    id = "playbackSpeed",
                    title = stringResource(Res.string.playback_speed),
                    description = host.playbackSpeedDescription,
                    valueLabel = stringResource(Res.string.playback_speed_value, formatPlaybackSpeed(playbackSpeed)),
                    value = playbackSpeed.coerceIn(0.5f, 2f),
                    range = 0.5f..2f,
                    steps = 29,
                    enabled = host.playbackSpeedEnabled,
                    valueFormatter = { stringResource(Res.string.playback_speed_value, formatPlaybackSpeed(it)) },
                ) { value ->
                    val rounded = (value * 20).roundToInt() / 20f
                    settings.playbackSpeed = rounded
                    host.onFloatSettingChanged(SettingsChangeEffect.PLAYBACK_SPEED, rounded)
                    if (settings.varispeed) {
                        settings.playbackPitch = rounded
                        host.onFloatSettingChanged(SettingsChangeEffect.PLAYBACK_PITCH, rounded)
                    }
                }
                if (!settings.varispeed) {
                    val playbackPitchSemitones = playbackPitchToSemitones(settings.playbackPitch)
                    slider(
                        id = "playbackPitch",
                        title = stringResource(Res.string.playback_pitch),
                        valueLabel = formatPlaybackPitch(playbackPitchSemitones),
                        value = playbackPitchSemitones.toFloat(),
                        range = -12f..12f,
                        steps = 23,
                        valueFormatter = { formatPlaybackPitch(it.roundToInt()) },
                    ) { value ->
                        val semitones = value.roundToInt().coerceIn(-12, 12)
                        settings.playbackPitch = semitonesToPlaybackPitch(semitones)
                        host.onFloatSettingChanged(SettingsChangeEffect.PLAYBACK_PITCH, settings.playbackPitch)
                    }
                }
            }
        }
        if (host.platform != SettingsPlatform.IOS) {
            group("video", stringResource(Res.string.video)) {
                switch(
                    id = "musicVideoPlaybackEnabled",
                    title = stringResource(Res.string.play_music_videos),
                    description = stringResource(Res.string.play_music_videos_description),
                    checked = settings.musicVideoPlaybackEnabled,
                ) { enabled ->
                    settings.musicVideoPlaybackEnabled = enabled
                    host.onSettingChanged(SettingsChangeEffect.VIDEO_PLAYBACK, enabled)
                }
                choice(
                    id = "musicVideoQuality",
                    title = stringResource(Res.string.music_video_quality),
                    description = stringResource(Res.string.music_video_quality_desc),
                    valueLabel = musicVideoQualityChoices.firstOrNull { it.id == settings.musicVideoQuality.name }?.label,
                    choices = musicVideoQualityChoices,
                    selectedChoiceId = settings.musicVideoQuality.name,
                    enabled = settings.musicVideoPlaybackEnabled,
                ) { choiceId ->
                    runCatching { MusicVideoQuality.valueOf(choiceId) }.getOrNull()?.let {
                        settings.musicVideoQuality = it
                    }
                }
            }
        }
        group("crossfade", stringResource(Res.string.crossfade)) {
            switch(
                id = "crossfadeEnabled",
                title = stringResource(Res.string.crossfade),
                description = stringResource(Res.string.track_transition_fade_desc),
                checked = settings.crossfadeEnabled,
            ) {
                settings.crossfadeEnabled = it
                host.onSettingChanged(SettingsChangeEffect.AUDIO, null)
            }
            slider(
                id = "crossfadeDuration",
                title = stringResource(Res.string.crossfade_duration),
                valueLabel = stringResource(Res.string.settings_seconds_value, settings.crossfadeDuration.roundToInt()),
                value = settings.crossfadeDuration,
                range = 1f..15f,
                steps = 13,
                enabled = settings.crossfadeEnabled,
                valueFormatter = { stringResource(Res.string.settings_seconds_value, it.roundToInt()) },
            ) {
                settings.crossfadeDuration = it.roundToInt().toFloat()
                host.onSettingChanged(SettingsChangeEffect.AUDIO, null)
            }
            switch(
                id = "crossfadeGapless",
                title = stringResource(Res.string.crossfade_gapless),
                description = stringResource(Res.string.crossfade_gapless_desc),
                checked = settings.crossfadeGapless,
                enabled = settings.crossfadeEnabled,
            ) {
                settings.crossfadeGapless = it
                host.onSettingChanged(SettingsChangeEffect.AUDIO, null)
            }
        }
        group("automix", stringResource(Res.string.automix)) {
            switch(
                id = "automixEnabled",
                title = stringResource(Res.string.automix),
                description = stringResource(Res.string.automix_desc),
                checked = settings.automixEnabled,
            ) {
                settings.automixEnabled = it
                host.onSettingChanged(SettingsChangeEffect.AUDIO, null)
            }
        }
        group("queue", stringResource(Res.string.queue)) {
            switch(
                id = "persistentQueue",
                title = stringResource(Res.string.persistent_queue),
                description = stringResource(Res.string.persistent_queue_desc),
                checked = settings.persistentQueue,
            ) { settings.persistentQueue = it }
            if (settings.persistentQueue) {
                switch(
                    id = "promptContinuePlayback",
                    title = stringResource(Res.string.prompt_continue_playback),
                    description = stringResource(Res.string.prompt_continue_playback_desc),
                    checked = settings.promptContinuePlayback,
                ) { settings.promptContinuePlayback = it }
            }
            switch(
                id = "persistentShuffle",
                title = stringResource(Res.string.persistent_shuffle_title),
                description = stringResource(Res.string.persistent_shuffle_desc),
                checked = settings.persistentShuffleAcrossQueues,
            ) { settings.persistentShuffleAcrossQueues = it }
            switch(
                id = "preventDuplicates",
                title = stringResource(Res.string.prevent_duplicate_tracks_in_queue),
                description = stringResource(Res.string.prevent_duplicate_tracks_in_queue_desc),
                checked = settings.preventDuplicateTracksInQueue,
            ) { settings.preventDuplicateTracksInQueue = it }
            switch(
                id = "autoLoadMore",
                title = stringResource(Res.string.auto_load_more),
                description = stringResource(Res.string.auto_load_more_desc),
                checked = settings.autoLoadMore,
            ) { settings.autoLoadMore = it }
            switch(
                id = "rememberShuffleRepeat",
                title = stringResource(Res.string.remember_shuffle_and_repeat),
                description = stringResource(Res.string.remember_shuffle_and_repeat_desc),
                checked = settings.rememberShuffleAndRepeat,
            ) { settings.rememberShuffleAndRepeat = it }
            switch(
                id = "autoDownloadOnLike",
                title = stringResource(Res.string.auto_download_on_like),
                checked = settings.autoDownloadOnLike,
            ) { enabled ->
                if (host.platform == SettingsPlatform.ANDROID) {
                    host.onSettingChanged(SettingsChangeEffect.AUTO_DOWNLOAD_ON_LIKE, enabled)
                } else {
                    settings.autoDownloadOnLike = enabled
                }
            }
        }
        if (host.platform != SettingsPlatform.DESKTOP) {
            group("device", stringResource(Res.string.appearance_misc)) {
                if (host.platform == SettingsPlatform.ANDROID) {
                    switch(
                        "stopOnTaskClear",
                        stringResource(Res.string.stop_music_on_task_clear),
                        checked = settings.stopMusicOnTaskClear,
                    ) {
                        settings.stopMusicOnTaskClear = it
                    }
                }
                switch(
                    id = "pauseOnMute",
                    title = stringResource(Res.string.pause_music_when_media_is_muted),
                    description = stringResource(Res.string.pause_music_when_media_is_muted_desc),
                    checked = settings.pauseOnMute,
                ) { settings.pauseOnMute = it }
                val choices =
                    listOf(
                        SettingsChoice(KeepScreenOnMode.NEVER.name, stringResource(Res.string.none)),
                        SettingsChoice(KeepScreenOnMode.PLAYER.name, stringResource(Res.string.appearance_player)),
                        SettingsChoice(KeepScreenOnMode.LYRICS.name, stringResource(Res.string.lyrics)),
                        SettingsChoice(
                            KeepScreenOnMode.PLAYER_AND_LYRICS.name,
                            stringResource(
                                Res.string.keep_screen_on_both,
                                stringResource(Res.string.lyrics),
                                stringResource(Res.string.appearance_player),
                            ),
                        ),
                    )
                choice(
                    id = "keepScreenOnMode",
                    title = stringResource(Res.string.keep_screen_on),
                    valueLabel = choices.first { it.id == settings.keepScreenOnMode.name }.label,
                    choices = choices,
                    selectedChoiceId = settings.keepScreenOnMode.name,
                ) { settings.keepScreenOnMode = KeepScreenOnMode.valueOf(it) }
            }
        }
    }
}
