package com.metrolist.android.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R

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
                        title = stringResource(R.string.hide_video_songs),
                        description = stringResource(R.string.hide_video_songs_desc),
                        checked = false,
                        onCheckedChange = { },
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
                        checked = false,
                        onCheckedChange = { },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.show_monthly_listeners),
                        description = stringResource(R.string.show_monthly_listeners_desc),
                        checked = false,
                        onCheckedChange = { },
                    ),
                ),
        )
    }
}
