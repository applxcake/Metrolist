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
import androidx.compose.runtime.rememberCoroutineScope
import com.metrolist.shared.generated.resources.*
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun SettingsUiRegistryBuilder.registerContentSettings(host: SharedSettingsHost) {
    val settings = Settings.shared
    val scope = rememberCoroutineScope()
    page(
        id = SettingsPageId.CONTENT,
        title = stringResource(Res.string.settings_content_title),
        subtitle = stringResource(Res.string.settings_content_description),
        icon = MetrolistIcons.Outlined.Language,
        tone = SettingsTone.ROSE,
    ) {
        val contentLanguageChoices = host.hostChoices[SettingsHostChoice.CONTENT_LANGUAGE].orEmpty()
        val contentCountryChoices = host.hostChoices[SettingsHostChoice.CONTENT_COUNTRY].orEmpty()
        val appLanguageChoices = host.hostChoices[SettingsHostChoice.APP_LANGUAGE].orEmpty()
        if (contentLanguageChoices.isNotEmpty() || contentCountryChoices.isNotEmpty() || appLanguageChoices.isNotEmpty()) {
            group("localization", stringResource(Res.string.settings_localization)) {
                if (contentLanguageChoices.isNotEmpty()) {
                    choice(
                        id = "contentLanguage",
                        title = stringResource(Res.string.settings_content_language),
                        valueLabel =
                            contentLanguageChoices.firstOrNull { it.id == settings.contentLanguage }?.label ?: settings.contentLanguage,
                        choices = contentLanguageChoices,
                        selectedChoiceId = settings.contentLanguage,
                    ) { host.onHostChoiceSelected(SettingsHostChoice.CONTENT_LANGUAGE, it) }
                }
                if (contentCountryChoices.isNotEmpty()) {
                    choice(
                        id = "contentCountry",
                        title = stringResource(Res.string.settings_content_country),
                        valueLabel =
                            contentCountryChoices.firstOrNull { it.id == settings.contentCountry }?.label ?: settings.contentCountry,
                        choices = contentCountryChoices,
                        selectedChoiceId = settings.contentCountry,
                    ) { host.onHostChoiceSelected(SettingsHostChoice.CONTENT_COUNTRY, it) }
                }
                if (appLanguageChoices.isNotEmpty()) {
                    choice(
                        id = "appLanguage",
                        title = stringResource(Res.string.app_language),
                        valueLabel = appLanguageChoices.firstOrNull { it.id == settings.appLanguage }?.label ?: settings.appLanguage,
                        choices = appLanguageChoices,
                        selectedChoiceId = settings.appLanguage,
                    ) { host.onHostChoiceSelected(SettingsHostChoice.APP_LANGUAGE, it) }
                }
            }
        }
        group("filtering", stringResource(Res.string.content_filters_filtering)) {
            switch(
                id = "hideExplicit",
                title = stringResource(Res.string.hide_explicit),
                description = stringResource(Res.string.hide_explicit_desc),
                checked = settings.hideExplicit,
            ) {
                settings.hideExplicit = it
                if (it) settings.explicitOnly = false
                BlockedContent.contentFiltersChanged()
                host.onSettingChanged(SettingsChangeEffect.CONTENT, null)
            }
            switch(
                id = "explicitOnly",
                title = stringResource(Res.string.explicit_only),
                description = stringResource(Res.string.explicit_only_desc),
                checked = settings.explicitOnly,
            ) {
                settings.explicitOnly = it
                if (it) settings.hideExplicit = false
                BlockedContent.contentFiltersChanged()
                host.onSettingChanged(SettingsChangeEffect.CONTENT, null)
            }
            switch(
                id = "blockAiArtists",
                title = stringResource(Res.string.block_ai_slop_artists),
                description = stringResource(Res.string.block_ai_slop_artists_desc),
                checked = settings.blockAiSlopArtists,
                secondaryAction = host.blockAiSlopSourceAction,
            ) {
                settings.blockAiSlopArtists = it
                BlockedContent.contentFiltersChanged()
                if (it) scope.launch { BlockedContent.refreshAiSlopBlocklist(force = true) }
                host.onSettingChanged(SettingsChangeEffect.CONTENT, null)
            }
            switch(
                id = "hideVideoSongs",
                title = stringResource(Res.string.hide_video_songs),
                description = stringResource(Res.string.hide_video_songs_desc),
                checked = settings.hideVideoSongs,
            ) {
                settings.hideVideoSongs = it
                BlockedContent.contentFiltersChanged()
                host.onSettingChanged(SettingsChangeEffect.CONTENT, null)
            }
            switch(
                id = "hideNonMusicalVideos",
                title = stringResource(Res.string.hide_non_musical_videos),
                description = stringResource(Res.string.hide_non_musical_videos_desc),
                checked = settings.hideNonMusicalVideos,
            ) {
                settings.hideNonMusicalVideos = it
                BlockedContent.contentFiltersChanged()
                host.onSettingChanged(SettingsChangeEffect.CONTENT, null)
            }
            switch(
                id = "hideShortSongs",
                title = stringResource(Res.string.hide_short_songs),
                description = stringResource(Res.string.hide_short_songs_desc),
                checked = settings.hideShortSongs,
            ) {
                settings.hideShortSongs = it
                BlockedContent.contentFiltersChanged()
                host.onSettingChanged(SettingsChangeEffect.CONTENT, null)
            }
            if (settings.hideShortSongs) {
                slider(
                    id = "minimumDuration",
                    title = stringResource(Res.string.minimum_song_duration),
                    description = stringResource(Res.string.minimum_song_duration_desc, settings.minimumSongDurationSeconds),
                    valueLabel = "${settings.minimumSongDurationSeconds} s",
                    value = settings.minimumSongDurationSeconds.toFloat(),
                    range = 15f..180f,
                    steps = 10,
                    valueFormatter = { "${it.roundToInt()} s" },
                ) {
                    settings.minimumSongDurationSeconds = it.roundToInt()
                    BlockedContent.contentFiltersChanged()
                    host.onSettingChanged(SettingsChangeEffect.CONTENT, null)
                }
            }
            switch(
                id = "hidePodcasts",
                title = stringResource(Res.string.hide_podcasts),
                description = stringResource(Res.string.hide_podcasts_desc),
                checked = settings.hidePodcasts,
            ) {
                settings.hidePodcasts = it
                BlockedContent.contentFiltersChanged()
                host.onSettingChanged(SettingsChangeEffect.CONTENT, null)
            }
        }
        group("artistDisplay", stringResource(Res.string.content_filters_artist_display)) {
            switch(
                id = "artistPhotos",
                title = stringResource(Res.string.settings_show_artist_photos),
                description = stringResource(Res.string.settings_show_artist_photos_description),
                checked = settings.showArtistPhotos,
            ) { settings.showArtistPhotos = it }
            switch(
                id = "subscriberCount",
                title = stringResource(Res.string.show_subscriber_count),
                description = stringResource(Res.string.show_subscriber_count_desc),
                checked = settings.showArtistSubscriberCount,
            ) { settings.showArtistSubscriberCount = it }
            switch(
                id = "monthlyListeners",
                title = stringResource(Res.string.show_monthly_listeners),
                description = stringResource(Res.string.show_monthly_listeners_desc),
                checked = settings.showMonthlyListeners,
            ) { settings.showMonthlyListeners = it }
        }
        val artistIconSourceChoices = host.hostChoices[SettingsHostChoice.ARTIST_ICON_SOURCE].orEmpty()
        val artistBannerSourceChoices = host.hostChoices[SettingsHostChoice.ARTIST_BANNER_SOURCE].orEmpty()
        if (artistIconSourceChoices.isNotEmpty() || artistBannerSourceChoices.isNotEmpty()) {
            group("artistSources", stringResource(Res.string.settings_artist_sources)) {
                if (artistIconSourceChoices.isNotEmpty()) {
                    choice(
                        id = "artistIconSource",
                        title = stringResource(Res.string.settings_artist_icon_source),
                        description = stringResource(Res.string.settings_artist_icon_source_description),
                        valueLabel = artistIconSourceChoices.firstOrNull { it.id == settings.artistIconSource }?.label,
                        choices = artistIconSourceChoices,
                        selectedChoiceId = settings.artistIconSource,
                    ) { host.onHostChoiceSelected(SettingsHostChoice.ARTIST_ICON_SOURCE, it) }
                }
                if (artistBannerSourceChoices.isNotEmpty()) {
                    choice(
                        id = "artistBannerSource",
                        title = stringResource(Res.string.settings_artist_banner_source),
                        description = stringResource(Res.string.settings_artist_banner_source_description),
                        valueLabel = artistBannerSourceChoices.firstOrNull { it.id == settings.artistBannerSource }?.label,
                        choices = artistBannerSourceChoices,
                        selectedChoiceId = settings.artistBannerSource,
                    ) { host.onHostChoiceSelected(SettingsHostChoice.ARTIST_BANNER_SOURCE, it) }
                }
                switch(
                    id = "lastFmPhotoAutoCycle",
                    title = stringResource(Res.string.settings_lastfm_photo_auto_cycle),
                    description = stringResource(Res.string.settings_lastfm_photo_auto_cycle_description),
                    checked = settings.lastFmPhotoAutoCycle,
                ) { host.onSettingChanged(SettingsChangeEffect.ARTIST_PHOTO_AUTO_CYCLE, it) }
                slider(
                    id = "lastFmPhotoCycleInterval",
                    title = stringResource(Res.string.settings_lastfm_photo_cycle_interval),
                    valueLabel = stringResource(Res.string.settings_seconds_value, settings.lastFmPhotoCycleInterval.roundToInt()),
                    value = settings.lastFmPhotoCycleInterval.coerceIn(3f, 30f),
                    range = 3f..30f,
                    steps = 26,
                    enabled = settings.lastFmPhotoAutoCycle,
                    valueFormatter = { stringResource(Res.string.settings_seconds_value, it.roundToInt()) },
                ) { host.onFloatSettingChanged(SettingsChangeEffect.ARTIST_PHOTO_CYCLE_INTERVAL, it.roundToInt().toFloat()) }
            }
        }
        if (host.homeSections.isNotEmpty()) {
            group(
                id = "homeSections",
                title = stringResource(Res.string.settings_home_sections),
                description = stringResource(Res.string.settings_home_sections_description),
            ) {
                host.homeSections.forEach { section ->
                    switch(
                        id = "homeSection:${section.id}",
                        title = section.title,
                        description = section.description,
                        checked = section.visible,
                    ) { visible -> host.onHomeSectionVisibilityChanged(section.preferenceKey, visible) }
                }
            }
        }
    }
}
