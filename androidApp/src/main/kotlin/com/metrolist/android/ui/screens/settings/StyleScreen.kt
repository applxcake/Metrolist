package com.metrolist.android.ui.screens.settings

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.utils.AppIcon
import com.metrolist.android.utils.IconUtils
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.ThemeMode

@Composable
fun StyleScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val selectedAppIcon = AppIcon.fromPreference(Settings.shared.appIcon)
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
                        selectedOption =
                            if (Settings.shared.pureBlack || Settings.shared.themeMode == ThemeMode.PURE_BLACK) {
                                ThemeMode.PURE_BLACK
                            } else {
                                Settings.shared.themeMode
                            },
                        optionToString = { it.toDisplayName() },
                        onOptionSelected = { mode ->
                            when (mode) {
                                ThemeMode.PURE_BLACK -> {
                                    Settings.shared.themeMode = ThemeMode.PURE_BLACK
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

        SettingsSubScreenGroup(
            title = stringResource(R.string.appearance_app_icon),
            items =
                listOf(
                    ListChooserSettingsItem(
                        title = stringResource(R.string.appearance_app_icon),
                        description =
                            stringResource(
                                R.string.appearance_app_icon_description,
                                stringResource(selectedAppIcon.labelRes),
                                stringResource(R.string.appearance_app_icon_credit),
                            ),
                        options = AppIcon.entries,
                        selectedOption = selectedAppIcon,
                        optionToString = { stringResource(it.labelRes) },
                        optionIcon = { icon ->
                            Image(
                                painter = painterResource(icon.previewRes),
                                contentDescription = null,
                                modifier =
                                    Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                            )
                        },
                        onOptionSelected = { icon ->
                            Settings.shared.appIcon = icon.name
                            IconUtils.setIcon(context, icon)
                        },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.fonts),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.use_google_sans),
                        checked = Settings.shared.useGoogleSans,
                        onCheckedChange = { Settings.shared.useGoogleSans = it },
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
