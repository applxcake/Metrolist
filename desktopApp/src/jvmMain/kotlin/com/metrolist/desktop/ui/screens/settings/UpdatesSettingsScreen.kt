/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.app.AppState
import com.metrolist.desktop.state.app.UiState
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.check_for_updates
import com.metrolist.shared.generated.resources.check_for_updates_desc
import com.metrolist.shared.generated.resources.update_available
import com.metrolist.shared.generated.resources.update_downloading_manager
import com.metrolist.shared.generated.resources.update_failed
import com.metrolist.shared.generated.resources.update_settings
import com.metrolist.shared.generated.resources.update_version_available
import com.metrolist.shared.generated.resources.updates
import com.metrolist.shared.generated.resources.updates_changelogs
import com.metrolist.shared.generated.resources.updates_check
import com.metrolist.shared.generated.resources.updates_checking
import com.metrolist.shared.generated.resources.updates_error
import com.metrolist.shared.generated.resources.updates_no_updates
import com.metrolist.shared.generated.resources.updates_retry
import com.metrolist.shared.generated.resources.updates_status_current
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import com.metrolist.shared.utils.OsUtil
import org.jetbrains.compose.resources.stringResource

@Composable
fun UpdatesSettingsScreen(colorScheme: ColorScheme) {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = Modifier.fillMaxSize().verticalScrollWithDrag(rememberScrollState()).padding(vertical = 28.dp),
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
                    if (!OsUtil.isWindows) {
                        add(
                            Material3SettingsItem(
                                icon = MetrolistIcons.Outlined.NewReleases,
                                title = { Text(stringResource(Res.string.updates_changelogs)) },
                                description = { Text(stringResource(Res.string.updates_status_current, BuildConfig.APP_VERSION)) },
                                onClick = { uriHandler.openUri("https://github.com/MetrolistGroup/Metrolist/releases") },
                            ),
                        )
                        return@buildList
                    }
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
                    add(
                        Material3SettingsItem(
                            icon = MetrolistIcons.Outlined.Refresh,
                            title = {
                                Text(
                                    stringResource(
                                        when {
                                            UiState.isCheckingForUpdates -> Res.string.updates_checking
                                            UiState.updateCheckFailed -> Res.string.updates_error
                                            UiState.hasCheckedForUpdates && UiState.availableUpdate == null -> Res.string.updates_no_updates
                                            else -> Res.string.updates_check
                                        },
                                    ),
                                )
                            },
                            description =
                                if (UiState.updateCheckFailed) {
                                    { Text(stringResource(Res.string.updates_retry)) }
                                } else {
                                    null
                                },
                            enabled = !UiState.isCheckingForUpdates,
                            onClick = AppState::checkForUpdates,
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
