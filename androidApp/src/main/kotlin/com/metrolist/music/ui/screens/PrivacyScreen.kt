/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.metrolist.music.R
import com.metrolist.music.constants.DisableScreenshotKey
import com.metrolist.music.constants.PauseListenHistoryKey
import com.metrolist.music.constants.PauseSearchHistoryKey
import com.metrolist.music.constants.DeveloperModeKey
import com.metrolist.music.constants.ProxyEnabledKey
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem
import com.metrolist.music.utils.rememberPreference
import com.metrolist.music.viewmodels.PrivacyViewModel

@Composable
fun PrivacyScreen(
    onNavigateBack: () -> Unit,
    viewModel: PrivacyViewModel = hiltViewModel()
) {
    var pauseListenHistory by rememberPreference(PauseListenHistoryKey, false)
    var pauseSearchHistory by rememberPreference(PauseSearchHistoryKey, false)
    var disableScreenshot by rememberPreference(DisableScreenshotKey, false)
    var developerMode by rememberPreference(DeveloperModeKey, false)
    var proxyEnabled by rememberPreference(ProxyEnabledKey, false)

    var showClearListenDialog by remember { mutableStateOf(false) }
    var showClearSearchDialog by remember { mutableStateOf(false) }

    SettingsSubScreen(
        title = "Privacy",
        onNavigateBack = onNavigateBack
    ) {
        Material3SettingsGroup(
            title = "History & Data",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.history),
                    title = { Text("Pause listen history") },
                    description = { Text("Stops recording played songs to your local history") },
                    trailingContent = {
                        Switch(
                            checked = pauseListenHistory,
                            onCheckedChange = { pauseListenHistory = it }
                        )
                    },
                    onClick = { pauseListenHistory = !pauseListenHistory }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.delete_history),
                    title = { Text("Clear listen history") },
                    description = { Text("Permanently deletes all locally stored play history") },
                    onClick = { showClearListenDialog = true }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.search),
                    title = { Text("Pause search history") },
                    description = { Text("Stops saving your search queries") },
                    trailingContent = {
                        Switch(
                            checked = pauseSearchHistory,
                            onCheckedChange = { pauseSearchHistory = it }
                        )
                    },
                    onClick = { pauseSearchHistory = !pauseSearchHistory }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.delete),
                    title = { Text("Clear search history") },
                    description = { Text("Removes all saved search queries") },
                    onClick = { showClearSearchDialog = true }
                )
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Security",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.ic_lock),
                    title = { Text("Disable screenshots") },
                    description = { Text("Prevent taking screenshots or screen recordings within the app") },
                    trailingContent = {
                        Switch(
                            checked = disableScreenshot,
                            onCheckedChange = { disableScreenshot = it }
                        )
                    },
                    onClick = { disableScreenshot = !disableScreenshot }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.bug_report),
                    title = { Text("Developer mode") },
                    description = { Text("Enable experimental features and additional logging") },
                    trailingContent = {
                        Switch(
                            checked = developerMode,
                            onCheckedChange = { developerMode = it }
                        )
                    },
                    onClick = { developerMode = !developerMode }
                )
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Network",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.wifi_proxy),
                    title = { Text("Proxy settings") },
                    description = { Text("Configure network proxy for internet connections") },
                    trailingContent = {
                        Switch(
                            checked = proxyEnabled,
                            onCheckedChange = { proxyEnabled = it }
                        )
                    },
                    onClick = { proxyEnabled = !proxyEnabled }
                )
            )
        )
    }

    if (showClearListenDialog) {
        AlertDialog(
            onDismissRequest = { showClearListenDialog = false },
            title = { Text("Clear listen history?") },
            text = { Text("This will permanently delete all locally stored play history. This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearListenHistory()
                        showClearListenDialog = false
                    }
                ) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearListenDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showClearSearchDialog) {
        AlertDialog(
            onDismissRequest = { showClearSearchDialog = false },
            title = { Text("Clear search history?") },
            text = { Text("This will remove all saved search queries. This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearSearchHistory()
                        showClearSearchDialog = false
                    }
                ) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearSearchDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
