package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.strategy.PlaybackClientCatalog

@Composable
fun DevtoolsSettingsScreen(colorScheme: ColorScheme) {
    val storedClientId = Settings.shared.devtoolsPlaybackClient
    var selectedClientId by remember {
        mutableStateOf(
            storedClientId.takeIf {
                it == PlaybackClientCatalog.AUTOMATIC_ID || PlaybackClientCatalog.find(it) != null
            } ?: PlaybackClientCatalog.AUTOMATIC_ID,
        )
    }
    val options =
        remember {
            listOf(
                ClientRow(
                    id = PlaybackClientCatalog.AUTOMATIC_ID,
                    title = "Automatic",
                    description = "Use the normal playback fallback strategy",
                ),
            ) +
                PlaybackClientCatalog.options.map { option ->
                    ClientRow(
                        id = option.id,
                        title = option.displayName,
                        description =
                            "${option.client.clientName} · ${option.client.clientVersion} · " +
                                if (option.client.useSabr) "SABR" else "Direct",
                    )
                }
        }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(32.dp)) {
        item {
            Text(
                "Devtools",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 24.dp),
            )
        }
        item {
            SettingsGroup(
                title = "Playback client",
                colorScheme = colorScheme,
                searchKeywords = listOf("playback", "client", "SABR", "streaming", "YouTube"),
            ) {
                Text(
                    "Force a client for playback diagnostics. Downloads and background caching continue to use Automatic.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
                Column(modifier = Modifier.fillMaxWidth().selectableGroup()) {
                    options.forEachIndexed { index, option ->
                        if (index > 0) {
                            HorizontalDivider(color = colorScheme.outlineVariant)
                        }
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .selectable(
                                        selected = selectedClientId == option.id,
                                        role = Role.RadioButton,
                                        onClick = {
                                            selectedClientId = option.id
                                            Settings.shared.devtoolsPlaybackClient = option.id
                                        },
                                    ).padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = selectedClientId == option.id, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(option.title, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    option.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class ClientRow(
    val id: String,
    val title: String,
    val description: String,
)
