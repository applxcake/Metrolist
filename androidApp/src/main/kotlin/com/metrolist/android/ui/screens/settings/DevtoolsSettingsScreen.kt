package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.strategy.PlaybackClientCatalog

@Composable
fun DevtoolsSettingsScreen(onNavigateBack: () -> Unit) {
    val storedClientId = Settings.shared.devtoolsPlaybackClient
    var selectedClientId by remember {
        mutableStateOf(
            storedClientId.takeIf { it == PlaybackClientCatalog.AUTOMATIC_ID || PlaybackClientCatalog.find(it) != null }
                ?: PlaybackClientCatalog.AUTOMATIC_ID,
        )
    }
    val automaticLabel = stringResource(R.string.devtools_playback_client_automatic)
    val automaticDescription = stringResource(R.string.devtools_playback_client_automatic_description)
    val directLabel = stringResource(R.string.devtools_playback_transport_direct)
    val sabrLabel = stringResource(R.string.devtools_playback_transport_sabr)
    val options =
        remember(automaticLabel, automaticDescription, directLabel, sabrLabel) {
            listOf(
                ClientRow(
                    id = PlaybackClientCatalog.AUTOMATIC_ID,
                    title = automaticLabel,
                    description = automaticDescription,
                ),
            ) +
                PlaybackClientCatalog.options.map { option ->
                    ClientRow(
                        id = option.id,
                        title = option.displayName,
                        description =
                            "${option.client.clientName} · ${option.client.clientVersion} · " +
                                if (option.client.useSabr) sabrLabel else directLabel,
                    )
                }
        }

    SettingsSubScreen(
        title = stringResource(R.string.devtools_title),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.devtools_playback_client),
            description = stringResource(R.string.devtools_playback_client_description),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                options.forEachIndexed { index, option ->
                    SettingsSubScreenItemRow(
                        item =
                            SettingsSubScreenItem(
                                title = option.title,
                                description = option.description,
                                trailingContent = {
                                    RadioButton(
                                        selected = selectedClientId == option.id,
                                        onClick = null,
                                    )
                                },
                                onClick = {
                                    selectedClientId = option.id
                                    Settings.shared.devtoolsPlaybackClient = option.id
                                },
                            ),
                        isFirst = index == 0,
                        isLast = index == options.lastIndex,
                    )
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
