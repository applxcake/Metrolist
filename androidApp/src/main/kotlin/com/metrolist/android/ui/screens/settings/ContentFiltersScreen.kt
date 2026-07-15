package com.metrolist.android.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.BlockedContent

@Composable
fun ContentFiltersScreen(onNavigateBack: () -> Unit) {
    SettingsSubScreen(
        title = stringResource(R.string.content_filters_title),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.content_filters_filtering),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.hide_explicit),
                        description = stringResource(R.string.hide_explicit_desc),
                        checked = Settings.shared.hideExplicit,
                        onCheckedChange = {
                            Settings.shared.hideExplicit = it
                            BlockedContent.contentFiltersChanged()
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.hide_video_songs),
                        description = stringResource(R.string.hide_video_songs_desc),
                        checked = Settings.shared.hideVideoSongs,
                        onCheckedChange = {
                            Settings.shared.hideVideoSongs = it
                            BlockedContent.contentFiltersChanged()
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.hide_podcasts),
                        description = stringResource(R.string.hide_podcasts_desc),
                        checked = Settings.shared.hidePodcasts,
                        onCheckedChange = {
                            Settings.shared.hidePodcasts = it
                            BlockedContent.contentFiltersChanged()
                        },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.content_filters_artist_display),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.show_subscriber_count),
                        description = stringResource(R.string.show_subscriber_count_desc),
                        checked = Settings.shared.showArtistSubscriberCount,
                        onCheckedChange = { Settings.shared.showArtistSubscriberCount = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.show_monthly_listeners),
                        description = stringResource(R.string.show_monthly_listeners_desc),
                        checked = Settings.shared.showMonthlyListeners,
                        onCheckedChange = { Settings.shared.showMonthlyListeners = it },
                    ),
                ),
        )
    }
}
