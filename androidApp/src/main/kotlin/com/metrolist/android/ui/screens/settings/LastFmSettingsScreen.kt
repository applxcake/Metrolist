package com.metrolist.android.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R

@Composable
fun LastFmSettingsScreen(onNavigateBack: () -> Unit) {
    SettingsSubScreen(
        title = stringResource(R.string.lastfm_title),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.lastfm_enable),
                        description = stringResource(R.string.lastfm_enable_desc),
                        checked = false,
                        onCheckedChange = { },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.lastfm_now_playing),
                        description = stringResource(R.string.lastfm_now_playing_desc),
                        checked = false,
                        onCheckedChange = { },
                    ),
                ),
        )
    }
}
