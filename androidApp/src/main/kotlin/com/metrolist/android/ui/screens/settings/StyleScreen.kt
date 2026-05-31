package com.metrolist.android.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.ThemeMode

@Composable
fun StyleScreen(onNavigateBack: () -> Unit) {
    SettingsSubScreen(
        title = stringResource(R.string.appearance_style),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.theme_mode),
            items =
                listOf(
                    ListChooserSettingsItem(
                        title = stringResource(R.string.theme_mode),
                        options = ThemeMode.entries,
                        selectedOption = Settings.shared.themeMode,
                        optionToString = { it.toDisplayName() },
                        onOptionSelected = { mode ->
                            when (mode) {
                                ThemeMode.PURE_BLACK -> {
                                    Settings.shared.themeMode = ThemeMode.DARK
                                    Settings.shared.pureBlack = true
                                }
                                ThemeMode.DARK -> {
                                    Settings.shared.themeMode = ThemeMode.DARK
                                    Settings.shared.pureBlack = false
                                }
                                else -> {
                                    Settings.shared.themeMode = mode
                                    Settings.shared.pureBlack = false
                                }
                            }
                        },
                    ),
                ),
        )
    }
}

private fun ThemeMode.toDisplayName(): String =
    when (this) {
        ThemeMode.AUTO -> "Auto"
        ThemeMode.LIGHT -> "Light"
        ThemeMode.DARK -> "Dark"
        ThemeMode.PURE_BLACK -> "Pure black"
    }
