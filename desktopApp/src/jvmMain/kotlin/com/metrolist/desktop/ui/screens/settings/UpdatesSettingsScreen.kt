/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.app.AppState
import com.metrolist.desktop.state.app.UiState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.check_for_updates
import com.metrolist.shared.generated.resources.check_for_updates_desc
import com.metrolist.shared.generated.resources.update_available
import com.metrolist.shared.generated.resources.update_downloading_manager
import com.metrolist.shared.generated.resources.update_failed
import com.metrolist.shared.generated.resources.update_settings
import com.metrolist.shared.generated.resources.update_version_available
import com.metrolist.shared.generated.resources.updates
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun UpdatesSettingsScreen(colorScheme: ColorScheme) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 28.dp),
    ) {
        Text(
            stringResource(Res.string.updates),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        )

        Material3SettingsGroup(
            title = stringResource(Res.string.update_settings),
            colorScheme = colorScheme,
            items =
                buildList {
                    add(
                        Material3SettingsItem(
                            icon = MetrolistIcons.Outlined.Update,
                            title = { Text(stringResource(Res.string.check_for_updates)) },
                            description = { Text(stringResource(Res.string.check_for_updates_desc)) },
                            enabled = true,
                            checked = Settings.shared.checkForUpdates,
                            onClick = {
                                val newValue = !Settings.shared.checkForUpdates
                                Settings.shared.checkForUpdates = newValue
                                if (newValue) AppState.checkForUpdates()
                            },
                            trailingContent = { SettingsSwitch(checked = Settings.shared.checkForUpdates, enabled = true) },
                        ),
                    )
                    if (UiState.availableUpdate != null) {
                        add(
                            Material3SettingsItem(
                                icon = MetrolistIcons.Outlined.NewReleases,
                                title = {
                                    Text(
                                        when {
                                            UiState.isDownloadingUpdate -> stringResource(Res.string.update_downloading_manager)
                                            UiState.updateDownloadError != null -> stringResource(Res.string.update_failed)
                                            else -> stringResource(Res.string.update_available)
                                        },
                                    )
                                },
                                description = {
                                    Text(
                                        UiState.updateDownloadError
                                            ?: stringResource(
                                                Res.string.update_version_available,
                                                UiState.availableUpdate.toString(),
                                            ),
                                    )
                                },
                                onClick = { AppState.installUpdate() },
                                trailingContent = {
                                    Icon(
                                        MetrolistIcons.Default.ChevronRight,
                                        contentDescription = null,
                                        tint = colorScheme.onSurfaceVariant,
                                    )
                                },
                            ),
                        )
                    }
                },
        )
    }
}
