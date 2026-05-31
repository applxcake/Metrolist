package com.metrolist.android.ui.screens.settings

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R

@Composable
fun AboutScreen(onNavigateBack: () -> Unit) {
    SettingsSubScreen(
        title = stringResource(R.string.settings_about_title),
        onNavigateBack = onNavigateBack,
    ) {
        Text(text = "hi")
    }
}