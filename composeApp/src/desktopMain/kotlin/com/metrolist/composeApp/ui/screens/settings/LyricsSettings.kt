package com.metrolist.composeApp.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.composeApp.state.AppState
import com.metrolist.composeApp.state.UiState
import com.metrolist.composeApp.state.LyricsState
import com.metrolist.composeApp.state.SettingsState

@Composable
fun LyricsSettingsScreen(colorScheme: ColorScheme) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { UiState.showLyricsSettings = false }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                "Lyrics",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        SettingsGroup(
            title = "Lyrics Providers",
            colorScheme = colorScheme,
            searchKeywords = listOf("lyrics", "providers", "priority", "reorder"),
        ) {
            var showPriorityDialog by remember { mutableStateOf(false) }

            val allProviders =
                remember {
                    com.metrolist.shared.model.LyricsProvider.entries
                        .filter { it != com.metrolist.shared.model.LyricsProvider.AUTO }
                }

            allProviders.forEach { provider ->
                SettingsToggle(
                    title = lyricsProviderLabel(provider),
                    checked = LyricsState.lyricsEnabledProviders.contains(provider),
                    onCheckedChange = { LyricsState.toggleLyricsProvider(provider, it) },
                    colorScheme = colorScheme,
                )
            }

            SettingsActionRow(
                title = "Lyrics provider priority",
                subtitle = "Drag to reorder providers by preference",
                colorScheme = colorScheme,
                onClick = { showPriorityDialog = true },
            )

            if (showPriorityDialog) {
                LyricsProviderPriorityDialog(
                    onDismiss = { showPriorityDialog = false },
                    colorScheme = colorScheme,
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        SettingsGroup(
            title = "Lyrics Display",
            colorScheme = colorScheme,
            searchKeywords = listOf("lyrics", "display", "show"),
        ) {
            SettingsToggle(
                title = "Show lyrics",
                subtitle = "Displays lyrics in the player when available",
                checked = SettingsState.showLyrics,
                onCheckedChange = { AppState.toggleShowLyrics(it) },
                colorScheme = colorScheme,
            )
        }

        Spacer(Modifier.height(16.dp))

        SettingsGroup(
            title = "AI Translation",
            colorScheme = colorScheme,
            searchKeywords = listOf("ai", "translation", "lyrics", "model", "api"),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "AI-powered lyrics translation",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp),
                )
                Text(
                    "Coming soon - AI translation features will be available in a future update",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colorScheme.onSurface,
                )
            }
        }
    }
}
