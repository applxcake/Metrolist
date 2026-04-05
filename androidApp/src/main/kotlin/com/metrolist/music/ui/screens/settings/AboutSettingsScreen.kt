/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem

@Composable
fun AboutSettingsScreen(onNavigateBack: () -> Unit) {
    // Stubbed state variables for demonstration
    var enableAutomaticUpdates by remember { mutableStateOf(true) }
    var enableBetaUpdates by remember { mutableStateOf(false) }
    var enableCrashReporting by remember { mutableStateOf(true) }
    var enableUsageAnalytics by remember { mutableStateOf(false) }

    LegacySettingsSubScreen(
        title = "About Metrolist",
        onNavigateBack = onNavigateBack,
    ) {
        Material3SettingsGroup(
            title = "App Information",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Version") },
                        description = { Text("3.0.0 Beta (Build 300)") },
                        onClick = { /* TODO: Show version details */ },
                    ),
                    Material3SettingsItem(
                        title = { Text("Check for updates") },
                        description = { Text("Last checked: Never") },
                        onClick = { /* TODO: Check for updates */ },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Updates",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Automatic updates") },
                        description = { Text("Download and install updates automatically") },
                        trailingContent = {
                            Switch(
                                checked = enableAutomaticUpdates,
                                onCheckedChange = { enableAutomaticUpdates = it },
                            )
                        },
                        onClick = { enableAutomaticUpdates = !enableAutomaticUpdates },
                    ),
                    Material3SettingsItem(
                        title = { Text("Beta releases") },
                        description = { Text("Receive beta and pre-release versions") },
                        trailingContent = {
                            Switch(
                                checked = enableBetaUpdates,
                                onCheckedChange = { enableBetaUpdates = it },
                            )
                        },
                        onClick = { enableBetaUpdates = !enableBetaUpdates },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Feedback",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Send crash reports") },
                        description = { Text("Help improve the app by sending crash reports") },
                        trailingContent = {
                            Switch(
                                checked = enableCrashReporting,
                                onCheckedChange = { enableCrashReporting = it },
                            )
                        },
                        onClick = { enableCrashReporting = !enableCrashReporting },
                    ),
                ),
        )
    }
}
