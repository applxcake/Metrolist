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
fun PrivacySettingsScreen(onNavigateBack: () -> Unit) {
    // Stubbed state variables for demonstration
    var enableAnalytics by remember { mutableStateOf(false) }
    var enableCrashReporting by remember { mutableStateOf(true) }
    var enableLocationTracking by remember { mutableStateOf(false) }
    var enableDataSharing by remember { mutableStateOf(false) }
    var enablePersonalization by remember { mutableStateOf(true) }

    LegacySettingsSubScreen(
        title = "Privacy",
        onNavigateBack = onNavigateBack,
    ) {
        Material3SettingsGroup(
            title = "Data Collection",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Usage analytics") },
                        description = { Text("Help improve the app by sharing usage data") },
                        trailingContent = {
                            Switch(
                                checked = enableAnalytics,
                                onCheckedChange = { enableAnalytics = it },
                            )
                        },
                        onClick = { enableAnalytics = !enableAnalytics },
                    ),
                    Material3SettingsItem(
                        title = { Text("Crash reporting") },
                        description = { Text("Automatically send crash reports") },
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

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Tracking",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Location tracking") },
                        description = { Text("Share location for personalized content") },
                        trailingContent = {
                            Switch(
                                checked = enableLocationTracking,
                                onCheckedChange = { enableLocationTracking = it },
                            )
                        },
                        onClick = { enableLocationTracking = !enableLocationTracking },
                    ),
                    Material3SettingsItem(
                        title = { Text("Personalization") },
                        description = { Text("Use listening history for recommendations") },
                        trailingContent = {
                            Switch(
                                checked = enablePersonalization,
                                onCheckedChange = { enablePersonalization = it },
                            )
                        },
                        onClick = { enablePersonalization = !enablePersonalization },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Data Sharing",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Share with third parties") },
                        description = { Text("Allow data sharing with partners") },
                        trailingContent = {
                            Switch(
                                checked = enableDataSharing,
                                onCheckedChange = { enableDataSharing = it },
                            )
                        },
                        onClick = { enableDataSharing = !enableDataSharing },
                    ),
                ),
        )
    }
}
