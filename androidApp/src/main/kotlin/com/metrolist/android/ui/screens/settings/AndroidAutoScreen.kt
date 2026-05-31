package com.metrolist.android.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R

@Composable
fun AndroidAutoScreen(onNavigateBack: () -> Unit) {
    SettingsSubScreen(
        title = stringResource(R.string.android_auto_title),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.android_auto_enable_on_wireless),
                        description = stringResource(R.string.android_auto_enable_on_wireless_desc),
                        checked = false,
                        onCheckedChange = { },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.android_auto_show_progress),
                        description = stringResource(R.string.android_auto_show_progress_desc),
                        checked = false,
                        onCheckedChange = { },
                    ),
                ),
        )
    }
}
