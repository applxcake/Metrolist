package com.metrolist.android.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R
import com.metrolist.android.ui.component.catalogSettingsItems
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.catalog.CatalogTextResolver
import com.metrolist.shared.settings.catalog.MetrolistSettingsCatalog
import kotlinx.coroutines.launch

@Composable
fun ContentFiltersScreen(onNavigateBack: () -> Unit) {
    var hideExplicit by remember { mutableStateOf(Settings.shared.hideExplicit) }
    var explicitOnly by remember { mutableStateOf(Settings.shared.explicitOnly) }
    var hideShortSongs by remember { mutableStateOf(Settings.shared.hideShortSongs) }
    var minimumSongDurationSeconds by remember { mutableIntStateOf(Settings.shared.minimumSongDurationSeconds) }
    var blockAiSlopArtists by remember { mutableStateOf(Settings.shared.blockAiSlopArtists) }
    val scope = rememberCoroutineScope()

    SettingsSubScreen(
        title = stringResource(R.string.content_filters_title),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.content_filters_filtering),
            items =
                buildList {
                    add(
                        SwitchSettingsItem(
                            title = stringResource(R.string.hide_explicit),
                            description = stringResource(R.string.hide_explicit_desc),
                            checked = hideExplicit,
                            onCheckedChange = {
                                hideExplicit = it
                                Settings.shared.hideExplicit = it
                                if (it) {
                                    explicitOnly = false
                                    Settings.shared.explicitOnly = false
                                }
                                BlockedContent.contentFiltersChanged()
                            },
                        ),
                    )
                    add(
                        SwitchSettingsItem(
                            title = stringResource(R.string.block_ai_slop_artists),
                            description = stringResource(R.string.block_ai_slop_artists_desc),
                            checked = blockAiSlopArtists,
                            onCheckedChange = {
                                blockAiSlopArtists = it
                                Settings.shared.blockAiSlopArtists = it
                                BlockedContent.contentFiltersChanged()
                                if (it) scope.launch { BlockedContent.refreshAiSlopBlocklist(force = true) }
                            },
                        ),
                    )
                    add(
                        SwitchSettingsItem(
                            title = stringResource(R.string.explicit_only),
                            description = stringResource(R.string.explicit_only_desc),
                            checked = explicitOnly,
                            onCheckedChange = {
                                explicitOnly = it
                                Settings.shared.explicitOnly = it
                                if (it) {
                                    hideExplicit = false
                                    Settings.shared.hideExplicit = false
                                }
                                BlockedContent.contentFiltersChanged()
                            },
                        ),
                    )
                    add(
                        SwitchSettingsItem(
                            title = stringResource(R.string.hide_video_songs),
                            description = stringResource(R.string.hide_video_songs_desc),
                            checked = Settings.shared.hideVideoSongs,
                            onCheckedChange = {
                                Settings.shared.hideVideoSongs = it
                                BlockedContent.contentFiltersChanged()
                            },
                        ),
                    )
                    add(
                        SwitchSettingsItem(
                            title = stringResource(R.string.enable_music_videos),
                            description = stringResource(R.string.enable_music_videos_desc),
                            checked = Settings.shared.enableMusicVideos,
                            onCheckedChange = { Settings.shared.enableMusicVideos = it },
                        ),
                    )
                    add(
                        SwitchSettingsItem(
                            title = stringResource(R.string.hide_non_musical_videos),
                            description = stringResource(R.string.hide_non_musical_videos_desc),
                            checked = Settings.shared.hideNonMusicalVideos,
                            onCheckedChange = {
                                Settings.shared.hideNonMusicalVideos = it
                                BlockedContent.contentFiltersChanged()
                            },
                        ),
                    )
                    add(
                        SwitchSettingsItem(
                            title = stringResource(R.string.hide_short_songs),
                            description = stringResource(R.string.hide_short_songs_desc),
                            checked = hideShortSongs,
                            onCheckedChange = {
                                hideShortSongs = it
                                Settings.shared.hideShortSongs = it
                                BlockedContent.contentFiltersChanged()
                            },
                        ),
                    )
                    if (hideShortSongs) {
                        add(
                            IntegerChooserSettingsItem(
                                title = stringResource(R.string.minimum_song_duration),
                                description =
                                    stringResource(
                                        R.string.minimum_song_duration_desc,
                                        minimumSongDurationSeconds,
                                    ),
                                value = minimumSongDurationSeconds,
                                valueRange = 15f..180f,
                                steps = 10,
                                isPercentage = false,
                                onValueChange = {
                                    minimumSongDurationSeconds = it
                                    Settings.shared.minimumSongDurationSeconds = it
                                    BlockedContent.contentFiltersChanged()
                                },
                            ),
                        )
                    }
                    add(
                        SwitchSettingsItem(
                            title = stringResource(R.string.hide_podcasts),
                            description = stringResource(R.string.hide_podcasts_desc),
                            checked = Settings.shared.hidePodcasts,
                            onCheckedChange = {
                                Settings.shared.hidePodcasts = it
                                BlockedContent.contentFiltersChanged()
                            },
                        ),
                    )
                },
        )

        val catalogText =
            mapOf(
                "settings.content.showSubscriberCount" to stringResource(R.string.show_subscriber_count),
                "settings.content.showSubscriberCount.description" to stringResource(R.string.show_subscriber_count_desc),
                "settings.content.showMonthlyListeners" to stringResource(R.string.show_monthly_listeners),
                "settings.content.showMonthlyListeners.description" to stringResource(R.string.show_monthly_listeners_desc),
            )
        SettingsSubScreenGroup(
            title = stringResource(R.string.content_filters_artist_display),
            items =
                catalogSettingsItems(
                    settings =
                        MetrolistSettingsCatalog.content.pages
                            .single()
                            .groups
                            .single()
                            .settings,
                    resolver = CatalogTextResolver { key -> catalogText[key] ?: key },
                ),
        )
    }
}
